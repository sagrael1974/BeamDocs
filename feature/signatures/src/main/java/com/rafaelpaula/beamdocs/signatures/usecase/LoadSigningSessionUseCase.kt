package com.rafaelpaula.beamdocs.signatures.usecase

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.core.ui.image.PngBitmapDecoder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableRevision
import com.rafaelpaula.beamdocs.signatures.domain.model.RevisionLoadOutcome
import com.rafaelpaula.beamdocs.signatures.domain.model.SigningUnavailableReason
import com.rafaelpaula.beamdocs.signatures.domain.model.StampContent
import com.rafaelpaula.beamdocs.signatures.domain.repository.DocumentRevisionRepository
import com.rafaelpaula.beamdocs.signatures.domain.repository.PdfSigningRepository
import com.rafaelpaula.beamdocs.signatures.policy.SigningEntryPolicy
import javax.inject.Inject

/**
 * Opens an editing session on the committed revision of a document: its elements, and the ink of
 * the signature the document owns when it has one. Nothing else is put on the page: the saved
 * default signature is only offered, never placed on entry.
 */
class LoadSigningSessionUseCase internal constructor(
    private val documentsRepository: DocumentsRepository,
    private val signatureRepository: SavedSignatureRepository,
    private val pdfSigningRepository: PdfSigningRepository,
    private val revisions: DocumentRevisionRepository,
    private val decodePng: (ByteArray) -> Bitmap?
) {
    @Inject constructor(
        documentsRepository: DocumentsRepository,
        signatureRepository: SavedSignatureRepository,
        pdfSigningRepository: PdfSigningRepository,
        revisions: DocumentRevisionRepository
    ) : this(documentsRepository, signatureRepository, pdfSigningRepository, revisions, PngBitmapDecoder::decode)

    suspend operator fun invoke(documentId: Long): LoadSigningSessionResult {
        val document = documentsRepository.getDocument(documentId)
            ?: return LoadSigningSessionResult.DocumentMissing

        // Gate on document metadata before rendering: an over-limit document is
        // rejected instantly instead of after a full rasterization pass.
        SigningEntryPolicy.evaluate(document.pageCount, document.fileSizeBytes)?.let { reason ->
            return unavailable(document, reason)
        }

        // Committed elements that cannot be read must not reopen as an empty session: a save from
        // it would replace them.
        val revision = when (val loaded = revisions.loadRevision(documentId)) {
            RevisionLoadOutcome.DocumentMissing -> return LoadSigningSessionResult.DocumentMissing
            RevisionLoadOutcome.Unreadable -> return unavailable(document, SigningUnavailableReason.Unreadable)
            is RevisionLoadOutcome.Loaded -> loaded.revision
        }
        val signatureInk = revision.signaturePng?.let { png ->
            try {
                decodePng(png)
            } finally {
                png.fill(0)
            }
        }
        // A committed signature is edited as it is shown: one without its ink cannot be opened.
        val hasSignature = revision.elements.any { it.content is StampContent.Signature }
        if (hasSignature && signatureInk == null) return unavailable(document, SigningUnavailableReason.Unreadable)

        // Contracts are signed on the last page — default there for multi-page
        // documents. OCR (DetectSignatureFieldUseCase) runs asynchronously after
        // this returns and may move a newly placed signature to a detected field.
        val defaultPageIndex = if (document.pageCount > 1) document.pageCount - 1 else 0

        // Render the default page only to confirm the PDF is readable; the preview
        // itself is drawn per-page in the UI. No OCR on the load path.
        pdfSigningRepository.renderPage(documentId, defaultPageIndex)
            ?: return unavailable(document, SigningUnavailableReason.Unreadable)

        return LoadSigningSessionResult.Success(
            document = document,
            revision = revision,
            signaturePreview = signatureInk,
            hasSavedSignature = signatureRepository.getDefaultSignature() != null,
            unavailableReason = null,
            pageCount = document.pageCount,
            currentPageIndex = defaultPageIndex
        )
    }

    private fun unavailable(document: DocumentItem, reason: SigningUnavailableReason) =
        LoadSigningSessionResult.Success(
            document = document,
            revision = null,
            signaturePreview = null,
            hasSavedSignature = false,
            unavailableReason = reason,
            pageCount = document.pageCount,
            currentPageIndex = 0
        )
}

sealed interface LoadSigningSessionResult {
    data object DocumentMissing : LoadSigningSessionResult

    /**
     * [revision] is what the session edits and what its save is compared against; it is `null`
     * exactly when [unavailableReason] says the document cannot be edited. [signaturePreview] is
     * the ink of the revision's own signature element.
     */
    data class Success(
        val document: DocumentItem,
        val revision: EditableRevision?,
        val signaturePreview: Bitmap?,
        val hasSavedSignature: Boolean,
        val unavailableReason: SigningUnavailableReason?,
        val pageCount: Int,
        val currentPageIndex: Int
    ) : LoadSigningSessionResult
}
