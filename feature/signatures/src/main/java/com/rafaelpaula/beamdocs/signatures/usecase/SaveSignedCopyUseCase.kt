package com.rafaelpaula.beamdocs.signatures.usecase

import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome
import com.rafaelpaula.beamdocs.signatures.domain.repository.PdfSigningRepository
import javax.inject.Inject

class SaveSignedCopyUseCase @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val signatureRepository: SavedSignatureRepository,
    private val pdfSigningRepository: PdfSigningRepository,
    private val documentStore: SecureDocumentStore
) {
    suspend operator fun invoke(
        documentId: Long,
        placement: SignaturePlacement
    ): SaveSignedCopyResult {
        val document = documentsRepository.getDocument(documentId)
            ?: return SaveSignedCopyResult.Failure(SaveSignedCopyError.DocumentMissing)
        val signature = signatureRepository.getDefaultSignature()
            ?: return SaveSignedCopyResult.Failure(SaveSignedCopyError.SignatureMissing)

        val signedPdf = when (val outcome = pdfSigningRepository.createSignedCopy(document, signature.filePath, placement)) {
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

        val thumbnail = documentStore.generateThumbnail(signedPdf.filePath)
        val securePath = documentStore.securePdf(signedPdf.filePath)
        if (securePath == null) {
            deleteSignedArtifacts(signedPdf.filePath, thumbnail)
            return SaveSignedCopyResult.Failure(SaveSignedCopyError.SaveFailed)
        }

        val newId = try {
            documentsRepository.saveSignedCopy(
                sourceDocumentId = document.id,
                fileName = signedPdf.fileName,
                fileUri = securePath,
                thumbnailUri = thumbnail,
                pageCount = signedPdf.pageCount
            )
        } catch (e: Exception) {
            deleteSignedArtifacts(securePath, thumbnail)
            return SaveSignedCopyResult.Failure(SaveSignedCopyError.SaveFailed)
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
    SaveFailed
}
