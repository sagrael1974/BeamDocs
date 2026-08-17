package com.rafaelpaula.beamdocs.signatures.usecase

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.core.ui.image.PngBitmapDecoder
import com.rafaelpaula.beamdocs.signatures.domain.repository.PdfSigningRepository
import javax.inject.Inject

/**
 * Renders a single page for display in the signing pager. Kept off the UI state
 * on purpose — the page bitmap belongs to the render layer and is fetched per
 * page in the composable (via `produceState`), so only page indices live in state.
 */
class RenderSigningPageUseCase @Inject constructor(
    private val pdfSigningRepository: PdfSigningRepository
) {
    suspend operator fun invoke(documentId: Long, pageIndex: Int): Bitmap? =
        pdfSigningRepository.renderPage(documentId, pageIndex)?.let { preview ->
            PngBitmapDecoder.decode(preview.pngBytes)
        }
}
