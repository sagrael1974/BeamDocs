package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.ConfidenceScorer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentCandidateExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentEntityExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentNameGenerator
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentTypeClassifier
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentIntelligenceBenchmarkTest {

    private val analyzer = DocumentAnalyzer(
        TextCleaner(),
        DocumentCandidateExtractor(
            DocumentTypeClassifier(),
            DocumentEntityExtractor()
        ),
        DocumentUnderstandingEngine(
            ConfidenceScorer(),
            DocumentNameGenerator()
        )
    )

    @Test
    fun `should report smart recognition benchmark from manifest`() {
        val cases = DocumentIntelligenceManifest.readApproved(javaClass)
        val rows = cases.map { case ->
            val result = analyzer.analyze(
                DocumentIntelligenceManifest.readFixture(javaClass, case.fileName),
                case.createdAtMillis
            )
            BenchmarkRow.from(case, result)
        }

        val passed = rows.count { it.passed }
        val mediumConfidence = rows.filter { it.confidenceBand == ConfidenceBand.MEDIUM }
        val failed = rows.filterNot { it.passed }

        println(BenchmarkReport(rows, mediumConfidence).render())

        assertTrue("Benchmark manifest should not be empty", rows.isNotEmpty())
        assertEquals(
            "All approved fixtures should pass. Failed: ${failed.joinToString { it.failureSummary() }}",
            rows.size,
            passed
        )
    }

    private data class BenchmarkRow(
        val caseId: String,
        val language: String,
        val quality: String,
        val expectedType: DocumentType,
        val actualType: DocumentType,
        val expectedCategory: String,
        val actualCategory: String,
        val confidence: Float,
        val confidenceBand: ConfidenceBand,
        val missingNameIncludes: List<String>,
        val forbiddenNameHits: List<String>
    ) {
        val nameIncludesPassed: Boolean = missingNameIncludes.isEmpty()
        val nameExcludesPassed: Boolean = forbiddenNameHits.isEmpty()
        val passed: Boolean =
            expectedType == actualType &&
                expectedCategory == actualCategory &&
                nameIncludesPassed &&
                nameExcludesPassed

        fun failureSummary(): String =
            "$caseId(type=$actualType/$expectedType, category=$actualCategory/$expectedCategory, " +
                "missing=$missingNameIncludes, forbidden=$forbiddenNameHits)"

        companion object {
            fun from(
                case: DocumentIntelligenceManifestCase,
                result: DocumentAnalysisResult
            ): BenchmarkRow {
                val normalizedName = normalizeForMatch(result.suggestedName)
                return BenchmarkRow(
                    caseId = case.caseId,
                    language = case.language,
                    quality = case.quality,
                    expectedType = case.expectedType,
                    actualType = result.documentType,
                    expectedCategory = case.expectedCategoryKey,
                    actualCategory = result.documentType.categoryKey,
                    confidence = result.confidence.overall,
                    confidenceBand = ConfidenceBand.from(result.confidence.overall),
                    missingNameIncludes = case.nameMustContain.filterNot { part ->
                        normalizedName.contains(normalizeForMatch(part))
                    },
                    forbiddenNameHits = case.nameMustNotContain.filter { part ->
                        normalizedName.contains(normalizeForMatch(part))
                    }
                )
            }
        }
    }

    private data class BenchmarkReport(
        val rows: List<BenchmarkRow>,
        val mediumConfidence: List<BenchmarkRow>
    ) {
        fun render(): String = buildString {
            appendLine("Document Intelligence benchmark")
            appendLine("fixtures=${rows.size} passed=${rows.count { it.passed }} failed=${rows.count { !it.passed }}")
            appendLine("by_language=${rows.groupingBy { it.language }.eachCount().toSortedMap()}")
            appendLine("by_quality=${rows.groupingBy { it.quality }.eachCount().toSortedMap()}")
            appendLine("medium_confidence=${mediumConfidence.map { it.caseId }}")
            rows.forEach { row ->
                appendLine(
                    listOf(
                        row.caseId,
                        "type=${row.actualType}",
                        "category=${row.actualCategory}",
                        "confidence=${"%.2f".format(row.confidence)}",
                        "band=${row.confidenceBand}",
                        "missing=${row.missingNameIncludes}",
                        "forbidden=${row.forbiddenNameHits}",
                        "passed=${row.passed}"
                    ).joinToString(" | ")
                )
            }
        }
    }

    private enum class ConfidenceBand {
        LOW,
        MEDIUM,
        HIGH;

        companion object {
            fun from(confidence: Float): ConfidenceBand =
                when {
                    !RecognitionThresholds.isVisible(confidence) -> LOW
                    !RecognitionThresholds.isDetected(confidence) -> MEDIUM
                    else -> HIGH
                }
        }
    }

    private companion object {
        fun normalizeForMatch(text: String): String {
            return java.text.Normalizer.normalize(text.lowercase(), java.text.Normalizer.Form.NFD)
                .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
                .replace("Ĺ‚", "l")
        }
    }
}
