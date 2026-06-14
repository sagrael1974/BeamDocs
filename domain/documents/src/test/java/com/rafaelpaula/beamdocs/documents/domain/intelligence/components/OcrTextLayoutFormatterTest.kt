package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class OcrTextLayoutFormatterTest {

    private val formatter = OcrTextLayoutFormatter()

    @Test
    fun `preserves OCR paragraph breaks as display blocks`() {
        val layout = formatter.format(
            """
                ING-DiBa AG
                Datum 06.11.2023

                Foreign tax data
                Please review the information below.
            """.trimIndent()
        )

        assertFalse(layout.isEmpty)
        assertEquals(2, layout.blocks.size)
        assertEquals("ING-DiBa AG\nDatum 06.11.2023", layout.blocks[0].lines.joinToString("\n") { it.text })
        assertEquals(
            "ING-DiBa AG\nDatum 06.11.2023\n\nForeign tax data\nPlease review the information below.",
            layout.plainText
        )
    }

    @Test
    fun `exposes stable offsets for later entity highlighting`() {
        val layout = formatter.format("Invoice\nTotal 123,45 EUR")

        val totalLine = layout.blocks.single().lines[1]

        assertEquals("Total 123,45 EUR", totalLine.text)
        assertEquals(layout.plainText.indexOf("Total"), totalLine.startOffset)
        assertEquals(layout.plainText.length, totalLine.endOffset)
        assertEquals(0, layout.blocks.single().startOffset)
        assertEquals(layout.plainText.length, layout.blocks.single().endOffset)
    }

    @Test
    fun `uses structured page and block indexes when available`() {
        val documentText = OcrDocumentText(
            rawText = "Header\nAmount\nFooter",
            extractionReady = "Header Amount Footer",
            matchingReady = "header amount footer",
            lines = listOf(
                OcrTextLine(raw = "Header", normalized = "header", pageIndex = 0, blockIndex = 0, lineIndex = 0),
                OcrTextLine(raw = "Amount", normalized = "amount", pageIndex = 0, blockIndex = 1, lineIndex = 1),
                OcrTextLine(raw = "Footer", normalized = "footer", pageIndex = 1, blockIndex = 0, lineIndex = 2)
            )
        )

        val layout = formatter.format(documentText)

        assertEquals(3, layout.blocks.size)
        assertEquals("Header\n\nAmount\n\nFooter", layout.plainText)
        assertEquals(1, layout.blocks[1].lines.single().sourceLineIndex)
    }
}
