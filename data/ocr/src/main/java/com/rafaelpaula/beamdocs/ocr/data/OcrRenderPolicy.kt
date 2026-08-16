package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.core.file.PdfProcessingPolicy
import com.rafaelpaula.beamdocs.core.ocr.OcrQualityBand

internal enum class OcrRenderMode {
    BASELINE,
    HIGH_RES_RETRY
}

internal data class OcrRetryPolicy(
    val highResRetryEnabled: Boolean = true,
    val retryOnlyForBand: OcrQualityBand = OcrQualityBand.LOW,
    val maxRetriesPerPage: Int = 1,
    val meaningfulPixelIncreaseRatio: Float = 1.2f,
    val meaningfulLongEdgeIncreasePx: Int = 300
) {
    fun shouldRetryForBand(band: OcrQualityBand): Boolean =
        highResRetryEnabled && maxRetriesPerPage > 0 && band == retryOnlyForBand

    fun isMeaningfullyLarger(
        baseline: OcrRenderPolicy.BitmapSize,
        highRes: OcrRenderPolicy.BitmapSize
    ): Boolean {
        val pixelIncrease = highRes.pixelCount.toDouble() >=
            baseline.pixelCount.toDouble() * meaningfulPixelIncreaseRatio.toDouble()
        val longEdgeIncrease = highRes.longEdge >= baseline.longEdge + meaningfulLongEdgeIncreasePx
        return pixelIncrease || longEdgeIncrease
    }

    fun shouldUseRetryResult(baselineScore: Int, retryScore: Int): Boolean =
        retryScore > baselineScore
}

internal object OcrRenderPolicy {
    data class BitmapSize(val width: Int, val height: Int) {
        val pixelCount: Long = width.toLong() * height.toLong()
        val longEdge: Int = maxOf(width, height)
    }

    fun calculateBitmapSize(
        pageWidth: Int,
        pageHeight: Int,
        mode: OcrRenderMode = OcrRenderMode.BASELINE
    ): BitmapSize {
        val safeWidth = pageWidth.coerceAtLeast(1)
        val safeHeight = pageHeight.coerceAtLeast(1)
        val longEdge = maxOf(safeWidth, safeHeight)
        val targetLongEdge = when (mode) {
            OcrRenderMode.BASELINE -> if (longEdge < LOW_RES_PAGE_EDGE) {
                MIN_OCR_LONG_EDGE
            } else {
                TARGET_OCR_LONG_EDGE
            }
            OcrRenderMode.HIGH_RES_RETRY -> HIGH_RES_RETRY_LONG_EDGE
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
    private const val HIGH_RES_RETRY_LONG_EDGE = 3_000
}
