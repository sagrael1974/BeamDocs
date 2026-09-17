package com.rafaelpaula.beamdocs.core.ocr

object CanonicalOcrLayoutBuilder {

    /**
     * One canonical page per page that went through native text or bitmap OCR, keeping its original
     * index and its own source. Skipped pages have no layout page; the coverage carries them.
     */
    fun fromExtraction(extraction: OcrExtractionResult): CanonicalOcrLayout {
        val blocksByPage = extraction.blocks.groupBy { it.pageIndex }
        val geometryByPage = extraction.pageGeometry.associateBy { it.pageIndex }
        val processedPages = extraction.coverage.pages.filter { it.outcome.pageSource != null }
        val flatTextPageIndex = processedPages.firstOrNull()?.pageIndex
        val pages = processedPages.map { pageCoverage ->
            val pageIndex = pageCoverage.pageIndex
            val source = requireNotNull(pageCoverage.outcome.pageSource).name
            val pageBlocks = blocksByPage[pageIndex]
                ?.sortedBy { it.blockIndex }
                ?.mapIndexed { orderIndex, block ->
                    block.toCanonicalBlock(
                        pageIndex = pageIndex,
                        source = source,
                        readingOrderIndex = orderIndex
                    )
                }
                ?: if (pageIndex == flatTextPageIndex) {
                    flatTextBlocks(extraction = extraction, pageIndex = pageIndex, source = source)
                } else {
                    emptyList()
                }

            val geometry = geometryByPage[pageIndex]
            CanonicalOcrPage(
                pageIndex = pageIndex,
                width = geometry?.width,
                height = geometry?.height,
                coordUnit = geometry?.coordUnit ?: CanonicalOcrLayoutContract.COORD_UNIT_UNKNOWN,
                source = source,
                blocks = pageBlocks
            )
        }

        return CanonicalOcrLayout(
            layoutVersion = CanonicalOcrLayoutContract.LAYOUT_VERSION,
            readingOrderVersion = CanonicalOcrLayoutContract.READING_ORDER_VERSION,
            pages = pages,
            coverage = extraction.coverage
        )
    }

    private fun OcrExtractedTextBlock.toCanonicalBlock(
        pageIndex: Int,
        source: String,
        readingOrderIndex: Int
    ): CanonicalOcrBlock {
        val orderedLines = lines.sortedBy { it.lineIndex }
        val canonicalLines = orderedLines.mapIndexed { orderIndex, line ->
            val lineBox = line.bounds ?: OcrCornerGeometry.boundsOf(line.corners)
            CanonicalOcrLine(
                id = lineId(pageIndex = pageIndex, blockIndex = blockIndex, lineIndex = line.lineIndex),
                text = line.text,
                bbox = lineBox,
                corners = line.corners.takeUnless { OcrCornerGeometry.addNothingBeyond(it, lineBox) }
                    ?: emptyList(),
                angleDeg = line.angleDeg ?: OcrCornerGeometry.angleDegOf(line.corners),
                readingOrderIndex = orderIndex,
                source = source
            )
        }

        val blockBox = bounds ?: OcrCornerGeometry.boundsOf(corners)
        return CanonicalOcrBlock(
            id = blockId(pageIndex = pageIndex, blockIndex = blockIndex),
            text = canonicalLines.joinToString(separator = "\n") { it.text },
            bbox = blockBox,
            corners = corners.takeUnless { OcrCornerGeometry.addNothingBeyond(it, blockBox) }
                ?: emptyList(),
            angleDeg = angleDeg ?: OcrCornerGeometry.angleDegOf(corners),
            readingOrderIndex = readingOrderIndex,
            source = source,
            lines = canonicalLines
        )
    }

    /** Text with no block structure has no page of its own; it stays on the first processed page. */
    private fun flatTextBlocks(
        extraction: OcrExtractionResult,
        pageIndex: Int,
        source: String
    ): List<CanonicalOcrBlock> {
        if (extraction.text.isBlank()) return emptyList()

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
