package com.rafaelpaula.beamdocs.signatures.usecase

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.signatures.domain.model.PlacedStamp
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.model.StampLimits
import com.rafaelpaula.beamdocs.signatures.domain.model.SignedPdfOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.TextStampSpec
import com.rafaelpaula.beamdocs.signatures.domain.repository.PdfSigningRepository
import javax.inject.Inject

class SaveSignedCopyUseCase @Inject constructor(
    private val pdfSigningRepository: PdfSigningRepository
) {
    suspend operator fun invoke(
        documentId: Long,
        stamps: List<PlacedStamp>
    ): SaveSignedCopyResult {
        // A signed copy carries exactly one signature: the active one (transient one-off or saved
        // default) chosen in the signing screen, never an implicit fallback. Text, date and check
        // stamps only complement it, so a list without one is refused before any file exists.
        val signatures = stamps.map { it.content }.filterIsInstance<StampContent.Signature>()
        if (signatures.size != 1 || signatures.single().ref.isBlank()) {
            return failure(SaveSignedCopyError.SignatureMissing)
        }
        // The signing surface disables Add at the limit; this is the enforcement behind it.
        if (!StampLimits.isWithinLimits(stamps)) return failure(SaveSignedCopyError.InvalidPlacement)
        // Text the dialog could not have produced (empty, multi-line, over the length) is refused
        // here too, so no caller can stamp an empty or unbounded line.
        val texts = stamps.map { it.content }.filterIsInstance<StampContent.Text>()
        if (texts.any { !TextStampSpec.isPlaceable(it.text) }) return failure(SaveSignedCopyError.InvalidPlacement)

        return when (val outcome = pdfSigningRepository.createSignedCopy(documentId, stamps)) {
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
