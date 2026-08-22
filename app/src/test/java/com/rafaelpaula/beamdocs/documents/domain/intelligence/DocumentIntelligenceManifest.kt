package com.rafaelpaula.beamdocs.documents.domain.intelligence

import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull

internal data class DocumentIntelligenceManifestCase(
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

internal object DocumentIntelligenceManifest {
    fun readApproved(testClass: Class<*>): List<DocumentIntelligenceManifestCase> =
        readAll(testClass).filter { it.labelStatus == "approved" }

    fun readFixture(testClass: Class<*>, name: String): String {
        val stream = testClass.classLoader?.getResourceAsStream("document_intelligence/$name")
        assertNotNull("Fixture not found: $name", stream)
        return stream!!.bufferedReader().use { it.readText() }
    }

    private fun readAll(testClass: Class<*>): List<DocumentIntelligenceManifestCase> {
        val stream = testClass.classLoader
            ?.getResourceAsStream("document_intelligence/document_intelligence_manifest.csv")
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
            .map(::manifestCaseFromRow)
    }

    private fun manifestCaseFromRow(row: Map<String, String>): DocumentIntelligenceManifestCase =
        DocumentIntelligenceManifestCase(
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

    private const val NO_EXPECTED_DATE = "__NONE__"
}
