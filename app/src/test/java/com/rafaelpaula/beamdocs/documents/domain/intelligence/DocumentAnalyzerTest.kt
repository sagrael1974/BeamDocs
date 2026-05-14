package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentAnalyzerTest {

    private val analyzer = DocumentAnalyzer(
        TextCleaner(),
        DocumentTypeClassifier(),
        DocumentEntityExtractor(),
        ConfidenceScorer(),
        DocumentNameGenerator()
    )

    @Test
    fun `should analyze real-world invoice sample`() {
        val ocr = """
            Faktura VAT nr 2026/05/01
            Sprzedawca: SuperMarket Sp. z o.o.
            Data wystawienia: 14.05.2026
            Kwota do zapłaty: 150.00 PLN
        """.trimIndent()
        
        val result = analyzer.analyze(ocr, 0L)
        
        assertEquals(DocumentType.INVOICE, result.documentType)
        assertEquals("SuperMarket Sp. z o.o.", result.entities.issuer)
        assertTrue("Date mismatch: ${result.entities.date}", result.entities.date?.contains("2026-05-01") == true)
        assertTrue("Name should contain issuer", result.suggestedName.contains("SuperMarket"))
        assertTrue("Name should contain date", result.suggestedName.contains("2026-05-01"))
        assertTrue("Confidence too low: ${result.confidence.overall}", result.confidence.overall >= 0.6f)
    }
}
