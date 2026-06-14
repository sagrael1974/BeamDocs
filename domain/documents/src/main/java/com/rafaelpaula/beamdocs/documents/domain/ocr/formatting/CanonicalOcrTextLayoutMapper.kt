package com.rafaelpaula.beamdocs.documents.domain.ocr.formatting

import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayout
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextBlock
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLayout
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLayoutLine

object CanonicalOcrTextLayoutMapper {

    fun toLayout(canonical: CanonicalOcrLayout): OcrTextLayout {
        val layoutBlocks = mutableListOf<OcrTextBlock>()
        val plainText = StringBuilder()
        var displayBlockIndex = 0

        canonical.pages
            .sortedBy { it.pageIndex }
            .forEachIndexed { pagePosition, page ->
                if (pagePosition > 0 && plainText.isNotEmpty()) {
                    plainText.append(BLOCK_SEPARATOR)
                }

                page.blocks
                    .sortedBy { it.readingOrderIndex }
                    .forEach { block ->
                        val lineTexts = block.lines
                            .sortedBy { it.readingOrderIndex }
                            .map { it.text.trim() }
                            .filter { it.isNotBlank() }
                            .ifEmpty {
                                block.text
                                    .lines()
                                    .map { it.trim() }
                                    .filter { it.isNotBlank() }
                            }
                        if (lineTexts.isEmpty()) return@forEach

                        if (plainText.isNotEmpty() && !plainText.endsWith(BLOCK_SEPARATOR)) {
                            plainText.append(BLOCK_SEPARATOR)
                        }

                        val blockStart = plainText.length
                        val lines = lineTexts.mapIndexed { lineIndex, text ->
                            if (lineIndex > 0) {
                                plainText.append('\n')
                            }
                            val lineStart = plainText.length
                            plainText.append(text)
                            OcrTextLayoutLine(
                                text = text,
                                sourceLineIndex = lineIndex,
                                startOffset = lineStart,
                                endOffset = plainText.length
                            )
                        }

                        layoutBlocks += OcrTextBlock(
                            blockIndex = displayBlockIndex++,
                            lines = lines,
                            startOffset = blockStart,
                            endOffset = plainText.length
                        )
                    }
            }

        return OcrTextLayout(
            blocks = layoutBlocks,
            plainText = plainText.toString().trim()
        )
    }

    private fun StringBuilder.endsWith(value: String): Boolean =
        length >= value.length && substring(length - value.length, length) == value

    private const val BLOCK_SEPARATOR = "\n\n"
}
