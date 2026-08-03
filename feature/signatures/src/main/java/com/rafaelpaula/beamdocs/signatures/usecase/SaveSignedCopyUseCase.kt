package com.rafaelpaula.beamdocs.signatures.usecase

import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationPolicy
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome
import com.rafaelpaula.beamdocs.signatures.domain.repository.PdfSigningRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

class SaveSignedCopyUseCase @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val pdfSigningRepository: PdfSigningRepository,
    private val documentStore: SecureDocumentStore,
    private val proAccessManager: ProAccessManager
) {
    suspend operator fun invoke(
        documentId: Long,
        placement: SignaturePlacement,
        signaturePath: String?
    ): SaveSignedCopyResult {
        val document = documentsRepository.getDocument(documentId)
            ?: return SaveSignedCopyResult.Failure(SaveSignedCopyError.DocumentMissing)
        val creationLimit = documentCreationLimit()
        if (!hasCreationCapacity(creationLimit)) {
            return SaveSignedCopyResult.Failure(SaveSignedCopyError.LimitReached)
        }
        // The active signature (transient one-off or saved default) is chosen in the
        // signing screen; stamp exactly that, never an implicit fallback.
        val signatureFilePath = signaturePath?.takeIf { it.isNotBlank() }
            ?: return SaveSignedCopyResult.Failure(SaveSignedCopyError.SignatureMissing)

        val signedPdf = when (val outcome = pdfSigningRepository.createSignedCopy(document, signatureFilePath, placement)) {
            is SignedPdfOutcome.Success -> outcome.result
            SignedPdfOutcome.SignatureMissing -> {
                return SaveSignedCopyResult.Failure(SaveSignedCopyError.SignatureMissing)
            }
            SignedPdfOutcome.InvalidPlacement -> {
                return SaveSignedCopyResult.Failure(SaveSignedCopyError.InvalidPlacement)
            }
            SignedPdfOutcome.TooLarge -> {
                return SaveSignedCopyResult.Failure(SaveSignedCopyError.TooLarge)
            }
            SignedPdfOutcome.TooManyPages -> {
                return SaveSignedCopyResult.Failure(SaveSignedCopyError.TooManyPages)
            }
            SignedPdfOutcome.UnreadablePdf -> {
                return SaveSignedCopyResult.Failure(SaveSignedCopyError.UnreadablePdf)
            }
        }
        val signedPdfSizeBytes = (documentStore.validatePdf(signedPdf.filePath) as? PdfValidationResult.Valid)
            ?.sizeBytes

        val thumbnail = documentStore.generateThumbnail(signedPdf.filePath)
        val securePath = documentStore.securePdf(signedPdf.filePath)
        if (securePath == null) {
            deleteSignedArtifacts(signedPdf.filePath, thumbnail)
            return SaveSignedCopyResult.Failure(SaveSignedCopyError.SaveFailed)
        }

        val creation = try {
            documentsRepository.saveSignedCopyWithinLimit(
                sourceDocumentId = document.id,
                fileName = signedPdf.fileName,
                fileUri = securePath,
                thumbnailUri = thumbnail,
                pageCount = signedPdf.pageCount,
                fileSizeBytes = signedPdfSizeBytes,
                limit = creationLimit
            )
        } catch (_: Exception) {
            deleteSignedArtifacts(securePath, thumbnail)
            return SaveSignedCopyResult.Failure(SaveSignedCopyError.SaveFailed)
        }

        val newId = when (creation) {
            is DocumentCreationResult.Created -> creation.documentId
            DocumentCreationResult.LimitReached -> {
                deleteSignedArtifacts(securePath, thumbnail)
                return SaveSignedCopyResult.Failure(SaveSignedCopyError.LimitReached)
            }
            is DocumentCreationResult.Committed,
            DocumentCreationResult.NotFound -> {
                deleteSignedArtifacts(securePath, thumbnail)
                return SaveSignedCopyResult.Failure(SaveSignedCopyError.SaveFailed)
            }
        }

        documentsRepository.updateRequiresSignature(document.id, false)

        return SaveSignedCopyResult.Success(
            document = documentsRepository.getDocument(newId)
        )
    }

    private fun deleteSignedArtifacts(
        pdfPath: String,
        thumbnailPath: String?
    ) {
        documentStore.deleteArtifact(pdfPath)
        thumbnailPath?.let(documentStore::deleteArtifact)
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
}

sealed interface SaveSignedCopyResult {
    data class Success(val document: DocumentItem?) : SaveSignedCopyResult
    data class Failure(val error: SaveSignedCopyError) : SaveSignedCopyResult
}

enum class SaveSignedCopyError {
    DocumentMissing,
    SignatureMissing,
    InvalidPlacement,
    TooLarge,
    TooManyPages,
    UnreadablePdf,
    LimitReached,
    SaveFailed
}
