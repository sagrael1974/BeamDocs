package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.ConfidenceScorer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentCandidateExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentEntityExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentNameGenerator
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentTypeClassifier
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentIntelligenceBenchmarkTest {

    private val textCleaner = TextCleaner()
    private val entityReader = OcrTextEntityReader.default()
    private val candidateExtractor = DocumentCandidateExtractor(
        DocumentTypeClassifier(),
        DocumentEntityExtractor()
    )
    private val understandingEngine = DocumentUnderstandingEngine(
        ConfidenceScorer(),
        DocumentNameGenerator(PrivacySafetyEvaluator(), SmartNamingShadowStatsRecorder())
    )
    private val modelClassifier = LiteRtDocumentTypeModelClassifier(
        DocumentTypeModelFeatureExtractor(),
        BenchmarkDocumentTypeModelRuntime()
    )

    @Test
    fun `should report smart recognition benchmark from manifest`() {
        val cases = DocumentIntelligenceManifest.readApproved(javaClass)
        // One unmeasured pass first: a cold pass times HotSpot class loading and JIT tiering, which the
        // device's ART never runs (OCR plan, Z2).
        cases.forEach { case -> measure(case) }
        val rows = cases.map { case -> measure(case) }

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
        assertTrue("Shadow model runtime should be available", rows.all { it.modelRuntimeAvailable })
        assertEquals("Shadow model should produce a signal for every fixture", rows.size, rows.count { it.modelCoverage })
        assertTrue(
            qualityGates.failureSummary(),
            qualityGates.passed(enforceLatency = performanceGatesEnabled())
        )
    }

    private fun measure(case: DocumentIntelligenceManifestCase): BenchmarkRow {
        val fixtureText = DocumentIntelligenceManifest.readFixture(javaClass, case.fileName)
        val startedAtNanos = System.nanoTime()
        val text = textCleaner.cleanToDocumentText(fixtureText)
        val detectedEntities = entityReader.read(text).entities
        val candidateSet = candidateExtractor.extract(text, detectedEntities)
        val modelSignal = modelClassifier.classify(text, candidateSet)
        val runtimeAvailable = modelClassifier.runtimeAvailable
        val understanding = understandingEngine.understand(
            candidateSet = candidateSet,
            modelSignal = modelSignal
        )
        val elapsedMillis = nanosToMillis(System.nanoTime() - startedAtNanos)
        return BenchmarkRow.from(case, candidateSet, understanding, runtimeAvailable, elapsedMillis)
    }

    private data class BenchmarkRow(
        val caseId: String,
        val language: String,
        val quality: String,
        val expectedType: DocumentType,
        val ruleType: DocumentType,
        val finalType: DocumentType,
        val finalSource: FinalDecisionSource,
        val entityEvidence: EntityEvidenceReport,
        val modelType: DocumentType?,
        val modelConfidence: Float?,
        val modelAgreement: ModelAgreement,
        val modelRuntimeAvailable: Boolean,
        val modelCoverage: Boolean,
        val modelLatencyMillis: Double?,
        val expectedCategory: String,
        val actualCategory: String,
        val suggestedName: String,
        val confidence: Float,
        val confidenceBand: ConfidenceBand,
        val missingNameIncludes: List<String>,
        val forbiddenNameHits: List<String>,
        val confidenceBoundsPassed: Boolean,
        val entityCounts: Map<OcrTextEntityType, Int>,
        val missingRequiredEntities: Set<OcrTextEntityType>,
        val elapsedMillis: Double
    ) {
        val nameIncludesPassed: Boolean = missingNameIncludes.isEmpty()
        val nameExcludesPassed: Boolean = forbiddenNameHits.isEmpty()
        val passed: Boolean =
            expectedType == finalType &&
                expectedCategory == actualCategory &&
                nameIncludesPassed &&
                nameExcludesPassed &&
                confidenceBoundsPassed &&
                missingRequiredEntities.isEmpty()

        fun failureSummary(): String =
            "$caseId(type=$finalType/$expectedType, rule=$ruleType, category=$actualCategory/$expectedCategory, " +
                "missing=$missingNameIncludes, forbidden=$forbiddenNameHits, " +
                "confidence=${"%.2f".format(confidence)}, bounds=$confidenceBoundsPassed, " +
                "missingEntities=$missingRequiredEntities)"

        companion object {
            fun from(
                case: DocumentIntelligenceManifestCase,
                candidateSet: DocumentCandidateSet,
                understanding: DocumentUnderstandingResult,
                modelRuntimeAvailable: Boolean,
                elapsedMillis: Double
            ): BenchmarkRow {
                val result = understanding.analysis
                val modelSignal = understanding.modelSignal
                val normalizedName = normalizeForMatch(result.suggestedName.orEmpty())
                val entityCounts = understanding.detectedEntities.groupingBy { it.type }.eachCount().toSortedMap()
                return BenchmarkRow(
                    caseId = case.caseId,
                    language = case.language,
                    quality = case.quality,
                    expectedType = case.expectedType,
                    ruleType = candidateSet.selected.type,
                    finalType = result.documentType,
                    finalSource = FinalDecisionSource.RULE_SELECTED,
                    entityEvidence = EntityEvidenceReport.from(candidateSet),
                    modelType = modelSignal?.suggestedType,
                    modelConfidence = modelSignal?.confidence,
                    modelAgreement = ModelAgreement.from(result.documentType, modelSignal),
                    modelRuntimeAvailable = modelRuntimeAvailable,
                    modelCoverage = modelSignal != null,
                    modelLatencyMillis = modelSignal?.inferenceLatencyMillis,
                    expectedCategory = case.expectedCategoryKey,
                    actualCategory = result.documentType.categoryKey,
                    suggestedName = result.suggestedName.orEmpty(),
                    confidence = result.confidence.overall,
                    confidenceBand = ConfidenceBand.from(result.confidence.overall),
                    missingNameIncludes = case.nameMustContain.filterNot { part ->
                        normalizedName.contains(normalizeForMatch(part))
                    },
                    forbiddenNameHits = case.nameMustNotContain.filter { part ->
                        normalizedName.contains(normalizeForMatch(part))
                    },
                    confidenceBoundsPassed = case.confidenceBoundsContain(result.confidence.overall),
                    entityCounts = entityCounts,
                    missingRequiredEntities = requiredEntitiesFor(case.caseId)
                        .filterNot { entityCounts.getOrDefault(it, 0) > 0 }
                        .toSet(),
                    elapsedMillis = elapsedMillis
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
            appendLine("by_confidence=${rows.groupingBy { it.confidenceBand }.eachCount().toSortedMap()}")
            appendLine("entity_alignment=${rows.groupingBy { it.entityEvidence.alignment }.eachCount().toSortedMap()}")
            appendLine("model_agreement=${rows.groupingBy { it.modelAgreement }.eachCount().toSortedMap()}")
            appendLine("model_runtime_available=${rows.all { it.modelRuntimeAvailable }}")
            appendLine("model_signal_count=${rows.count { it.modelCoverage }}")
            appendLine("model_coverage_percent=${"%.1f".format(modelCoveragePercent(rows))}")
            appendLine("latency=${LatencyStats.from(rows).summary()}")
            appendLine("model_latency=${ModelLatencyStats.from(rows).summary()}")
            appendLine("quality_gates=${qualityGates.summary()}")
            appendLine("medium_confidence=${mediumConfidence.map { it.caseId }}")
            rows.forEach { row ->
                appendLine(
                    listOf(
                        row.caseId,
                        "ruleType=${row.ruleType}",
                        "entityTypes=${row.entityCounts}",
                        "entityEvidence=${row.entityEvidence.shortSummary()}",
                        "entityAlignment=${row.entityEvidence.alignment}",
                        "modelType=${row.modelType?.name ?: "none"}",
                        "modelConfidence=${row.modelConfidence?.let { "%.2f".format(it) } ?: "none"}",
                        "modelAgreement=${row.modelAgreement}",
                        "modelRuntimeAvailable=${row.modelRuntimeAvailable}",
                        "modelCoverage=${row.modelCoverage}",
                        "modelLatencyMs=${row.modelLatencyMillis?.let { "%.2f".format(it) } ?: "none"}",
                        "finalType=${row.finalType}",
                        "finalSource=${row.finalSource}",
                        "category=${row.actualCategory}",
                        "confidence=${"%.2f".format(row.confidence)}",
                        "band=${row.confidenceBand}",
                        "missing=${row.missingNameIncludes}",
                        "forbidden=${row.forbiddenNameHits}",
                        "confidenceBounds=${row.confidenceBoundsPassed}",
                        "missingEntities=${row.missingRequiredEntities}",
                        "latencyMs=${"%.2f".format(row.elapsedMillis)}",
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
        val modelDisagreements: List<String>,
        val missingEntityCoverage: List<String>,
        val missingLanguageTypeCoverage: List<String>,
        val otherSilentFailures: List<String>,
        val modelRuntimeUnavailable: List<String>,
        val p95LatencyMillis: Double
    ) {
        fun passed(enforceLatency: Boolean): Boolean =
            fixtureCount >= MIN_FIXTURE_COUNT &&
                languageCounts.getOrDefault("pl", 0) >= MIN_CASES_PER_LANGUAGE &&
                languageCounts.getOrDefault("de", 0) >= MIN_CASES_PER_LANGUAGE &&
                languageCounts.getOrDefault("en", 0) >= MIN_CASES_PER_LANGUAGE &&
                NEW_LANGUAGE_CODES.all { languageCounts.getOrDefault(it, 0) >= MIN_NEW_LANGUAGE_CASES } &&
                degradedCount >= MIN_DEGRADED_CASES &&
                otherFalseVisible.isEmpty() &&
                confidentFailures.isEmpty() &&
                missingEntityCoverage.isEmpty() &&
                missingLanguageTypeCoverage.isEmpty() &&
                otherSilentFailures.isEmpty() &&
                modelRuntimeUnavailable.isEmpty() &&
                (!enforceLatency || p95LatencyMillis <= MAX_P95_LATENCY_MILLIS)

        fun summary(): String =
            "fixtures=$fixtureCount/$MIN_FIXTURE_COUNT " +
                "languages=$languageCounts minBaseLanguage=$MIN_CASES_PER_LANGUAGE " +
                "minNewLanguage=$MIN_NEW_LANGUAGE_CASES " +
                "degraded=$degradedCount/$MIN_DEGRADED_CASES " +
                "p95LatencyMs=${"%.2f".format(p95LatencyMillis)}/$MAX_P95_LATENCY_MILLIS " +
                "otherFalseVisible=$otherFalseVisible " +
                "confidentFailures=$confidentFailures " +
                "missingEntityCoverage=$missingEntityCoverage " +
                "missingLanguageTypeCoverage=$missingLanguageTypeCoverage " +
                "otherSilentFailures=$otherSilentFailures " +
                "modelRuntimeUnavailable=$modelRuntimeUnavailable " +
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
                        .map { it.caseId },
                    missingEntityCoverage = rows
                        .filter { it.missingRequiredEntities.isNotEmpty() }
                        .map { "${it.caseId}:${it.missingRequiredEntities}" },
                    missingLanguageTypeCoverage = missingLanguageTypeCoverage(rows),
                    otherSilentFailures = rows
                        .filter { it.expectedType == DocumentType.OTHER }
                        .filterNot { it.isSilentOther() }
                        .map {
                            "${it.caseId}:confidence=${"%.2f".format(it.confidence)}, name=${it.suggestedName}, " +
                                "entityEvidence=${it.entityEvidence.selectedEvidenceCount}"
                        },
                    modelRuntimeUnavailable = rows
                        .filterNot { it.modelRuntimeAvailable }
                        .map { it.caseId },
                    p95LatencyMillis = LatencyStats.from(rows).p95Millis
                )

            private fun missingLanguageTypeCoverage(rows: List<BenchmarkRow>): List<String> {
                val passedByLanguage = rows
                    .filter { it.passed }
                    .groupBy { it.language }
                return NEW_LANGUAGE_CODES.flatMap { language ->
                    REQUIRED_NEW_LANGUAGE_TYPES
                        .filterNot { requiredType ->
                            passedByLanguage[language].orEmpty().any { it.expectedType == requiredType }
                        }
                        .map { missingType -> "$language:$missingType" }
                }
            }
        }
    }

    private data class EntityEvidenceReport(
        val selectedEvidenceCount: Int,
        val alternateEvidenceTypes: Set<DocumentType>,
        val alignment: EntityAlignment
    ) {
        fun shortSummary(): String =
            "selected=$selectedEvidenceCount alternates=$alternateEvidenceTypes"

        companion object {
            fun from(candidateSet: DocumentCandidateSet): EntityEvidenceReport {
                val selectedEvidenceCount = candidateSet.selected.evidence.count {
                    it.evidenceType == EvidenceType.ENTITY
                }
                val alternateEvidenceTypes = candidateSet.candidates
                    .filterNot { it.isSelected }
                    .filter { candidate -> candidate.evidence.any { it.evidenceType == EvidenceType.ENTITY } }
                    .map { it.type }
                    .toSortedSet(compareBy { it.name })

                val alignment = when {
                    selectedEvidenceCount > 0 -> EntityAlignment.SUPPORTS_RULE
                    alternateEvidenceTypes.isNotEmpty() -> EntityAlignment.ALTERNATE_ONLY
                    else -> EntityAlignment.NO_ENTITY_SIGNAL
                }

                return EntityEvidenceReport(
                    selectedEvidenceCount = selectedEvidenceCount,
                    alternateEvidenceTypes = alternateEvidenceTypes,
                    alignment = alignment
                )
            }
        }
    }

    private enum class EntityAlignment {
        NO_ENTITY_SIGNAL,
        SUPPORTS_RULE,
        ALTERNATE_ONLY
    }

    private enum class FinalDecisionSource {
        RULE_SELECTED
    }

    private data class LatencyStats(
        val minMillis: Double,
        val medianMillis: Double,
        val p95Millis: Double,
        val maxMillis: Double
    ) {
        fun summary(): String =
            "min=${"%.2f".format(minMillis)}ms " +
                "median=${"%.2f".format(medianMillis)}ms " +
                "p95=${"%.2f".format(p95Millis)}ms " +
                "max=${"%.2f".format(maxMillis)}ms"

        companion object {
            fun from(rows: List<BenchmarkRow>): LatencyStats {
                val sorted = rows.map { it.elapsedMillis }.sorted()
                if (sorted.isEmpty()) return LatencyStats(0.0, 0.0, 0.0, 0.0)
                return LatencyStats(
                    minMillis = sorted.first(),
                    medianMillis = percentile(sorted, 0.50),
                    p95Millis = percentile(sorted, 0.95),
                    maxMillis = sorted.last()
                )
            }

            fun percentile(sorted: List<Double>, percentile: Double): Double {
                val index = ((sorted.size - 1) * percentile).toInt().coerceIn(sorted.indices)
                return sorted[index]
            }
        }
    }

    private data class ModelLatencyStats(
        val signalCount: Int,
        val minMillis: Double?,
        val medianMillis: Double?,
        val p95Millis: Double?,
        val maxMillis: Double?
    ) {
        fun summary(): String =
            if (signalCount == 0) {
                "signals=0"
            } else {
                "signals=$signalCount " +
                    "min=${"%.2f".format(minMillis!!)}ms " +
                    "median=${"%.2f".format(medianMillis!!)}ms " +
                    "p95=${"%.2f".format(p95Millis!!)}ms " +
                    "max=${"%.2f".format(maxMillis!!)}ms"
            }

        companion object {
            fun from(rows: List<BenchmarkRow>): ModelLatencyStats {
                val sorted = rows.mapNotNull { it.modelLatencyMillis }.sorted()
                if (sorted.isEmpty()) {
                    return ModelLatencyStats(0, null, null, null, null)
                }
                return ModelLatencyStats(
                    signalCount = sorted.size,
                    minMillis = sorted.first(),
                    medianMillis = LatencyStats.percentile(sorted, 0.50),
                    p95Millis = LatencyStats.percentile(sorted, 0.95),
                    maxMillis = sorted.last()
                )
            }
        }
    }

    private class BenchmarkDocumentTypeModelRuntime : DocumentTypeModelRuntime {
        override val runtimeAvailable: Boolean = true

        override fun run(features: FloatArray): FloatArray {
            val selectedOffset = DocumentTypeModelConfig.labels.size
            val selectedIndex = features
                .drop(selectedOffset)
                .take(DocumentTypeModelConfig.labels.size)
                .indexOfFirst { it == 1f }
                .let { if (it >= 0) it else DocumentTypeModelConfig.labels.indexOf(DocumentType.OTHER) }

            return FloatArray(DocumentTypeModelConfig.labels.size).also { output ->
                output[selectedIndex] = 0.8f
            }
        }
    }

    private fun performanceGatesEnabled(): Boolean =
        System.getenv(PERFORMANCE_GATES_ENVIRONMENT)
            ?.toBoolean()
            ?: System.getProperty(PERFORMANCE_GATES_PROPERTY, "true").toBoolean()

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
        private const val MIN_NEW_LANGUAGE_CASES = 6
        private const val MIN_DEGRADED_CASES = 3
        private const val MAX_P95_LATENCY_MILLIS = 25.0
        private const val PERFORMANCE_GATES_PROPERTY = "beamdocs.performanceGatesEnabled"
        private const val PERFORMANCE_GATES_ENVIRONMENT = "BEAMDOCS_PERFORMANCE_GATES_ENABLED"
        private val NEW_LANGUAGE_CODES = setOf("fr", "es", "it", "pt", "nl")
        private val REQUIRED_NEW_LANGUAGE_TYPES = setOf(
            DocumentType.INVOICE,
            DocumentType.RECEIPT,
            DocumentType.BANK,
            DocumentType.TAX,
            DocumentType.INSURANCE,
            DocumentType.OTHER
        )
        private val OTHER_TYPE_NAME_FRAGMENTS = listOf(
            "invoice",
            "receipt",
            "bank",
            "tax",
            "insurance",
            "facture",
            "ticket",
            "banque",
            "impot",
            "assurance",
            "factura",
            "recibo",
            "banco",
            "impuesto",
            "seguro",
            "fattura",
            "ricevuta",
            "banca",
            "imposta",
            "assicurazione",
            "fatura",
            "factuur",
            "kassabon",
            "belasting",
            "verzekering"
        )

        private fun nanosToMillis(nanos: Long): Double = nanos / 1_000_000.0

        private fun modelCoveragePercent(rows: List<BenchmarkRow>): Double =
            if (rows.isEmpty()) 0.0 else rows.count { it.modelCoverage } * 100.0 / rows.size

        private fun requiredEntitiesFor(caseId: String): Set<OcrTextEntityType> =
            when (caseId) {
                "pl_debt_registry_001" -> setOf(
                    OcrTextEntityType.AMOUNT,
                    OcrTextEntityType.BANK_ACCOUNT
                )
                "pl_zbk_media_settlement_001" -> setOf(OcrTextEntityType.DATE)
                "pl_zkm_payment_notice_001" -> setOf(OcrTextEntityType.DATE)
                "de_invoice_001" -> setOf(
                    OcrTextEntityType.AMOUNT,
                    OcrTextEntityType.DATE
                )
                "en_invoice_degraded_001" -> setOf(
                    OcrTextEntityType.AMOUNT,
                    OcrTextEntityType.DATE
                )
                else -> emptySet()
            }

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

        fun BenchmarkRow.isSilentOther(): Boolean =
            confidenceBand == ConfidenceBand.LOW &&
                entityEvidence.selectedEvidenceCount == 0 &&
                OTHER_TYPE_NAME_FRAGMENTS.none { fragment ->
                    normalizeForMatch(suggestedName).contains(fragment)
                }
    }
}
