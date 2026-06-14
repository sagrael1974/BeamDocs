package com.rafaelpaula.beamdocs.core.ocr

object CanonicalOcrLayoutBuilder {

    fun fromExtraction(extraction: OcrExtractionResult): CanonicalOcrLayout {
        val blocksByPage = extraction.blocks.groupBy { it.pageIndex }
        val pages = (0 until extraction.pageCount).map { pageIndex ->
            val source = extraction.source.name
            val pageBlocks = blocksByPage[pageIndex]
                ?.sortedBy { it.blockIndex }
                ?.mapIndexed { orderIndex, block ->
                    block.toCanonicalBlock(
                        pageIndex = pageIndex,
                        source = source,
                        readingOrderIndex = orderIndex
                    )
                }
                ?: fallbackBlocksForPage(
                    extraction = extraction,
                    pageIndex = pageIndex,
                    source = source
                )

            CanonicalOcrPage(
                pageIndex = pageIndex,
                width = null,
                height = null,
                coordUnit = CanonicalOcrLayoutContract.COORD_UNIT_UNKNOWN,
                source = source,
                blocks = pageBlocks
            )
        }

        return CanonicalOcrLayout(
            layoutVersion = CanonicalOcrLayoutContract.LAYOUT_VERSION,
            readingOrderVersion = CanonicalOcrLayoutContract.READING_ORDER_VERSION,
            pages = pages
        )
    }

    private fun OcrExtractedTextBlock.toCanonicalBlock(
        pageIndex: Int,
        source: String,
        readingOrderIndex: Int
    ): CanonicalOcrBlock {
        val orderedLines = lines.sortedBy { it.lineIndex }
        val canonicalLines = orderedLines.mapIndexed { orderIndex, line ->
            CanonicalOcrLine(
                id = lineId(pageIndex = pageIndex, blockIndex = blockIndex, lineIndex = line.lineIndex),
                text = line.text,
                bbox = null,
                corners = emptyList(),
                angleDeg = null,
                readingOrderIndex = orderIndex,
                source = source
            )
        }

        return CanonicalOcrBlock(
            id = blockId(pageIndex = pageIndex, blockIndex = blockIndex),
            text = canonicalLines.joinToString(separator = "\n") { it.text },
            bbox = null,
            corners = emptyList(),
            angleDeg = null,
            readingOrderIndex = readingOrderIndex,
            source = source,
            lines = canonicalLines
        )
    }

    private fun fallbackBlocksForPage(
        extraction: OcrExtractionResult,
        pageIndex: Int,
        source: String
    ): List<CanonicalOcrBlock> {
        if (pageIndex != 0 || extraction.text.isBlank()) return emptyList()

        return extraction.text
            .split(Regex("\\n\\s*\\n"))
            .map { paragraph -> paragraph.lines().map { it.trim() }.filter(String::isNotBlank) }
            .filter { it.isNotEmpty() }
            .mapIndexed { blockIndex, lines ->
                val canonicalLines = lines.mapIndexed { lineIndex, text ->
                    CanonicalOcrLine(
                        id = lineId(pageIndex = pageIndex, blockIndex = blockIndex, lineIndex = lineIndex),
                        text = text,
                        bbox = null,
                        corners = emptyList(),
                        angleDeg = null,
                        readingOrderIndex = lineIndex,
                        source = source
                    )
                }
                CanonicalOcrBlock(
                    id = blockId(pageIndex = pageIndex, blockIndex = blockIndex),
                    text = canonicalLines.joinToString(separator = "\n") { it.text },
                    bbox = null,
                    corners = emptyList(),
                    angleDeg = null,
                    readingOrderIndex = blockIndex,
                    source = source,
                    lines = canonicalLines
                )
            }
    }

    private fun blockId(pageIndex: Int, blockIndex: Int): String = "p${pageIndex}_b$blockIndex"

    private fun lineId(pageIndex: Int, blockIndex: Int, lineIndex: Int): String =
        "p${pageIndex}_b${blockIndex}_l$lineIndex"
}
