package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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

    data class ExpectedAnalysis(
        val type: DocumentType,
        val categoryKey: String,
        val issuerContains: String,
        val date: String?,
        val suggestedNameContains: List<String>,
        val suggestedNameNotContains: List<String> = emptyList(),
        val minConfidence: Float
    )

    data class FixtureCase(val fileName: String, val expected: ExpectedAnalysis)

    @Test
    fun `should analyze real document fixtures`() {
        val cases = listOf(
            FixtureCase(
                fileName = "panda_med_visit.txt",
                expected = ExpectedAnalysis(
                    type = DocumentType.MEDICAL,
                    categoryKey = "medical",
                    issuerContains = "PANDA MED",
                    date = "2026-05-14",
                    suggestedNameContains = listOf("GRUPA PANDA MED HOLDING", "Medical", "2026-05-14"),
                    suggestedNameNotContains = listOf("SP.", "Z O.O.", "umowyz"),
                    minConfidence = 0.7f
                )
            ),
            FixtureCase(
                fileName = "bnp_death_disposition.txt",
                expected = ExpectedAnalysis(
                    type = DocumentType.BANK,
                    categoryKey = "bank",
                    issuerContains = "BNP PARIBAS",
                    date = "2026-05-10",
                    suggestedNameContains = listOf("BNP PARIBAS", "Dyspozycja wkladow", "wypadek smierci", "2026-05-10"),
                    suggestedNameNotContains = listOf("DANE", "POSIADACZA", "85010100000"),
                    minConfidence = 0.7f
                )
            ),
            FixtureCase(
                fileName = "housing_fees_notice.txt",
                expected = ExpectedAnalysis(
                    type = DocumentType.HOUSING_FEES,
                    categoryKey = "receipt",
                    issuerContains = "BIURO OBSLUGI NIERUCHOMOSCI",
                    date = "2026-06-01",
                    suggestedNameContains = listOf("Biuro Obslugi Nieruchomosci", "Housing Fees", "2026-06-01"),
                    suggestedNameNotContains = listOf("Miesieczny", "Zimna woda"),
                    minConfidence = 0.7f
                )
            ),
            FixtureCase(
                fileName = "de_invoice.txt",
                expected = ExpectedAnalysis(
                    type = DocumentType.INVOICE,
                    categoryKey = "invoice",
                    issuerContains = "Acme GmbH",
                    date = "2026-05-12",
                    suggestedNameContains = listOf("Acme GmbH", "Invoice", "2026-05-12"),
                    minConfidence = 0.7f
                )
            ),
            FixtureCase(
                fileName = "en_insurance_policy.txt",
                expected = ExpectedAnalysis(
                    type = DocumentType.INSURANCE,
                    categoryKey = "other",
                    issuerContains = "Northstar Insurance Ltd",
                    date = "2026-04-18",
                    suggestedNameContains = listOf("Northstar Insurance Ltd", "Insurance", "2026-04-18"),
                    minConfidence = 0.7f
                )
            )
        )

        cases.forEach { case ->
            val ocr = readFixture(case.fileName)
            val result = analyzer.analyze(ocr, 0L)

            assertEquals("Type mismatch for ${case.fileName}", case.expected.type, result.documentType)
            assertEquals("Category mismatch for ${case.fileName}", case.expected.categoryKey, result.documentType.categoryKey)
            
            val normalizedIssuer = normalizeForMatch(result.entities.issuer ?: "")
            val normalizedExpectedIssuer = normalizeForMatch(case.expected.issuerContains)
            assertTrue("Issuer mismatch for ${case.fileName}: ${result.entities.issuer}", normalizedIssuer.contains(normalizedExpectedIssuer))
            
            assertEquals("Date mismatch for ${case.fileName}", case.expected.date, result.entities.date)
            
            val normalizedName = normalizeForMatch(result.suggestedName)
            case.expected.suggestedNameContains.forEach { part ->
                assertTrue("Suggested name should contain '$part' for ${case.fileName}: ${result.suggestedName}", normalizedName.contains(normalizeForMatch(part)))
            }
            case.expected.suggestedNameNotContains.forEach { part ->
                assertTrue("Suggested name should NOT contain '$part' for ${case.fileName}: ${result.suggestedName}", !normalizedName.contains(normalizeForMatch(part)))
            }
            
            assertTrue("Confidence too low for ${case.fileName}: ${result.confidence.overall}", result.confidence.overall >= case.expected.minConfidence)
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
        assertTrue("Date mismatch: ${result.entities.date}", result.entities.date?.contains("2026-05-01") == true)
        assertTrue("Name should contain issuer", result.suggestedName.contains("SuperMarket"))
        assertTrue("Name should contain date", result.suggestedName.contains("2026-05-01"))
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

    private fun readFixture(name: String): String {
        val stream = javaClass.classLoader?.getResourceAsStream("document_intelligence/$name")
        assertNotNull("Fixture not found: $name", stream)
        return stream!!.bufferedReader().use { it.readText() }
    }
}
