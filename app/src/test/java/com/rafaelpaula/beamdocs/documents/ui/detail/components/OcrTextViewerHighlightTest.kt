package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntitySpan
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntityType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.GlobalOcrTextEntityDetector
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextLayoutFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrTextViewerHighlightTest {

    @Test
    fun `maps global entity offsets to local block highlight ranges`() {
        val layout = OcrTextLayoutFormatter().format("Invoice\n\nTotal 123,45 EUR")
        val block = layout.blocks[1]
        val spans = GlobalOcrTextEntityDetector().detect(layout)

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

    @Test
    fun `summarizes highest value entity types first`() {
        val accountText = "19 14401101 40003 99026028695"
        val layout = OcrTextLayoutFormatter().format(
            """
                Date: 2026-05-27
                Razem 995,16 PLN
                rachunek bankowy nr: $accountText
            """.trimIndent()
        )
        val amountStart = layout.plainText.indexOf("995,16 PLN")
        val accountStart = layout.plainText.indexOf(accountText)
        val dateStart = layout.plainText.indexOf("2026-05-27")
        val spans = listOf(
            OcrTextEntitySpan(
                type = OcrTextEntityType.DATE,
                startOffset = dateStart,
                endOffset = dateStart + "2026-05-27".length
            ),
            OcrTextEntitySpan(
                type = OcrTextEntityType.AMOUNT,
                startOffset = amountStart,
                endOffset = amountStart + "995,16 PLN".length
            ),
            OcrTextEntitySpan(
                type = OcrTextEntityType.BANK_ACCOUNT,
                startOffset = accountStart,
                endOffset = accountStart + accountText.length
            )
        )

        val summaries = spans.toTopEntitySummaries(layout.plainText)

        assertEquals(OcrTextEntityType.AMOUNT, summaries.first().type)
        assertEquals("995,16 PLN", summaries.first().value)
        assertEquals(OcrTextEntityType.BANK_ACCOUNT, summaries[1].type)
        assertEquals(2, summaries.size)
    }
}
