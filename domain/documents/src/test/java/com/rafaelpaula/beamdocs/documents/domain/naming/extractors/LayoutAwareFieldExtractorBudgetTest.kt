package com.rafaelpaula.beamdocs.documents.domain.naming.extractors

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Slice 4a: every layout-aware extractor inspects at most [MAX_CANDIDATES_PER_EXTRACTOR]
 * candidates per document, in document order. Each case places the strongest candidate just
 * past the budget, so the assertion fails if the budget is removed.
 */
class LayoutAwareFieldExtractorBudgetTest {

    private val privacySafetyEvaluator = PrivacySafetyEvaluator()

    @Test
    fun `budget constant stays at the agreed slice 4a value`() {
        assertEquals(12, MAX_CANDIDATES_PER_EXTRACTOR)
    }

    @Test
    fun `issuer extractor ignores candidates beyond the budget`() {
        val lines = buildList {
            repeat(MAX_CANDIDATES_PER_EXTRACTOR) { index ->
                // Late lines need an institution marker to clear the issuer score floor at all,
                // yet every filler still scores below the anchored candidate placed after them.
                val marker = if (index >= 9) " GmbH" else ""
                add(line("Beam Labs Branch $index$marker", index))
            }
            add(line("Seller: Anchored Issuer GmbH", MAX_CANDIDATES_PER_EXTRACTOR))
        }

        val candidate = IssuerFieldExtractor(privacySafetyEvaluator).extract(documentText(lines))

        assertNotNull(candidate)
        assertEquals("Beam Labs Branch 0", candidate?.value)
    }

    @Test
    fun `date extractor ignores candidates beyond the budget`() {
        val lines = buildList {
            repeat(MAX_CANDIDATES_PER_EXTRACTOR) { index ->
                add(line("Position ${index + 1} shipped 0${index % 9 + 1}.03.2023", index))
            }
            add(line("Invoice date: 15.04.2024", MAX_CANDIDATES_PER_EXTRACTOR))
        }

        val candidate = DocumentDateFieldExtractor().extract(documentText(lines))

        assertNotNull(candidate)
        assertNull(candidate?.anchor)
        assertEquals("2023-03-01", candidate?.value)
    }

    @Test
    fun `document number extractor ignores candidates beyond the budget`() {
        val lines = buildList {
            repeat(MAX_CANDIDATES_PER_EXTRACTOR) { index ->
                add(line("Reference: REF-0$index", index))
            }
            add(line("Invoice number: FV-2024-1234", MAX_CANDIDATES_PER_EXTRACTOR))
        }

        val candidate =
            DocumentNumberFieldExtractor(privacySafetyEvaluator).extract(documentText(lines))

        assertNotNull(candidate)
        assertEquals("REF-00", candidate?.value)
    }

    @Test
    fun `amount extractor ignores candidates beyond the budget`() {
        val lines = buildList {
            repeat(MAX_CANDIDATES_PER_EXTRACTOR) { index ->
                add(line("Item ${index + 1} 1${index}.50 EUR", index))
            }
            add(line("Total due: 9 999.99 EUR", MAX_CANDIDATES_PER_EXTRACTOR))
        }

        val candidate = AmountFieldExtractor(privacySafetyEvaluator).extract(documentText(lines))

        assertNotNull(candidate)
        assertEquals("10.50 EUR", candidate?.value)
    }

    private fun documentText(lines: List<OcrTextLine>): OcrDocumentText {
        val raw = lines.joinToString("\n") { it.raw }
        return OcrDocumentText(
            rawText = raw,
            extractionReady = raw,
            matchingReady = lines.joinToString(" ") { it.normalized },
            lines = lines
        )
    }

    private fun line(raw: String, index: Int): OcrTextLine =
        OcrTextLine(
            raw = raw,
            normalized = raw.lowercase(),
            pageIndex = 0,
            blockIndex = index,
            lineIndex = index
        )
}
