package com.rafaelpaula.beamdocs.core.file

object PdfProcessingPolicy {
    data class BitmapSize(val width: Int, val height: Int)

    const val MAX_PDF_PAGES = 30
    const val MAX_PDF_FILE_BYTES = 50L * 1024L * 1024L
    const val MAX_OCR_PIXELS = 5_000_000L
    const val MAX_SIGNING_RENDER_PIXELS = 4_000_000L
    const val SIGNING_RENDER_MAX_WIDTH = 1_600
    const val SIGNING_PREVIEW_MAX_WIDTH = 1_200

    fun isWithinFileSizeLimit(sizeBytes: Long): Boolean = sizeBytes <= MAX_PDF_FILE_BYTES

    fun isWithinPageLimit(pageCount: Int): Boolean = pageCount in 1..MAX_PDF_PAGES

    fun calculateBoundedBitmapSize(
        pageWidth: Int,
        pageHeight: Int,
        targetWidth: Int,
        maxPixels: Long
    ): BitmapSize {
        val safePageWidth = pageWidth.coerceAtLeast(1)
        val safePageHeight = pageHeight.coerceAtLeast(1)
        val safeTargetWidth = targetWidth.coerceAtLeast(1)
        val rawHeight = (safeTargetWidth.toFloat() / safePageWidth * safePageHeight)
            .toInt()
            .coerceAtLeast(1)
        val rawPixels = safeTargetWidth.toLong() * rawHeight.toLong()

        if (rawPixels <= maxPixels) {
            return BitmapSize(safeTargetWidth, rawHeight)
        }

        val scale = kotlin.math.sqrt(maxPixels.toDouble() / rawPixels.toDouble()).toFloat()
        return BitmapSize(
            width = (safeTargetWidth * scale).toInt().coerceAtLeast(1),
            height = (rawHeight * scale).toInt().coerceAtLeast(1)
        )
    }
}
