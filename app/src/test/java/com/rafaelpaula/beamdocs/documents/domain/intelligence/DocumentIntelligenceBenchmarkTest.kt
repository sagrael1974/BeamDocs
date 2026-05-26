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

    private val textCleaner = TextCleaner()
    private val candidateExtractor = DocumentCandidateExtractor(
        DocumentTypeClassifier(),
        DocumentEntityExtractor()
    )
    private val understandingEngine = DocumentUnderstandingEngine(
        ConfidenceScorer(),
        DocumentNameGenerator()
    )
    private val modelClassifier = NoOpDocumentTypeModelClassifier()

    @Test
    fun `should report smart recognition benchmark from manifest`() {
        val cases = DocumentIntelligenceManifest.readApproved(javaClass)
        val rows = cases.map { case ->
            val text = textCleaner.cleanToDocumentText(
                DocumentIntelligenceManifest.readFixture(javaClass, case.fileName)
            )
            val candidateSet = candidateExtractor.extract(text)
            val modelSignal = modelClassifier.classify(text, candidateSet)
            val understanding = understandingEngine.understand(
                candidateSet = candidateSet,
                createdAtMillis = case.createdAtMillis,
                modelSignal = modelSignal
            )
            BenchmarkRow.from(case, candidateSet, understanding)
        }

        val passed = rows.count { it.passed }
        val mediumConfidence = rows.filter { it.confidenceBand == ConfidenceBand.MEDIUM }
        val failed = rows.filterNot { it.passed }
        val qualityGates = BenchmarkQualityGates.evaluate(rows)

        println(BenchmarkReport(rows, mediumConfidence, qualityGates).render())

        assertTrue("Benchmark manifest should not be empty", rows.isNotEmpty())
        assertEquals(
            "All approved fixtures should pass. Failed: ${failed.joinToString { it.failureSummary() }}",
            rows.size,
            passed
        )
        assertTrue(qualityGates.failureSummary(), qualityGates.passed)
    }

    private data class BenchmarkRow(
        val caseId: String,
        val language: String,
        val quality: String,
        val expectedType: DocumentType,
        val actualType: DocumentType,
        val modelType: DocumentType?,
        val modelConfidence: Float?,
        val modelAgreement: ModelAgreement,
        val expectedCategory: String,
        val actualCategory: String,
        val confidence: Float,
        val confidenceBand: ConfidenceBand,
        val missingNameIncludes: List<String>,
        val forbiddenNameHits: List<String>,
        val confidenceBoundsPassed: Boolean
    ) {
        val nameIncludesPassed: Boolean = missingNameIncludes.isEmpty()
        val nameExcludesPassed: Boolean = forbiddenNameHits.isEmpty()
        val passed: Boolean =
            expectedType == actualType &&
                expectedCategory == actualCategory &&
                nameIncludesPassed &&
                nameExcludesPassed &&
                confidenceBoundsPassed

        fun failureSummary(): String =
            "$caseId(type=$actualType/$expectedType, category=$actualCategory/$expectedCategory, " +
                "missing=$missingNameIncludes, forbidden=$forbiddenNameHits, " +
                "confidence=${"%.2f".format(confidence)}, bounds=$confidenceBoundsPassed)"

        companion object {
            fun from(
                case: DocumentIntelligenceManifestCase,
                candidateSet: DocumentCandidateSet,
                understanding: DocumentUnderstandingResult
            ): BenchmarkRow {
                val result = understanding.analysis
                val modelSignal = understanding.modelSignal
                val normalizedName = normalizeForMatch(result.suggestedName)
                return BenchmarkRow(
                    caseId = case.caseId,
                    language = case.language,
                    quality = case.quality,
                    expectedType = case.expectedType,
                    actualType = result.documentType,
                    modelType = modelSignal?.suggestedType,
                    modelConfidence = modelSignal?.confidence,
                    modelAgreement = ModelAgreement.from(candidateSet.selected.type, modelSignal),
                    expectedCategory = case.expectedCategoryKey,
                    actualCategory = result.documentType.categoryKey,
                    confidence = result.confidence.overall,
                    confidenceBand = ConfidenceBand.from(result.confidence.overall),
                    missingNameIncludes = case.nameMustContain.filterNot { part ->
                        normalizedName.contains(normalizeForMatch(part))
                    },
                    forbiddenNameHits = case.nameMustNotContain.filter { part ->
                        normalizedName.contains(normalizeForMatch(part))
                    },
                    confidenceBoundsPassed = case.confidenceBoundsContain(result.confidence.overall)
                )
            }
        }
    }

    private data class BenchmarkReport(
        val rows: List<BenchmarkRow>,
        val mediumConfidence: List<BenchmarkRow>,
        val qualityGates: BenchmarkQualityGates
    ) {
        fun render(): String = buildString {
            appendLine("Document Intelligence benchmark")
            appendLine(
                "model=${DocumentTypeModelConfig.MODEL_VERSION} " +
                    "runtime=${DocumentTypeModelConfig.RUNTIME} " +
                    "asset=${DocumentTypeModelConfig.ASSET_PATH}"
            )
            appendLine("fixtures=${rows.size} passed=${rows.count { it.passed }} failed=${rows.count { !it.passed }}")
            appendLine("by_language=${rows.groupingBy { it.language }.eachCount().toSortedMap()}")
            appendLine("by_quality=${rows.groupingBy { it.quality }.eachCount().toSortedMap()}")
            appendLine("quality_gates=${qualityGates.summary()}")
            appendLine("medium_confidence=${mediumConfidence.map { it.caseId }}")
            rows.forEach { row ->
                appendLine(
                    listOf(
                        row.caseId,
                        "ruleType=${row.actualType}",
                        "modelType=${row.modelType?.name ?: "none"}",
                        "modelConfidence=${row.modelConfidence?.let { "%.2f".format(it) } ?: "none"}",
                        "agreement=${row.modelAgreement}",
                        "finalType=${row.actualType}",
                        "category=${row.actualCategory}",
                        "confidence=${"%.2f".format(row.confidence)}",
                        "band=${row.confidenceBand}",
                        "missing=${row.missingNameIncludes}",
                        "forbidden=${row.forbiddenNameHits}",
                        "confidenceBounds=${row.confidenceBoundsPassed}",
                        "passed=${row.passed}"
                    ).joinToString(" | ")
                )
            }
        }
    }

    private data class BenchmarkQualityGates(
        val fixtureCount: Int,
        val languageCounts: Map<String, Int>,
        val degradedCount: Int,
        val otherFalseVisible: List<String>,
        val confidentFailures: List<String>,
        val modelDisagreements: List<String>
    ) {
        val passed: Boolean =
            fixtureCount >= MIN_FIXTURE_COUNT &&
                languageCounts.getOrDefault("pl", 0) >= MIN_CASES_PER_LANGUAGE &&
                languageCounts.getOrDefault("de", 0) >= MIN_CASES_PER_LANGUAGE &&
                languageCounts.getOrDefault("en", 0) >= MIN_CASES_PER_LANGUAGE &&
                degradedCount >= MIN_DEGRADED_CASES &&
                otherFalseVisible.isEmpty() &&
                confidentFailures.isEmpty()

        fun summary(): String =
            "fixtures=$fixtureCount/$MIN_FIXTURE_COUNT " +
                "languages=$languageCounts minPerLanguage=$MIN_CASES_PER_LANGUAGE " +
                "degraded=$degradedCount/$MIN_DEGRADED_CASES " +
                "otherFalseVisible=$otherFalseVisible " +
                "confidentFailures=$confidentFailures " +
                "modelDisagreements=$modelDisagreements"

        fun failureSummary(): String = "Benchmark quality gates failed: ${summary()}"

        companion object {
            fun evaluate(rows: List<BenchmarkRow>): BenchmarkQualityGates =
                BenchmarkQualityGates(
                    fixtureCount = rows.size,
                    languageCounts = rows.groupingBy { it.language }.eachCount().toSortedMap(),
                    degradedCount = rows.count { it.quality == "degraded_ocr" },
                    otherFalseVisible = rows
                        .filter { it.expectedType == DocumentType.OTHER && it.confidenceBand != ConfidenceBand.LOW }
                        .map { it.caseId },
                    confidentFailures = rows
                        .filter { it.confidenceBand == ConfidenceBand.HIGH && !it.passed }
                        .map { it.caseId },
                    modelDisagreements = rows
                        .filter { it.modelAgreement == ModelAgreement.DISAGREES }
                        .map { it.caseId }
                )
        }
    }

    private enum class ModelAgreement {
        NO_SIGNAL,
        AGREES,
        DISAGREES;

        companion object {
            fun from(ruleType: DocumentType, signal: ModelUnderstandingSignal?): ModelAgreement =
                when {
                    signal == null -> NO_SIGNAL
                    signal.suggestedType == ruleType -> AGREES
                    else -> DISAGREES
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
        private const val MIN_FIXTURE_COUNT = 25
        private const val MIN_CASES_PER_LANGUAGE = 5
        private const val MIN_DEGRADED_CASES = 3

        fun normalizeForMatch(text: String): String {
            return java.text.Normalizer.normalize(text.lowercase(), java.text.Normalizer.Form.NFD)
                .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
                .replace("\u0142", "l")
        }

        fun DocumentIntelligenceManifestCase.confidenceBoundsContain(confidence: Float): Boolean {
            val minOk = minConfidence?.let { confidence >= it } ?: true
            val maxOk = maxConfidence?.let { confidence <= it } ?: true
            return minOk && maxOk
        }
    }
}
