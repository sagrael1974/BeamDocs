package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.*
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentAnalyzerTest {

    private val analyzer = DocumentAnalyzer(
        TextCleaner(),
        OcrTextEntityReader.default(),
        DocumentCandidateExtractor(
            DocumentTypeClassifier(),
            DocumentEntityExtractor()
        ),
        DocumentUnderstandingEngine(
            ConfidenceScorer(),
            DocumentNameGenerator(PrivacySafetyEvaluator())
        ),
        NoOpDocumentTypeModelClassifier()
    )

    @Test
    fun `should analyze approved document intelligence manifest fixtures`() {
        DocumentIntelligenceManifest.readApproved(javaClass).forEach { case ->
            val ocr = readFixture(case.fileName)
            val result = analyzer.analyze(ocr, case.createdAtMillis)

            assertEquals("Type mismatch for ${case.caseId}", case.expectedType, result.documentType)
            assertEquals("Category mismatch for ${case.caseId}", case.expectedCategoryKey, result.documentType.categoryKey)

            case.expectedIssuer?.let { expectedIssuer ->
                val normalizedIssuer = normalizeForMatch(result.entities.issuer ?: "")
                val normalizedExpectedIssuer = normalizeForMatch(expectedIssuer)
                assertTrue("Issuer mismatch for ${case.caseId}: ${result.entities.issuer}", normalizedIssuer.contains(normalizedExpectedIssuer))
            }

            case.expectedTitle?.let { expectedTitle ->
                val normalizedTitle = normalizeForMatch(result.entities.documentTitle ?: "")
                assertTrue("Title mismatch for ${case.caseId}: ${result.entities.documentTitle}", normalizedTitle.contains(normalizeForMatch(expectedTitle)))
            }

            if (case.requiresNoDate) {
                assertNull("Date should be empty for ${case.caseId}: ${result.entities.date}", result.entities.date)
            } else {
                case.expectedDate?.let { expectedDate ->
                    assertEquals("Date mismatch for ${case.caseId}", expectedDate, result.entities.date)
                }
            }

            val normalizedName = normalizeForMatch(result.suggestedName)
            case.nameMustContain.forEach { part ->
                assertTrue("Suggested name should contain '$part' for ${case.caseId}: ${result.suggestedName}", normalizedName.contains(normalizeForMatch(part)))
            }
            case.nameMustNotContain.forEach { part ->
                assertTrue("Suggested name should NOT contain '$part' for ${case.caseId}: ${result.suggestedName}", !normalizedName.contains(normalizeForMatch(part)))
            }

            case.minConfidence?.let { minConfidence ->
                assertTrue("Confidence too low for ${case.caseId}: ${result.confidence.overall}", result.confidence.overall >= minConfidence)
            }
            case.maxConfidence?.let { maxConfidence ->
                assertTrue("Confidence too high for ${case.caseId}: ${result.confidence.overall}", result.confidence.overall <= maxConfidence)
            }
        }
    }

    private fun normalizeForMatch(text: String): String {
        return java.text.Normalizer.normalize(text.lowercase(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace("ł", "l")
    }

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
        assertTrue("Date mismatch: ${result.entities.date}", result.entities.date?.contains("2026-05-14") == true)
        assertTrue("Name should contain issuer", result.suggestedName.contains("SuperMarket"))
        assertTrue("Name should contain date", result.suggestedName.contains("2026-05-14"))
        assertTrue("Confidence too low: ${result.confidence.overall}", result.confidence.overall >= 0.5f)
    }

    @Test
    fun `should not turn generic document with issuer date and amount into confident smart result`() {
        val result = analyzer.analyze(readFixture("other_with_issuer_date_amount.txt"), 0L)

        assertEquals(DocumentType.OTHER, result.documentType)
        assertTrue(
            "Generic document should stay below visible suggestion threshold, was ${result.confidence.overall}",
            result.confidence.overall < 0.4f
        )
    }

    @Test
    fun `should suggest official warning name instead of bank name for German fine notice`() {
        val result = analyzer.analyze(
            """
                LAND BRANDENBURG
                Zentrale Bußgeldstelle
                Verwarnung mit Anhörung
                Herr Max Muster
                Tatvorwurf: Geschwindigkeitsüberschreitung
                Verwarnungsgeld von 40,00 EUR
                Bankverbindung
                IBAN DE00 0000 0000 0000 0000 00
                Kreditinstitut DEUTSCHE BUNDESBANK
            """.trimIndent(),
            0L
        )

        assertEquals(DocumentType.OFFICIAL_LETTER, result.documentType)
        assertTrue("Suggested name should use warning title: ${result.suggestedName}", result.suggestedName.contains("Verwarnung"))
        assertTrue("Suggested name should not use generic bank name: ${result.suggestedName}", !result.suggestedName.contains("Bank"))
    }

    @Test
    fun `should suggest official payment notice name instead of bank folder for parking notice`() {
        val result = analyzer.analyze(
            """
                PARKRAUM SERVICE
                Zahlungsaufforderung
                Datum: 03.06.2026
                Tatvorwurf: Parken ohne Parkscheibe
                Vertragsstrafe/Kontrollentgelt: 36,00 EUR
                zahlbar innerhalb 7 Tagen
                Bankverbindung
                IBAN DE00 0000 0000 0000 0000 00
            """.trimIndent(),
            0L
        )

        assertEquals(DocumentType.OFFICIAL_LETTER, result.documentType)
        assertTrue(
            "Suggested name should use payment notice title: ${result.suggestedName}",
            result.suggestedName.contains("Zahlungsaufforderung")
        )
        assertTrue("Suggested name should not use generic bank name: ${result.suggestedName}", !result.suggestedName.contains("Bank"))
    }

    private fun readFixture(name: String): String {
        return DocumentIntelligenceManifest.readFixture(javaClass, name)
    }
}
