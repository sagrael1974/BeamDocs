package com.rafaelpaula.beamdocs.signatures.usecase

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SigningUnavailableReason
import com.rafaelpaula.beamdocs.signatures.domain.repository.PdfSigningRepository
import com.rafaelpaula.beamdocs.signatures.policy.SignatureScalePolicy
import com.rafaelpaula.beamdocs.signatures.policy.SigningEntryPolicy
import javax.inject.Inject

class LoadSigningSessionUseCase @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val signatureRepository: SavedSignatureRepository,
    private val pdfSigningRepository: PdfSigningRepository
) {
    suspend operator fun invoke(documentId: Long): LoadSigningSessionResult {
        val document = documentsRepository.getDocument(documentId)
            ?: return LoadSigningSessionResult.DocumentMissing

        // Gate on document metadata before rendering: an over-limit document is
        // rejected instantly instead of after a full rasterization pass.
        SigningEntryPolicy.evaluate(document.pageCount, document.fileSizeBytes)?.let { reason ->
            return LoadSigningSessionResult.Success(
                document = document,
                signaturePreview = null,
                signaturePath = null,
                hasSavedSignature = false,
                unavailableReason = reason,
                pageCount = document.pageCount,
                currentPageIndex = 0,
                placement = DEFAULT_PLACEMENT,
                foundSignatureField = false
            )
        }

        // Contracts are signed on the last page — default there for multi-page
        // documents. OCR (DetectSignatureFieldUseCase) runs asynchronously after
        // this returns and may move the signature to a detected field.
        val defaultPageIndex = if (document.pageCount > 1) document.pageCount - 1 else 0

        // Render the default page only to confirm the PDF is readable; the preview
        // itself is drawn per-page in the UI. No OCR on the load path.
        val pagePreview = pdfSigningRepository.renderPage(document.fileUri, defaultPageIndex)
        val signature = signatureRepository.getDefaultSignature()
        val signatureBytes = signature?.ref?.let { signatureRepository.loadSignatureBytes(it) }

        return LoadSigningSessionResult.Success(
            document = document,
            signaturePreview = signatureBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) },
            signaturePath = signature?.ref,
            hasSavedSignature = signature != null,
            unavailableReason = if (pagePreview == null) SigningUnavailableReason.Unreadable else null,
            pageCount = document.pageCount,
            currentPageIndex = defaultPageIndex,
            placement = DEFAULT_PLACEMENT.copy(pageIndex = defaultPageIndex),
            foundSignatureField = false
        )
    }

    private companion object {
        // Width-based, because neither the page aspect ratio nor the signature bitmap
        // is known here. The ViewModel re-sizes it height-aware once both arrive.
        val DEFAULT_PLACEMENT = SignatureScalePolicy.defaultPlacement()
    }
}

sealed interface LoadSigningSessionResult {
    data object DocumentMissing : LoadSigningSessionResult

    data class Success(
        val document: DocumentItem,
        val signaturePreview: Bitmap?,
        val signaturePath: String?,
        val hasSavedSignature: Boolean,
        val unavailableReason: SigningUnavailableReason?,
        val pageCount: Int,
        val currentPageIndex: Int,
        val placement: SignaturePlacement,
        val foundSignatureField: Boolean
    ) : LoadSigningSessionResult
}
