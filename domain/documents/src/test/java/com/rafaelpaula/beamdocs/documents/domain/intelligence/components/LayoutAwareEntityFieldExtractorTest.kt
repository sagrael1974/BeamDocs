package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LayoutAwareEntityFieldExtractorTest {

    private val extractor = LayoutAwareEntityFieldExtractor()

    @Test
    fun `adopts high confidence layout candidates and preserves amount as evidence`() {
        val fields = extractor.extract(
            documentText(
                line("Seller: Beam Labs GmbH", page = 0, block = 0, index = 0),
                line("Invoice date: 15.04.2024", page = 0, block = 1, index = 1),
                line("Invoice number: FV-2024-1234", page = 0, block = 2, index = 2),
                line("Total due: 1 249.99 EUR", page = 0, block = 3, index = 3)
            )
        )

        assertEquals("Beam Labs GmbH", fields.issuer)
        assertEquals("2024-04-15", fields.date)
        assertEquals("FV-2024-1234", fields.documentNumber)
        assertEquals("1 249.99 EUR", fields.amount)
    }

    @Test
    fun `does not inspect fields beyond page and line budgets`() {
        val lines = buildList {
            repeat(40) { index -> add(line("body $index", page = 0, block = index, index = index)) }
            add(line("Seller: Overflow GmbH", page = 0, block = 40, index = 40))
            add(line("Seller: Fourth Page GmbH", page = 3, block = 0, index = 41))
        }

        val fields = extractor.extract(documentText(*lines.toTypedArray()))

        assertNull(fields.issuer)
    }

    private fun documentText(vararg lines: OcrTextLine): OcrDocumentText {
        val raw = lines.joinToString("\n") { it.raw }
        return OcrDocumentText(
            rawText = raw,
            extractionReady = raw,
            matchingReady = lines.joinToString(" ") { it.normalized },
            lines = lines.toList()
        )
    }

    private fun line(raw: String, page: Int, block: Int, index: Int): OcrTextLine =
        OcrTextLine(
            raw = raw,
            normalized = raw.lowercase(),
            pageIndex = page,
            blockIndex = block,
            lineIndex = index
        )
}
