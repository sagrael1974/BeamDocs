package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.*
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentAnalyzerTest {

    private val analyzer = DocumentAnalyzer(
        TextCleaner(),
        DocumentCandidateExtractor(
            DocumentTypeClassifier(),
            DocumentEntityExtractor()
        ),
        ConfidenceScorer(),
        DocumentNameGenerator()
    )

    data class ManifestCase(
        val caseId: String,
        val fileName: String,
        val language: String,
        val expectedType: DocumentType,
        val expectedCategoryKey: String,
        val expectedIssuer: String?,
        val expectedDate: String?,
        val requiresNoDate: Boolean,
        val expectedTitle: String?,
        val nameMustContain: List<String>,
        val nameMustNotContain: List<String>,
        val minConfidence: Float?,
        val maxConfidence: Float?,
        val createdAtMillis: Long,
        val quality: String,
        val sourceKind: String,
        val labelStatus: String,
        val privacyLevel: String
    )

    @Test
    fun `should analyze approved document intelligence manifest fixtures`() {
        approvedManifestCases().forEach { case ->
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

    private fun approvedManifestCases(): List<ManifestCase> {
        val stream = javaClass.classLoader?.getResourceAsStream("document_intelligence/document_intelligence_manifest.csv")
        assertNotNull("Manifest not found", stream)
        val lines = stream!!.bufferedReader().useLines { sequence ->
            sequence
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .toList()
        }
        val header = parseCsvLine(lines.first())
        return lines.drop(1)
            .map { line -> rowToMap(header, parseCsvLine(line)) }
            .filter { it.getValue("label_status") == "approved" }
            .map(::manifestCaseFromRow)
    }

    private fun manifestCaseFromRow(row: Map<String, String>): ManifestCase {
        return ManifestCase(
            caseId = row.getValue("case_id"),
            fileName = row.getValue("file_name"),
            language = row.getValue("language"),
            expectedType = DocumentType.valueOf(row.getValue("doc_type_expected")),
            expectedCategoryKey = row.getValue("category_expected"),
            expectedIssuer = row.optional("issuer_expected"),
            expectedDate = row.optionalDate(),
            requiresNoDate = row.getValue("date_expected") == NO_EXPECTED_DATE,
            expectedTitle = row.optional("title_expected"),
            nameMustContain = row.list("name_must_contain"),
            nameMustNotContain = row.list("name_must_not_contain"),
            minConfidence = row.optional("min_confidence")?.toFloat(),
            maxConfidence = row.optional("max_confidence")?.toFloat(),
            createdAtMillis = row.optional("created_at")?.toEpochMillis() ?: 0L,
            quality = row.getValue("quality"),
            sourceKind = row.getValue("source_kind"),
            labelStatus = row.getValue("label_status"),
            privacyLevel = row.getValue("privacy_level")
        )
    }

    private fun rowToMap(header: List<String>, values: List<String>): Map<String, String> {
        assertEquals("Manifest row column count mismatch", header.size, values.size)
        return header.zip(values).toMap()
    }

    private fun parseCsvLine(line: String): List<String> {
        val values = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false

        line.forEach { char ->
            when {
                char == '"' -> inQuotes = !inQuotes
                char == ',' && !inQuotes -> {
                    values.add(current.toString())
                    current.clear()
                }
                else -> current.append(char)
            }
        }
        values.add(current.toString())
        return values
    }

    private fun Map<String, String>.optional(key: String): String? =
        getValue(key).takeIf { it.isNotBlank() }

    private fun Map<String, String>.optionalDate(): String? =
        optional("date_expected")?.takeUnless { it == NO_EXPECTED_DATE }

    private fun Map<String, String>.list(key: String): List<String> =
        optional(key)?.split("|")?.filter { it.isNotBlank() }.orEmpty()

    private fun String.toEpochMillis(): Long =
        LocalDate.parse(this)
            .atStartOfDay()
            .toInstant(ZoneOffset.UTC)
            .toEpochMilli()

    private companion object {
        private const val NO_EXPECTED_DATE = "__NONE__"
    }
}
