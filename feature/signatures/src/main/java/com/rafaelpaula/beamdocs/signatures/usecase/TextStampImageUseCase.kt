package com.rafaelpaula.beamdocs.signatures.usecase

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.core.ui.image.PngBitmapDecoder
import com.rafaelpaula.beamdocs.signatures.domain.render.TextStampMeasurer
import com.rafaelpaula.beamdocs.signatures.domain.render.TextStampPreviewRenderer
import javax.inject.Inject

/**
 * The signing surface's view of a text stamp: the aspect its box is sized by and the image drawn
 * inside it. Both come from the renderer the save uses, so what the user places is what the copy
 * gets. The text is never logged.
 */
class TextStampImageUseCase @Inject constructor(
    private val measurer: TextStampMeasurer,
    private val previewRenderer: TextStampPreviewRenderer
) {
    fun aspectRatio(text: String): Float = measurer.aspectRatio(text)

    suspend fun preview(text: String): Bitmap? = PngBitmapDecoder.decode(previewRenderer.renderPng(text))
}
