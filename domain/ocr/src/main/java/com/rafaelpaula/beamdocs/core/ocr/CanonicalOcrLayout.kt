package com.rafaelpaula.beamdocs.core.ocr

data class CanonicalOcrLayout(
    val layoutVersion: Int,
    val readingOrderVersion: Int,
    val pages: List<CanonicalOcrPage>,
    /**
     * Per-page extraction outcome. Null means unknown: artifacts written before layout version 2
     * carry none, and their coverage must not be read as complete.
     */
    val coverage: OcrExtractionCoverage? = null
) {
    /**
     * Pages without text (recognized as empty or failed) add no separator, so the snapshot, its hash
     * and entity offsets match the text the viewer assembles from the same pages.
     */
    val extractedTextSnapshot: String =
        pages
            .map { page ->
                page.blocks.joinToString(separator = "\n\n") { block ->
                    block.lines.joinToString(separator = "\n") { it.text }
                }
            }
            .filter { it.isNotEmpty() }
            .joinToString(separator = "\n\n")
            .trim()
}

data class CanonicalOcrPage(
    val pageIndex: Int,
    val width: Int?,
    val height: Int?,
    val coordUnit: String,
    val source: String,
    val blocks: List<CanonicalOcrBlock>
)

data class CanonicalOcrBlock(
    val id: String,
    val text: String,
    val bbox: CanonicalOcrBox?,
    val corners: List<CanonicalOcrPoint>,
    val angleDeg: Float?,
    val readingOrderIndex: Int,
    val source: String,
    val lines: List<CanonicalOcrLine>
)

data class CanonicalOcrLine(
    val id: String,
    val text: String,
    val bbox: CanonicalOcrBox?,
    val corners: List<CanonicalOcrPoint>,
    val angleDeg: Float?,
    val readingOrderIndex: Int,
    val source: String
)

data class CanonicalOcrBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

data class CanonicalOcrPoint(
    val x: Float,
    val y: Float
)

object CanonicalOcrLayoutContract {
    /** 2 adds per-page source and [CanonicalOcrLayout.coverage]; version 1 layouts still decode. */
    const val LAYOUT_VERSION = 2
    const val READING_ORDER_VERSION = 1
    const val DERIVED_TEXT_VERSION = 1
    const val COORD_UNIT_UNKNOWN = "UNKNOWN"

    /** Pixels of the bitmap that was handed to bitmap OCR, origin top-left. */
    const val COORD_UNIT_BITMAP_PIXELS = "BITMAP_PX"

    /** Points of the PDF page as the platform reports them, origin top-left. */
    const val COORD_UNIT_PDF_POINTS = "PDF_POINTS"
}
