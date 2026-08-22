package com.rafaelpaula.beamdocs.signatures.usecase

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome
import com.rafaelpaula.beamdocs.signatures.domain.repository.PdfSigningRepository
import javax.inject.Inject

class SaveSignedCopyUseCase @Inject constructor(
    private val pdfSigningRepository: PdfSigningRepository
) {
    suspend operator fun invoke(
        documentId: Long,
        placement: SignaturePlacement,
        signaturePath: String?
    ): SaveSignedCopyResult {
        // The active signature (transient one-off or saved default) is chosen in the
        // signing screen; stamp exactly that, never an implicit fallback.
        val signatureFilePath = signaturePath?.takeIf { it.isNotBlank() }
            ?: return failure(SaveSignedCopyError.SignatureMissing)

        return when (val outcome = pdfSigningRepository.createSignedCopy(documentId, signatureFilePath, placement)) {
            is SignedPdfOutcome.Success -> SaveSignedCopyResult.Success(outcome.result.document)
            SignedPdfOutcome.DocumentMissing -> failure(SaveSignedCopyError.DocumentMissing)
            SignedPdfOutcome.SignatureMissing -> failure(SaveSignedCopyError.SignatureMissing)
            SignedPdfOutcome.InvalidPlacement -> failure(SaveSignedCopyError.InvalidPlacement)
            SignedPdfOutcome.TooLarge -> failure(SaveSignedCopyError.TooLarge)
            SignedPdfOutcome.TooManyPages -> failure(SaveSignedCopyError.TooManyPages)
            SignedPdfOutcome.UnreadablePdf -> failure(SaveSignedCopyError.UnreadablePdf)
            SignedPdfOutcome.LimitReached -> failure(SaveSignedCopyError.LimitReached)
            SignedPdfOutcome.SaveFailed -> failure(SaveSignedCopyError.SaveFailed)
        }
    }

    private fun failure(error: SaveSignedCopyError): SaveSignedCopyResult =
        SaveSignedCopyResult.Failure(error)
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
