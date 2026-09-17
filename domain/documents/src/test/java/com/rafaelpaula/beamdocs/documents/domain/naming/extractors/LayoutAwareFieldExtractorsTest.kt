package com.rafaelpaula.beamdocs.documents.domain.naming.extractors

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import com.rafaelpaula.beamdocs.documents.domain.naming.ForbiddenNameCategory
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceBand
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceComponent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutAwareFieldExtractorsTest {

    private val privacySafetyEvaluator = PrivacySafetyEvaluator()

    @Test
    fun `issuer extractor prefers anchored header line with layout metadata`() {
        val candidate = IssuerFieldExtractor(privacySafetyEvaluator).extract(
            ocrText(
                "Invoice",
                "Seller: Beam Labs GmbH",
                "Customer: Anna Kowalska",
                "Total 49.99 EUR"
            )
        )

        assertNotNull(candidate)
        candidate!!
        assertEquals("Beam Labs GmbH", candidate.value)
        assertEquals(PrivacySafetyBand.HIGH, candidate.privacySafety.band)
        assertEquals(SemanticConfidenceBand.HIGH, candidate.semanticConfidence.band)
        assertEquals(1, candidate.sourceLineIndex)
        assertEquals("seller", candidate.anchor)
        assertClosedComponents(candidate.semanticConfidence.components.keys)
    }

    @Test
    fun `issuer extractor skips a payment term header`() {
        val candidate = IssuerFieldExtractor(privacySafetyEvaluator).extract(
            ocrText(
                "Zahlbar an Beam Labs GmbH innerhalb 14 Tagen",
                "Beam Labs GmbH",
                "Rechnung"
            )
        )

        assertEquals("Beam Labs GmbH", candidate?.value)
    }

    @Test
    fun `issuer extractor keeps person-like issuer as medium suppression candidate`() {
        val candidate = IssuerFieldExtractor(privacySafetyEvaluator).extract(
            ocrText(
                "Seller: Anna Kowalska",
                "Invoice number FV-2024-1234",
                "Total 49.99 EUR"
            )
        )

        assertNotNull(candidate)
        candidate!!
        assertEquals(PrivacySafetyBand.MEDIUM, candidate.privacySafety.band)
        assertEquals(setOf(ForbiddenNameCategory.PERSON_NAME), candidate.forbiddenCategories)
    }

    @Test
    fun `date extractor uses document date anchor and skips personal dates`() {
        val candidate = DocumentDateFieldExtractor().extract(
            ocrText(
                "Patient: Redacted",
                "Date of birth: 02.01.1988",
                "Invoice date: 15.04.2024",
                "Due date: 30.04.2024"
            )
        )

        assertNotNull(candidate)
        candidate!!
        assertEquals("2024-04-15", candidate.value)
        assertEquals(PrivacySafetyBand.HIGH, candidate.privacySafety.band)
        assertEquals("invoice date", candidate.anchor)
        assertEquals("dd-mm-yyyy", candidate.format)
    }

    @Test
    fun `document number extractor requires anchor and rejects account contexts`() {
        val extractor = DocumentNumberFieldExtractor(privacySafetyEvaluator)

        val safeCandidate = extractor.extract(
            ocrText(
                "Invoice number: FV-2024-1234",
                "Total 49.99 EUR"
            )
        )
        val accountCandidate = extractor.extract(
            ocrText(
                "IBAN DE12 5001 0517 5433 5989 49",
                "Account number: 1234567890123456"
            )
        )

        assertNotNull(safeCandidate)
        safeCandidate!!
        assertEquals("FV-2024-1234", safeCandidate.value)
        assertEquals(PrivacySafetyBand.HIGH, safeCandidate.privacySafety.band)
        assertFalse(safeCandidate.forbiddenCategories.contains(ForbiddenNameCategory.LONG_IDENTIFIER))
        assertFalse(safeCandidate.forbiddenCategories.contains(ForbiddenNameCategory.ACCOUNT_NUMBER))
        assertNull(accountCandidate)
    }

    @Test
    fun `amount extractor marks monetary values as low privacy candidates`() {
        val candidate = AmountFieldExtractor(privacySafetyEvaluator).extract(
            ocrText(
                "Invoice number: FV-2024-1234",
                "Total due: 1 249.99 EUR"
            )
        )

        assertNotNull(candidate)
        candidate!!
        assertEquals("1 249.99 EUR", candidate.value)
        assertEquals(PrivacySafetyBand.LOW, candidate.privacySafety.band)
        assertTrue(candidate.forbiddenCategories.contains(ForbiddenNameCategory.AMOUNT))
        assertEquals("currency_amount", candidate.format)
    }

    @Test
    fun `amount extractor does not treat bare dates as amounts`() {
        val candidate = AmountFieldExtractor(privacySafetyEvaluator).extract(
            ocrText(
                "Invoice date: 15.04.2024",
                "Service period: 01.04.2024 - 30.04.2024"
            )
        )

        assertNull(candidate)
    }

    private fun ocrText(vararg rawLines: String): OcrDocumentText {
        val lines = rawLines.mapIndexed { index, raw ->
            OcrTextLine(
                raw = raw,
                normalized = raw.lowercase(),
                pageIndex = 0,
                blockIndex = index,
                lineIndex = index
            )
        }
        return OcrDocumentText(
            rawText = rawLines.joinToString("\n"),
            extractionReady = rawLines.joinToString("\n"),
            matchingReady = rawLines.joinToString("\n") { it.lowercase() },
            lines = lines
        )
    }

    private fun assertClosedComponents(components: Set<SemanticConfidenceComponent>) {
        assertTrue(components.isNotEmpty())
        assertFalse(components.contains(SemanticConfidenceComponent.OCR_SIGNAL))
        assertTrue(SemanticConfidenceComponent.entries.containsAll(components))
    }
}
