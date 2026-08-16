package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextBlock
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntityScope
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntitySpan
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntityType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLayoutLine
import com.rafaelpaula.beamdocs.documents.ui.contract.buildHighlightedBlockText
import org.junit.Assert.assertEquals
import org.junit.Test

class OcrTextViewerDialogTextTest {

    @Test
    fun highlightedBlockTextStylesEntityInsideBlock() {
        val block = block("IBAN DE30160400000101451301", startOffset = 20)
        val entity = OcrTextEntitySpan(
            type = OcrTextEntityType.IBAN,
            startOffset = 25,
            endOffset = 47,
            scope = OcrTextEntityScope.GLOBAL
        )

        val annotated = buildHighlightedBlockText(
            block = block,
            entitySpans = listOf(entity),
            highlightStyle = SpanStyle(fontWeight = FontWeight.Medium)
        )

        assertEquals("IBAN DE30160400000101451301", annotated.text)
        assertEquals(1, annotated.spanStyles.size)
        assertEquals(5, annotated.spanStyles.single().start)
        assertEquals(27, annotated.spanStyles.single().end)
    }

    @Test
    fun highlightedBlockTextIgnoresEntityOutsideBlock() {
        val block = block("Reference 149593734846", startOffset = 40)
        val entity = OcrTextEntitySpan(
            type = OcrTextEntityType.REFERENCE,
            startOffset = 0,
            endOffset = 12,
            scope = OcrTextEntityScope.GLOBAL
        )

        val annotated = buildHighlightedBlockText(
            block = block,
            entitySpans = listOf(entity),
            highlightStyle = SpanStyle(fontWeight = FontWeight.Medium)
        )

        assertEquals("Reference 149593734846", annotated.text)
        assertEquals(0, annotated.spanStyles.size)
    }

    private fun block(text: String, startOffset: Int): OcrTextBlock =
        OcrTextBlock(
            blockIndex = 0,
            lines = listOf(
                OcrTextLayoutLine(
                    text = text,
                    sourceLineIndex = 0,
                    startOffset = startOffset,
                    endOffset = startOffset + text.length
                )
            ),
            startOffset = startOffset,
            endOffset = startOffset + text.length
        )
}
