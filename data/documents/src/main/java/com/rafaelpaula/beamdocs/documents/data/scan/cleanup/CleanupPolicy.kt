package com.rafaelpaula.beamdocs.documents.data.scan.cleanup

import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal data class CleanupPolicy(
    val maxBitmapWidth: Int = 2_200,
    val maxBitmapHeight: Int = 2_200,
    val maxPixelCount: Int = 3_600_000,
    val minShortEdge: Int = 360,
    val minOutputFileBytes: Long = 512L,
    val maxWhitePixelRatio: Float = 0.985f,
    val minDarkPixelRetentionRatio: Float = 0.65f,
    val minMidtoneRetentionRatio: Float = 0.08f,
    val backgroundTileSize: Int = 72,
    val backgroundPercentile: Int = 88,
    val targetBackground: Int = 242
) {
    fun renderSizeForPage(pageWidth: Int, pageHeight: Int): ScanRenderSize? {
        if (pageWidth <= 0 || pageHeight <= 0) return null

        val widthScale = maxBitmapWidth / pageWidth.toDouble()
        val heightScale = maxBitmapHeight / pageHeight.toDouble()
        val pixelScale = sqrt(maxPixelCount / (pageWidth.toDouble() * pageHeight.toDouble()))
        val scale = min(1.0, min(widthScale, min(heightScale, pixelScale)))

        val width = (pageWidth * scale).roundToInt().coerceAtLeast(1)
        val height = (pageHeight * scale).roundToInt().coerceAtLeast(1)
        if (min(width, height) < minShortEdge) return null
        if (width > maxBitmapWidth || height > maxBitmapHeight) return null

        return ScanRenderSize(width, height).takeIf { it.pixelCount <= maxPixelCount }
    }
}
data class ScanRenderSize(
    val width: Int,
    val height: Int
) {
    val pixelCount: Long = width.toLong() * height.toLong()
}

internal fun Int.coerceLuminance(): Int = coerceIn(0, 255)

internal fun rgbToLuminance(pixel: Int): Int {
    val red = (pixel shr 16) and 0xff
    val green = (pixel shr 8) and 0xff
    val blue = pixel and 0xff
    return (red * 0.299f + green * 0.587f + blue * 0.114f).roundToInt().coerceLuminance()
}
