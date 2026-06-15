package com.rafaelpaula.beamdocs.signatures.usecase

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.rafaelpaula.beamdocs.core.platform.signatures.SavedSignatureRepository
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePagePreview
import com.rafaelpaula.beamdocs.signatures.domain.model.SignaturePlacement
import com.rafaelpaula.beamdocs.signatures.domain.repository.PdfSigningRepository
import javax.inject.Inject

class LoadSigningSessionUseCase @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val signatureRepository: SavedSignatureRepository,
    private val pdfSigningRepository: PdfSigningRepository
) {
    suspend operator fun invoke(documentId: Long): LoadSigningSessionResult {
        val document = documentsRepository.getDocument(documentId)
            ?: return LoadSigningSessionResult.DocumentMissing

        val pagePreview = pdfSigningRepository.renderFirstPage(document.fileUri)
        val suggestion = pagePreview?.let { pdfSigningRepository.findSignatureField(it) }
        val placement = suggestion?.let {
            SignaturePlacement(
                xPercent = it.xPercent,
                yPercent = it.yPercent,
                widthPercent = it.widthPercent
            )
        } ?: DEFAULT_PLACEMENT
        val signature = signatureRepository.getDefaultSignature()

        return LoadSigningSessionResult.Success(
            document = document,
            pagePreview = pagePreview?.decodeBitmap(),
            signaturePreview = signature?.filePath?.let(BitmapFactory::decodeFile),
            hasSavedSignature = signature != null,
            previewUnavailable = pagePreview == null,
            placement = placement,
            foundSignatureField = suggestion != null
        )
    }

    private fun SignaturePagePreview.decodeBitmap(): Bitmap? =
        BitmapFactory.decodeByteArray(pngBytes, 0, sizeBytes)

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
        val pagePreview: Bitmap?,
        val signaturePreview: Bitmap?,
        val hasSavedSignature: Boolean,
        val previewUnavailable: Boolean,
        val placement: SignaturePlacement,
        val foundSignatureField: Boolean
    ) : LoadSigningSessionResult
}
