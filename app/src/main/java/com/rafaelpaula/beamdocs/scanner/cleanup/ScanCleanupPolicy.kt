package com.rafaelpaula.beamdocs.scanner.cleanup

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class ScanRenderSize(
    val width: Int,
    val height: Int
) {
    val pixelCount: Long = width.toLong() * height.toLong()
}

object ScanCleanupPolicy {
    const val MAX_LONG_EDGE = 2200
    const val MAX_PIXELS = 3_600_000
    const val MIN_SHORT_EDGE = 360

    fun renderSizeForPage(
        pageWidth: Int,
        pageHeight: Int,
        maxLongEdge: Int = MAX_LONG_EDGE,
        maxPixels: Int = MAX_PIXELS,
        minShortEdge: Int = MIN_SHORT_EDGE
    ): ScanRenderSize? {
        if (pageWidth <= 0 || pageHeight <= 0) return null

        val longer = max(pageWidth, pageHeight).toDouble()
        val shorter = min(pageWidth, pageHeight).toDouble()
        val longEdgeScale = maxLongEdge / longer
        val pixelScale = sqrt(maxPixels / (pageWidth.toDouble() * pageHeight.toDouble()))
        val scale = min(1.0, min(longEdgeScale, pixelScale))

        val width = (pageWidth * scale).roundToInt().coerceAtLeast(1)
        val height = (pageHeight * scale).roundToInt().coerceAtLeast(1)
        if (min(width, height) < minShortEdge) return null

        return ScanRenderSize(width, height)
    }

    fun mapLuminance(luminance: Int): Int {
        val value = luminance.coerceIn(0, 255)
        val stretched = ((value - 18) * 255f / 222f).roundToInt().coerceIn(0, 255)
        val contrasted = ((stretched - 128) * 1.08f + 128).roundToInt().coerceIn(0, 255)
        val whitened = when {
            contrasted >= 205 -> contrasted + ((255 - contrasted) * 0.48f).roundToInt()
            contrasted >= 165 -> contrasted + ((255 - contrasted) * 0.22f).roundToInt()
            else -> contrasted
        }
        return whitened.coerceIn(0, 255)
    }
}
