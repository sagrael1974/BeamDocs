package com.rafaelpaula.beamdocs.signatures.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.signatures.domain.render.TextStampMeasurer
import com.rafaelpaula.beamdocs.signatures.domain.render.TextStampPreviewRenderer
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** The pixel size a text stamp renders at; its aspect ratio sizes the stamp's box on the page. */
data class TextStampLayout(val widthPx: Int, val heightPx: Int) {
    val aspectRatio: Float get() = widthPx.toFloat() / heightPx
}

/**
 * Renders one line of stamp text — text, date or the check mark alike — black in the system sans
 * on a transparent bitmap, so it goes through the same overlay and raster strategies as a
 * signature (Fill and Sign Lite D3a: not selectable, not searchable).
 *
 * Every line renders at the same text size, and the height comes from the font's own top/bottom
 * metrics rather than from the glyphs in this line, so "a" and "Ę" get the same height and
 * diacritics and descenders always fit. Only a glyph that reaches past those metrics (a fallback
 * font) grows the bitmap; nothing is ever clipped. The text is never logged.
 */
class TextStampRenderer @Inject constructor(
    private val dispatchers: CoroutineDispatchers
) : TextStampMeasurer, TextStampPreviewRenderer {

    fun layout(text: String): TextStampLayout = measure(newPaint(), text).let { TextStampLayout(it.width, it.height) }

    override fun aspectRatio(text: String): Float = layout(text).aspectRatio

    /** The same bitmap the save stamps, encoded off the main thread for the signing surface. */
    override suspend fun renderPng(text: String): ByteArray = withContext(dispatchers.default) {
        val bitmap = render(text)
        try {
            ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY_IGNORED, out)
                out.toByteArray()
            }
        } finally {
            bitmap.recycle()
        }
    }

    fun render(text: String): Bitmap {
        val paint = newPaint()
        val measured = measure(paint, text)
        val bitmap = Bitmap.createBitmap(measured.width, measured.height, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawText(text, measured.originX, measured.baselineY, paint)
        return bitmap
    }

    private fun measure(paint: Paint, text: String): Measured {
        val metrics = paint.fontMetrics
        val glyphs = Rect().also { paint.getTextBounds(text, 0, text.length, it) }
        val top = min(metrics.top, glyphs.top.toFloat())
        val bottom = max(metrics.bottom, glyphs.bottom.toFloat())
        val left = min(0f, glyphs.left.toFloat())
        val right = max(paint.measureText(text), glyphs.right.toFloat())
        return Measured(
            width = ceil(right - left + 2 * HORIZONTAL_PADDING_PX).toInt().coerceAtLeast(1),
            height = ceil(bottom - top + 2 * VERTICAL_PADDING_PX).toInt(),
            originX = HORIZONTAL_PADDING_PX - left,
            baselineY = VERTICAL_PADDING_PX - top
        )
    }

    private fun newPaint() = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        color = Color.BLACK
        typeface = Typeface.SANS_SERIF
        textSize = TEXT_SIZE_PX
    }

    private class Measured(val width: Int, val height: Int, val originX: Float, val baselineY: Float)

    private companion object {
        // Sharp at the overlay's 240 dpi cap for any readable stamp; the strategies scale it down.
        const val TEXT_SIZE_PX = 96f

        // A little air so antialiased edges never touch the bitmap border.
        const val VERTICAL_PADDING_PX = TEXT_SIZE_PX * 0.08f
        const val HORIZONTAL_PADDING_PX = TEXT_SIZE_PX * 0.15f

        // PNG is lossless; Bitmap.compress ignores the quality for it.
        const val PNG_QUALITY_IGNORED = 100
    }
}
