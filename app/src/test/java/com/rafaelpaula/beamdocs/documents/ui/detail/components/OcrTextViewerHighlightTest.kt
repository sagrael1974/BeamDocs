package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntitySpan
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntityType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextLayoutFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrTextViewerHighlightTest {

    @Test
    fun `maps global entity offsets to local block highlight ranges`() {
        val readResult = OcrTextEntityReader.default().read("Invoice\n\nTotal 123,45 EUR")
        val layout = readResult.layout
        val block = layout.blocks[1]
        val spans = readResult.entities

        val highlighted = buildHighlightedBlockText(
            block = block,
            entitySpans = spans,
            highlightStyle = SpanStyle(background = Color.Yellow)
        )

        assertEquals("Total 123,45 EUR", highlighted.text)
        assertTrue(
            highlighted.spanStyles.any {
                it.start == "Total ".length &&
                    it.end == "Total 123,45 EUR".length &&
                    it.item.background == Color.Yellow
            }
        )
    }

    @Test
    fun `clips highlight ranges to the rendered block text`() {
        val layout = OcrTextLayoutFormatter().format("IBAN PL61 1090\n\nFooter")
        val block = layout.blocks.first()
        val span = OcrTextEntitySpan(
            type = OcrTextEntityType.IBAN,
            startOffset = "IBAN ".length,
            endOffset = block.endOffset + 10
        )

        val highlighted = buildHighlightedBlockText(
            block = block,
            entitySpans = listOf(span),
            highlightStyle = SpanStyle(background = Color.Yellow)
        )

        assertEquals("IBAN PL61 1090", highlighted.text)
        assertEquals("IBAN ".length, highlighted.spanStyles.single().start)
        assertEquals(highlighted.text.length, highlighted.spanStyles.single().end)
    }

}
