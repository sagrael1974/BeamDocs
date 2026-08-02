package com.rafaelpaula.beamdocs.core.file

object PdfProcessingPolicy {
    data class BitmapSize(val width: Int, val height: Int)

    const val MAX_PDF_PAGES = 150
    const val MAX_OCR_PAGES = 30
    const val MAX_SIGNING_PAGES = 30
    const val MAX_PDF_FILE_BYTES = 50L * 1024L * 1024L
    const val MAX_OCR_PIXELS = 5_000_000L
    const val MAX_SIGNING_RENDER_PIXELS = 4_000_000L
    const val MAX_VIEWER_RENDER_PIXELS = 6_000_000L
    const val VIEWER_CACHE_PAGE_COUNT = 5
    const val SIGNING_RENDER_MAX_WIDTH = 1_600
    const val SIGNING_PREVIEW_MAX_WIDTH = 1_200
    const val A4_WIDTH_PT = 595
    const val A4_HEIGHT_PT = 842
    const val A4_TOLERANCE_PT = 3
    const val A4_MARGIN_PT = 32
    const val A4_TARGET_DPI = 240
    const val A4_MAX_MEGAPIXELS_PER_PAGE = 9.0
    const val A4_MAX_BYTES_PER_PAGE = 36L * 1024L * 1024L

    fun isWithinFileSizeLimit(sizeBytes: Long): Boolean = sizeBytes <= MAX_PDF_FILE_BYTES

    fun isWithinPageLimit(pageCount: Int): Boolean = pageCount in 1..MAX_PDF_PAGES

    fun isWithinOcrPageLimit(pageCount: Int): Boolean = pageCount in 1..MAX_OCR_PAGES

    fun isWithinSigningPageLimit(pageCount: Int): Boolean = pageCount in 1..MAX_SIGNING_PAGES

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

    fun calculateViewerRenderSize(
        pageWidth: Int,
        pageHeight: Int,
        targetWidth: Int
    ): BitmapSize =
        calculateBoundedBitmapSize(
            pageWidth = pageWidth,
            pageHeight = pageHeight,
            targetWidth = targetWidth,
            maxPixels = MAX_VIEWER_RENDER_PIXELS
        )

    fun calculateA4NormalizationRenderSize(pageWidthPt: Int, pageHeightPt: Int): BitmapSize? {
        if (pageWidthPt <= 0 || pageHeightPt <= 0) return null

        val rawWidthPx = pageWidthPt / POINTS_PER_INCH * A4_TARGET_DPI
        val rawHeightPx = pageHeightPt / POINTS_PER_INCH * A4_TARGET_DPI
        val rawPixels = rawWidthPx * rawHeightPx
        if (!rawPixels.isFinite() || rawPixels <= 0f) return null

        val maxPixelsByBytes = A4_MAX_BYTES_PER_PAGE / BYTES_PER_ARGB_8888_PIXEL
        val capPixels = minOf(
            (A4_MAX_MEGAPIXELS_PER_PAGE * 1_000_000.0).toLong(),
            maxPixelsByBytes
        ).coerceAtLeast(1L)
        val scale = minOf(1f, kotlin.math.sqrt(capPixels.toFloat() / rawPixels))

        return BitmapSize(
            width = kotlin.math.round(rawWidthPx * scale).toInt().coerceAtLeast(1),
            height = kotlin.math.round(rawHeightPx * scale).toInt().coerceAtLeast(1)
        )
    }

    private const val POINTS_PER_INCH = 72f
    private const val BYTES_PER_ARGB_8888_PIXEL = 4L
}
