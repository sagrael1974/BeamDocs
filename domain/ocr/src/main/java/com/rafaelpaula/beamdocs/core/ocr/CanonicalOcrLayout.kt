package com.rafaelpaula.beamdocs.core.ocr

data class CanonicalOcrLayout(
    val layoutVersion: Int,
    val readingOrderVersion: Int,
    val pages: List<CanonicalOcrPage>
) {
    val extractedTextSnapshot: String =
        pages.joinToString(separator = "\n\n") { page ->
            page.blocks.joinToString(separator = "\n\n") { block ->
                block.lines.joinToString(separator = "\n") { it.text }
            }
        }.trim()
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
    const val LAYOUT_VERSION = 1
    const val READING_ORDER_VERSION = 1
    const val DERIVED_TEXT_VERSION = 1
    const val COORD_UNIT_UNKNOWN = "UNKNOWN"
}
