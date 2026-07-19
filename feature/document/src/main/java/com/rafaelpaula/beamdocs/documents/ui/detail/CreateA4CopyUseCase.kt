package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.file.DisplayNameFormatter
import com.rafaelpaula.beamdocs.core.file.FileNamingUtils
import com.rafaelpaula.beamdocs.core.file.PdfA4NormalizationResult
import com.rafaelpaula.beamdocs.core.file.PdfA4Normalizer
import com.rafaelpaula.beamdocs.core.file.PdfLayoutPolicy
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationPolicy
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationRequest
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

class CreateA4CopyUseCase @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val documentStore: SecureDocumentStore,
    private val pdfA4Normalizer: PdfA4Normalizer,
    private val eligibilityResolver: DocumentA4CopyEligibilityResolver,
    private val ocrScheduler: OcrScheduler,
    private val proAccessManager: ProAccessManager
) {
    suspend operator fun invoke(documentId: Long): CreateA4CopyResult {
        val source = documentsRepository.getDocument(documentId)
            ?: return CreateA4CopyResult.Failure(CreateA4CopyError.DocumentMissing)
        val creationLimit = documentCreationLimit()
        if (!hasCreationCapacity(creationLimit)) {
            return CreateA4CopyResult.Failure(CreateA4CopyError.LimitReached)
        }
        if (!eligibilityResolver.canCreateA4Copy(source)) {
            return CreateA4CopyResult.Failure(CreateA4CopyError.NotEligible)
        }

        val copyFileName = a4CopyFileName(source.fileName)
        var normalizedPath: String? = null
        val normalization = try {
            documentStore.withReadablePdfSuspending(
                source.fileUri,
                ReadablePdfPurpose.VALIDATION
            ) { readablePdf ->
                val outputFile = documentStore.createDocumentFile(copyFileName)
                normalizedPath = outputFile.absolutePath
                pdfA4Normalizer.normalize(readablePdf, outputFile, PdfLayoutPolicy.A4PortraitFit)
            }
        } catch (_: Exception) {
            normalizedPath?.let(documentStore::deleteArtifact)
            return CreateA4CopyResult.Failure(CreateA4CopyError.NormalizationFailed)
        } ?: return CreateA4CopyResult.Failure(CreateA4CopyError.SourceUnavailable)

        if (normalization is PdfA4NormalizationResult.Failure) {
            normalizedPath?.let(documentStore::deleteArtifact)
            return CreateA4CopyResult.Failure(CreateA4CopyError.NormalizationFailed)
        }

        val outputPath = normalizedPath
            ?: return CreateA4CopyResult.Failure(CreateA4CopyError.OutputMissing)
        val validation = documentStore.validatePdf(outputPath)
        if (validation !is PdfValidationResult.Valid) {
            documentStore.deleteArtifact(outputPath)
            return CreateA4CopyResult.Failure(CreateA4CopyError.ValidationFailed)
        }

        val thumbnailPath = documentStore.generateThumbnail(outputPath)
        val securePdfPath = documentStore.securePdf(outputPath)
        if (securePdfPath == null) {
            documentStore.deleteArtifact(outputPath)
            thumbnailPath?.let(documentStore::deleteArtifact)
            return CreateA4CopyResult.Failure(CreateA4CopyError.SecureStoreFailed)
        }

        val creation = try {
            documentsRepository.createDocumentWithinLimit(
                request = DocumentCreationRequest(
                    fileName = copyFileName,
                    fileUri = securePdfPath,
                    thumbnailUri = thumbnailPath,
                    pageCount = validation.pageCount,
                    fileSizeBytes = validation.sizeBytes,
                    requiresSignature = false,
                    sourceType = source.sourceType
                ),
                limit = creationLimit
            )
        } catch (_: Exception) {
            documentStore.deleteArtifact(securePdfPath)
            thumbnailPath?.let(documentStore::deleteArtifact)
            return CreateA4CopyResult.Failure(CreateA4CopyError.SaveFailed)
        }

        val newDocumentId = when (creation) {
            is DocumentCreationResult.Created -> creation.documentId
            DocumentCreationResult.LimitReached -> {
                documentStore.deleteArtifact(securePdfPath)
                thumbnailPath?.let(documentStore::deleteArtifact)
                return CreateA4CopyResult.Failure(CreateA4CopyError.LimitReached)
            }
            is DocumentCreationResult.Committed,
            DocumentCreationResult.NotFound -> {
                documentStore.deleteArtifact(securePdfPath)
                thumbnailPath?.let(documentStore::deleteArtifact)
                return CreateA4CopyResult.Failure(CreateA4CopyError.SaveFailed)
            }
        }

        enqueueOcrBestEffort(newDocumentId)
        return CreateA4CopyResult.Success(newDocumentId)
    }

    private suspend fun documentCreationLimit(): DocumentCreationLimit =
        if (proAccessManager.isProUnlockedFlow.first()) {
            DocumentCreationLimit.Unlimited
        } else {
            DocumentCreationLimit.Free()
        }

    private suspend fun hasCreationCapacity(limit: DocumentCreationLimit): Boolean =
        DocumentCreationPolicy.allowsCreation(
            committedDocumentCount = documentsRepository.getDocumentCount().first(),
            limit = limit
        )

    private suspend fun enqueueOcrBestEffort(documentId: Long) {
        runCatching {
            documentsRepository.updateOcrStatus(documentId, null, OcrStatus.PENDING)
            ocrScheduler.enqueue(documentId)
        }.onFailure {
            runCatching {
                documentsRepository.updateOcrStatus(documentId, null, OcrStatus.FAILED)
            }
        }
    }

    private fun a4CopyFileName(fileName: String): String {
        val currentName = DisplayNameFormatter.fromPdfFileName(fileName)
        return FileNamingUtils.sanitizePdfFileName("$currentName - A4.pdf")
    }
}

sealed interface CreateA4CopyResult {
    data class Success(val documentId: Long) : CreateA4CopyResult
    data class Failure(val error: CreateA4CopyError) : CreateA4CopyResult
}

enum class CreateA4CopyError {
    DocumentMissing,
    NotEligible,
    SourceUnavailable,
    NormalizationFailed,
    OutputMissing,
    ValidationFailed,
    SecureStoreFailed,
    LimitReached,
    SaveFailed
}
