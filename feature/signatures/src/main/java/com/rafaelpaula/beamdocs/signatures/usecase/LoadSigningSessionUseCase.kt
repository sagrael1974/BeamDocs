package com.rafaelpaula.beamdocs.signatures.usecase

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.model.SigningUnavailableReason
import com.rafaelpaula.beamdocs.signatures.domain.repository.PdfSigningRepository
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
                hasSavedSignature = false,
                unavailableReason = reason,
                pageCount = document.pageCount,
                currentPageIndex = 0,
                placement = DEFAULT_PLACEMENT,
                foundSignatureField = false
            )
        }

        // Contracts are signed on the last page — default there for multi-page
        // documents (OCR in S3 may later point somewhere more specific).
        val defaultPageIndex = if (document.pageCount > 1) document.pageCount - 1 else 0

        val pagePreview = pdfSigningRepository.renderPage(document.fileUri, defaultPageIndex)
        val suggestion = pagePreview?.let { pdfSigningRepository.findSignatureField(it) }
        val placement = suggestion?.let {
            SignaturePlacement(
                pageIndex = defaultPageIndex,
                xPercent = it.xPercent,
                yPercent = it.yPercent,
                widthPercent = it.widthPercent
            )
        } ?: DEFAULT_PLACEMENT.copy(pageIndex = defaultPageIndex)
        val signature = signatureRepository.getDefaultSignature()

        return LoadSigningSessionResult.Success(
            document = document,
            signaturePreview = signature?.filePath?.let(BitmapFactory::decodeFile),
            hasSavedSignature = signature != null,
            unavailableReason = if (pagePreview == null) SigningUnavailableReason.Unreadable else null,
            pageCount = document.pageCount,
            currentPageIndex = defaultPageIndex,
            placement = placement,
            foundSignatureField = suggestion != null
        )
    }

    private companion object {
        val DEFAULT_PLACEMENT = SignaturePlacement(
            xPercent = 0.32f,
            yPercent = 0.72f,
            widthPercent = 0.36f
        )
    }
}

sealed interface LoadSigningSessionResult {
    data object DocumentMissing : LoadSigningSessionResult

    data class Success(
        val document: DocumentItem,
        val signaturePreview: Bitmap?,
        val hasSavedSignature: Boolean,
        val unavailableReason: SigningUnavailableReason?,
        val pageCount: Int,
        val currentPageIndex: Int,
        val placement: SignaturePlacement,
        val foundSignatureField: Boolean
    ) : LoadSigningSessionResult
}
