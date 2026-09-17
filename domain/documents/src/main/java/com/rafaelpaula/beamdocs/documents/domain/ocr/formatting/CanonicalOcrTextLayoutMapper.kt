package com.rafaelpaula.beamdocs.documents.domain.ocr.formatting

import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayout
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextBlock
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLayout
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLayoutLine

/**
 * The stored canonical layout as the one text the viewer renders, selects, copies and shares.
 * [OcrReadingOrderPolicy] decides the order of each page's paragraphs and is the only step allowed
 * to join two of them; this mapper only lays that result out and records where every line landed,
 * so entity highlights index exactly the text on screen.
 */
object CanonicalOcrTextLayoutMapper {

    fun toLayout(canonical: CanonicalOcrLayout): OcrTextLayout {
        val layoutBlocks = mutableListOf<OcrTextBlock>()
        val plainText = StringBuilder()
        var displayBlockIndex = 0

        canonical.pages
            .sortedBy { it.pageIndex }
            .forEach { page ->
                OcrReadingOrderPolicy.present(page).forEach { lineTexts ->
                    if (lineTexts.isEmpty()) return@forEach

                    if (plainText.isNotEmpty()) {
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

    private const val BLOCK_SEPARATOR = "\n\n"
}
