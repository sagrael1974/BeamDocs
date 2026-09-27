package com.rafaelpaula.beamdocs.documents.domain.intelligence

/**
 * Stable text input for Smart Recognition.
 *
 * This starts as a lossless wrapper around the current cleaned OCR text. Future
 * slices can attach ML Kit page/block/line geometry without changing the
 * understanding pipeline contract again.
 */
data class OcrDocumentText(
    val rawText: String,
    val extractionReady: String,
    val matchingReady: String,
    val lines: List<OcrTextLine>,
    val source: OcrTextSource = OcrTextSource.OCR,
    val quality: OcrTextQuality = OcrTextQuality.UNKNOWN,
    val structuralSegments: List<OcrTextStructuralSegment> = emptyList()
) {
    val rawLines: List<String> = lines.map { it.raw }
    val normalizedLines: List<String> = lines.map { it.normalized }
}

data class OcrTextLine(
    val raw: String,
    val normalized: String,
    val pageIndex: Int? = null,
    val blockIndex: Int? = null,
    val lineIndex: Int,
    /** Where the line sits on its page; null when the engine reported no usable geometry. */
    val bounds: OcrRelativeBounds? = null
)

/**
 * A line box as fractions of its page, origin top-left, so rules can read
 * "near the top" without knowing pixels, points or Android types. Held in
 * memory for one analysis only; never persisted.
 */
data class OcrRelativeBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    companion object {
        /** Tolerance for boxes that overshoot the page edge by a rounding pixel or two. */
        private const val EDGE_TOLERANCE = 0.02f

        /**
         * Null for a missing or degenerate page size, an inverted box or a box that lies
         * outside the page: bad geometry is no geometry, never a confident position.
         */
        fun fromPage(
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            pageWidth: Int,
            pageHeight: Int
        ): OcrRelativeBounds? {
            if (pageWidth <= 0 || pageHeight <= 0) return null
            val values = listOf(left, top, right, bottom)
            if (values.any { !it.isFinite() }) return null
            val relative = OcrRelativeBounds(
                left = left / pageWidth,
                top = top / pageHeight,
                right = right / pageWidth,
                bottom = bottom / pageHeight
            )
            val fraction = -EDGE_TOLERANCE..(1f + EDGE_TOLERANCE)
            val inside = listOf(relative.left, relative.top, relative.right, relative.bottom).all { it in fraction }
            if (!inside || relative.right <= relative.left || relative.bottom <= relative.top) return null
            return OcrRelativeBounds(
                left = relative.left.coerceIn(0f, 1f),
                top = relative.top.coerceIn(0f, 1f),
                right = relative.right.coerceIn(0f, 1f),
                bottom = relative.bottom.coerceIn(0f, 1f)
            )
        }
    }
}

enum class OcrTextSource {
    OCR,
    NATIVE_PDF_TEXT,

    /** Native PDF text on some pages, bitmap OCR on others. */
    MIXED,
    MANUAL_FIXTURE
}

enum class OcrTextQuality {
    UNKNOWN,
    REAL_OCR,
    DEGRADED_OCR,
    SYNTHETIC_OCR,
    NATIVE_PDF_TEXT
}

data class OcrTextStructuralSegment(
    val type: OcrTextStructuralSegmentType,
    val pageIndex: Int,
    val startBlockIndex: Int,
    val endBlockIndex: Int,
    val startOffset: Int,
    val endOffset: Int,
    val confidence: Int,
    val reason: String
)

enum class OcrTextStructuralSegmentType {
    HEADER,
    ADDRESS,
    PAYMENT,
    BODY,
    FOOTER,
    TABLE_LIKE
}
