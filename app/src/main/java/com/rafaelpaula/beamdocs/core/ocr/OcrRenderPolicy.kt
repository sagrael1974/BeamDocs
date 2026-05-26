package com.rafaelpaula.beamdocs.core.ocr

import com.rafaelpaula.beamdocs.core.file.PdfProcessingPolicy

internal object OcrRenderPolicy {
    data class BitmapSize(val width: Int, val height: Int)

    fun calculateBitmapSize(pageWidth: Int, pageHeight: Int): BitmapSize {
        val safeWidth = pageWidth.coerceAtLeast(1)
        val safeHeight = pageHeight.coerceAtLeast(1)
        val longEdge = maxOf(safeWidth, safeHeight)
        val targetLongEdge = if (longEdge < LOW_RES_PAGE_EDGE) {
            MIN_OCR_LONG_EDGE
        } else {
            TARGET_OCR_LONG_EDGE
        }
        val scaleByLongEdge = targetLongEdge.toFloat() / longEdge
        val rawWidth = (safeWidth * scaleByLongEdge).toInt().coerceAtLeast(1)
        val rawHeight = (safeHeight * scaleByLongEdge).toInt().coerceAtLeast(1)
        val rawPixels = rawWidth.toLong() * rawHeight.toLong()

        if (rawPixels <= PdfProcessingPolicy.MAX_OCR_PIXELS) {
            return BitmapSize(rawWidth, rawHeight)
        }

        val memoryScale = kotlin.math.sqrt(PdfProcessingPolicy.MAX_OCR_PIXELS.toDouble() / rawPixels.toDouble()).toFloat()
        return BitmapSize(
            width = (rawWidth * memoryScale).toInt().coerceAtLeast(1),
            height = (rawHeight * memoryScale).toInt().coerceAtLeast(1)
        )
    }

    internal const val MAX_OCR_PIXELS = PdfProcessingPolicy.MAX_OCR_PIXELS

    private const val LOW_RES_PAGE_EDGE = 1_000
    private const val MIN_OCR_LONG_EDGE = 1_800
    private const val TARGET_OCR_LONG_EDGE = 2_200
}
