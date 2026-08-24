package com.rafaelpaula.beamdocs.documents.domain.intelligence

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.ConfidenceScorer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentCandidateExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentEntityExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentNameGenerator
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentTypeClassifier
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalSmartRecognitionV1CorpusBenchmarkTest {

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

    @Test
    fun `local smart recognition corpus report passes privacy safe gates`() {
        val rows = LocalSmartRecognitionV1FixtureCorpus.fixtures.map(::evaluate)
        val metrics = LocalSmartRecognitionV1CorpusMetrics.from(rows)
        val report = LocalSmartRecognitionV1CorpusReport(rows).render()

        println(report)

        assertTrue("Local Smart Recognition corpus should not be empty", rows.isNotEmpty())
        assertTrue(
            "High-confidence wrong predictions: ${rows.highConfidenceWrongSummaries()}",
            rows.none { it.isHighConfidenceWrong }
        )
        assertTrue(
            "Negative or adversarial fixtures must abstain: ${rows.nonAbstainingNegativeSummaries()}",
            rows.none { it.isNegativeOrAdversarial && !it.abstained }
        )
        assertTrue(
            "Forbidden high-confidence types passed: ${rows.forbiddenHighConfidenceSummaries()}",
            rows.none { it.hasForbiddenHighConfidenceHit }
        )
        assertRatchetBaseline(metrics)
        assertPrivacySafe(report)
    }

    private fun assertRatchetBaseline(metrics: LocalSmartRecognitionV1CorpusMetrics) {
        RATCHET_BASELINE.byGroup.forEach { (group, baseline) ->
            val actual = requireNotNull(metrics.byGroup[group]) {
                "Missing ratchet metrics for $group"
            }
            assertAtLeast(
                label = "$group precision",
                actual = actual.precision,
                expectedMinimum = baseline.minimumPrecision,
                failureIds = actual.incorrectPredictionIds
            )
            assertAtLeast(
                label = "$group recall",
                actual = actual.recall,
                expectedMinimum = baseline.minimumRecall,
                failureIds = actual.missedExpectedTypeIds
            )
        }
        assertAtLeast(
            label = "Naming alignment",
            actual = metrics.namingAlignment,
            expectedMinimum = RATCHET_BASELINE.minimumNamingAlignment,
            failureIds = metrics.namingMisalignmentIds
        )
        assertTrue(
            "PII-safe name leakage must remain zero; fixture IDs=${metrics.unsafeNameIds}",
            metrics.unsafeNameIds.isEmpty()
        )
        assertTrue(
            "Declared fixture PII classes must never be rendered in the generated name; " +
                "fixture IDs and classes=${metrics.piiFlagLeakSummaries}",
            metrics.piiFlagLeakSummaries.isEmpty()
        )
        val uncheckedPiiFlags = LocalSmartRecognitionFixtureContract.uncheckedPiiFlags(
            LocalSmartRecognitionV1FixtureCorpus.fixtures
        )
        assertTrue(
            "PII classes declared by the corpus but carrying no locatable synthetic value make the " +
                "leakage ratchet vacuous; classes=${uncheckedPiiFlags.map { it.name }.sorted()}",
            uncheckedPiiFlags.isEmpty()
        )
        assertTrue(
            "All required abstentions must remain at 100%; non-abstaining fixture IDs=" +
                metrics.nonAbstainingNegativeIds,
            metrics.requiredAbstentionRate == 100f
        )
    }

    private fun assertAtLeast(
        label: String,
        actual: Float,
        expectedMinimum: Float,
        failureIds: List<String>
    ) {
        assertTrue(
            "$label regressed: actual=${actual.formatScore()}% baseline=${expectedMinimum.formatScore()}% " +
                "fixture IDs=$failureIds",
            actual >= expectedMinimum
        )
    }

    private fun evaluate(fixture: LocalSmartRecognitionFixture): CorpusBenchmarkRow {
        val text = textCleaner.cleanToDocumentText(fixture.text)
        val detectedEntities = entityReader.read(text).entities
        val candidateSet = candidateExtractor.extract(text, detectedEntities)
        val understanding = understandingEngine.understand(
            candidateSet = candidateSet,
            createdAtMillis = CREATED_AT_MILLIS
        )
        val recognition = understanding.recognition
        val actualType = recognition.suggestedType
        val highConfidenceHit = recognition.strength == SuggestionStrength.HIGH &&
            actualType != null

        return CorpusBenchmarkRow(
            id = fixture.id,
            group = LocalSmartRecognitionV1FixtureCorpus.groupFor(fixture),
            expectedType = fixture.expectedType,
            expectedMinimumStrength = fixture.expectedMinimumStrength,
            actualType = actualType,
            strength = recognition.strength,
            score = recognition.score,
            topCandidate = recognition.topCandidate,
            secondCandidate = recognition.secondCandidate,
            margin = recognition.candidateMargin(),
            evidence = recognition.evidence.map(SafeEvidence::from),
            conflicts = recognition.conflicts.map(SafeConflict::from),
            forbiddenHighConfidenceHits = if (
                highConfidenceHit &&
                actualType in fixture.forbiddenHighConfidenceTypes
            ) {
                setOf(requireNotNull(actualType))
            } else {
                emptySet()
            },
            status = recognition.status,
            isPrivacySafeName = understanding.analysis.nameDecision.privacySafety.band == PrivacySafetyBand.HIGH,
            leakedPiiFlags = LocalSmartRecognitionFixtureContract.leakedPiiFlags(
                fixture = fixture,
                suggestedName = understanding.analysis.nameDecision.suggestedName
            ),
            isNamingAligned = actualType == fixture.expectedType &&
                understanding.analysis.nameDecision.privacySafety.band == PrivacySafetyBand.HIGH
        )
    }

    private fun SmartRecognitionResult.candidateMargin(): Float {
        val secondConfidence = secondCandidate?.confidence ?: 0f
        return ((topCandidate.confidence - secondConfidence) * SCORE_SCALE)
            .coerceAtLeast(0f)
    }

    private fun assertPrivacySafe(report: String) {
        assertTrue(
            "Report privacy violations: ${LocalSmartRecognitionFixtureContract.validateReport(report)}",
            LocalSmartRecognitionFixtureContract.validateReport(report).isEmpty()
        )
        RAW_REPORT_FORBIDDEN_FRAGMENTS.forEach { fragment ->
            assertFalse("Report leaked raw fixture/document value: $fragment", report.contains(fragment))
        }
    }

    private data class CorpusBenchmarkRow(
        val id: String,
        val group: LocalSmartRecognitionV1FixtureCorpus.Group,
        val expectedType: DocumentType,
        val expectedMinimumStrength: SuggestionStrength,
        val actualType: DocumentType?,
        val strength: SuggestionStrength,
        val score: Float,
        val topCandidate: SmartRecognitionCandidate,
        val secondCandidate: SmartRecognitionCandidate?,
        val margin: Float,
        val evidence: List<SafeEvidence>,
        val conflicts: List<SafeConflict>,
        val forbiddenHighConfidenceHits: Set<DocumentType>,
        val status: RecognitionSuggestionStatus,
        val isPrivacySafeName: Boolean,
        val leakedPiiFlags: Set<LocalSmartRecognitionPiiFlag>,
        val isNamingAligned: Boolean
    ) {
        val isNegativeOrAdversarial: Boolean = group == LocalSmartRecognitionV1FixtureCorpus.Group.NEGATIVE_OTHER_ADVERSARIAL
        val abstained: Boolean = status == RecognitionSuggestionStatus.NO_STRONG_SUGGESTION &&
            actualType == null &&
            strength == SuggestionStrength.LOW
        val isHighConfidenceWrong: Boolean = strength == SuggestionStrength.HIGH &&
            actualType != null &&
            actualType != expectedType
        val hasForbiddenHighConfidenceHit: Boolean = forbiddenHighConfidenceHits.isNotEmpty()

        fun summary(): String =
            "$id expected=$expectedType actual=${actualType?.name ?: "NONE"} strength=$strength " +
                "score=${score.formatScore()} margin=${margin.formatScore()}"
    }

    private data class SafeEvidence(
        val documentType: DocumentType?,
        val evidenceType: EvidenceType,
        val key: String,
        val weight: Float
    ) {
        fun render(): String =
            "${documentType?.name ?: "ANY"}:$evidenceType:$key:${weight.formatScore()}"

        companion object {
            fun from(evidence: SmartRecognitionEvidence): SafeEvidence =
                SafeEvidence(
                    documentType = evidence.documentType,
                    evidenceType = evidence.evidenceType,
                    key = evidence.key,
                    weight = evidence.weight
                )
        }
    }

    private data class SafeConflict(
        val type: DocumentType,
        val key: String,
        val weight: Float
    ) {
        fun render(): String = "${type.name}:$key:${weight.formatScore()}"

        companion object {
            fun from(conflict: SmartRecognitionConflict): SafeConflict =
                SafeConflict(
                    type = conflict.type,
                    key = conflict.key,
                    weight = conflict.weight
                )
        }
    }

    private data class LocalSmartRecognitionV1CorpusReport(
        val rows: List<CorpusBenchmarkRow>
    ) {
        fun render(): String = buildString {
            appendLine("Local Smart Recognition v1 corpus benchmark")
            appendLine("fixtures=${rows.size}")
            appendLine("by_group=${rows.groupingBy { it.group }.eachCount().toSortedMap()}")
            appendLine("by_strength=${rows.groupingBy { it.strength }.eachCount().toSortedMap()}")
            appendLine("abstention_rate=${abstentionRate().formatScore()}%")
            appendLine("high_confidence_wrong=${rows.filter { it.isHighConfidenceWrong }.map { it.id }}")
            appendLine("forbidden_high_confidence_hits=${rows.filter { it.hasForbiddenHighConfidenceHit }.map { it.id }}")
            appendRatchetMetrics()
            rows.forEach { row ->
                appendLine(
                    listOf(
                        row.id,
                        "expected=${row.expectedType}",
                        "actual=${row.actualType?.name ?: "NONE"}",
                        "strength=${row.strength}",
                        "expectedMinStrength=${row.expectedMinimumStrength}",
                        "score=${row.score.formatScore()}",
                        "top=${row.topCandidate.type}:${row.topCandidate.score.formatScore()}",
                        "second=${row.secondCandidate?.let { "${it.type}:${it.score.formatScore()}" } ?: "NONE"}",
                        "margin=${row.margin.formatScore()}",
                        "evidence=${row.evidence.map { it.render() }}",
                        "conflicts=${row.conflicts.map { it.render() }}",
                        "forbiddenHigh=${row.forbiddenHighConfidenceHits}",
                        "abstained=${row.abstained}"
                    ).joinToString(" | ")
                )
            }
        }

        private fun abstentionRate(): Float {
            if (rows.isEmpty()) return 0f
            return rows.count { it.abstained } * 100f / rows.size
        }

        private fun StringBuilder.appendRatchetMetrics() {
            val metrics = LocalSmartRecognitionV1CorpusMetrics.from(rows)
            appendLine("ratchet_metrics=")
            metrics.byGroup.forEach { (group, value) ->
                appendLine(
                    "${group.name.lowercase()}_precision=${value.precision.formatScore()}% " +
                        "${group.name.lowercase()}_recall=${value.recall.formatScore()}%"
                )
            }
            appendLine("naming_alignment=${metrics.namingAlignment.formatScore()}%")
            appendLine("pii_safe_name_leakage_rate=${metrics.piiSafeNameLeakageRate.formatScore()}%")
            appendLine("pii_flag_leakage_rate=${metrics.piiFlagLeakageRate.formatScore()}%")
            appendLine("pii_flag_leaks=${metrics.piiFlagLeakSummaries}")
            appendLine("required_abstention_rate=${metrics.requiredAbstentionRate.formatScore()}%")
        }
    }

    private data class LocalSmartRecognitionV1CorpusMetrics(
        val byGroup: Map<LocalSmartRecognitionV1FixtureCorpus.Group, GroupMetrics>,
        val namingAlignment: Float,
        val namingMisalignmentIds: List<String>,
        val unsafeNameIds: List<String>,
        val piiSafeNameLeakageRate: Float,
        val piiFlagLeakSummaries: List<String>,
        val piiFlagLeakageRate: Float,
        val requiredAbstentionRate: Float,
        val nonAbstainingNegativeIds: List<String>
    ) {
        companion object {
            fun from(rows: List<CorpusBenchmarkRow>): LocalSmartRecognitionV1CorpusMetrics {
                val metricsByGroup = LocalSmartRecognitionV1FixtureCorpus.Group.entries.associateWith { group ->
                    GroupMetrics.from(group, rows)
                }
                val namingMisalignmentIds = rows.filter { !it.isNamingAligned }.map { it.id }
                val unsafeNameIds = rows.filter { !it.isPrivacySafeName }.map { it.id }
                val negativeRows = rows.filter { it.isNegativeOrAdversarial }
                val piiFlagLeakRows = rows.filter { it.leakedPiiFlags.isNotEmpty() }
                return LocalSmartRecognitionV1CorpusMetrics(
                    byGroup = metricsByGroup,
                    namingAlignment = percentage(rows.count { it.isNamingAligned }, rows.size),
                    namingMisalignmentIds = namingMisalignmentIds,
                    unsafeNameIds = unsafeNameIds,
                    piiSafeNameLeakageRate = percentage(unsafeNameIds.size, rows.size),
                    // Class names only: the matched value must never reach the report.
                    piiFlagLeakSummaries = piiFlagLeakRows.map { row ->
                        "${row.id}:${row.leakedPiiFlags.map { it.name }.sorted()}"
                    },
                    piiFlagLeakageRate = percentage(piiFlagLeakRows.size, rows.size),
                    requiredAbstentionRate = percentage(
                        negativeRows.count { it.abstained },
                        negativeRows.size
                    ),
                    nonAbstainingNegativeIds = negativeRows.filterNot { it.abstained }.map { it.id }
                )
            }
        }
    }

    private data class GroupMetrics(
        val precision: Float,
        val recall: Float,
        val incorrectPredictionIds: List<String>,
        val missedExpectedTypeIds: List<String>
    ) {
        companion object {
            fun from(
                group: LocalSmartRecognitionV1FixtureCorpus.Group,
                rows: List<CorpusBenchmarkRow>
            ): GroupMetrics {
                val groupRows = rows.filter { it.group == group }
                val expectedTypes = groupRows.map { it.expectedType }.toSet()
                val predictedGroupRows = rows.filter { it.actualType in expectedTypes }
                val correctRows = groupRows.filter { it.actualType == it.expectedType }
                return GroupMetrics(
                    precision = percentageOrPerfect(correctRows.size, predictedGroupRows.size),
                    recall = percentage(correctRows.size, groupRows.size),
                    incorrectPredictionIds = predictedGroupRows
                        .filter { it.actualType != it.expectedType }
                        .map { it.id },
                    missedExpectedTypeIds = groupRows
                        .filter { it.actualType != it.expectedType }
                        .map { it.id }
                )
            }
        }
    }

    private data class RatchetBaseline(
        val byGroup: Map<LocalSmartRecognitionV1FixtureCorpus.Group, GroupBaseline>,
        val minimumNamingAlignment: Float
    )

    private data class GroupBaseline(
        val minimumPrecision: Float,
        val minimumRecall: Float
    )

    private companion object {
        private const val CREATED_AT_MILLIS = 1_767_225_600_000L
        private const val SCORE_SCALE = 100f
        private val RATCHET_BASELINE = RatchetBaseline(
            byGroup = mapOf(
                LocalSmartRecognitionV1FixtureCorpus.Group.INVOICE to GroupBaseline(100f, 100f),
                LocalSmartRecognitionV1FixtureCorpus.Group.RECEIPT to GroupBaseline(100f, 100f),
                LocalSmartRecognitionV1FixtureCorpus.Group.BANK to GroupBaseline(100f, 75f),
                LocalSmartRecognitionV1FixtureCorpus.Group.INSURANCE to GroupBaseline(100f, 100f),
                LocalSmartRecognitionV1FixtureCorpus.Group.OFFICIAL_TAX to GroupBaseline(100f, 80f),
                LocalSmartRecognitionV1FixtureCorpus.Group.MEDICAL to GroupBaseline(100f, 100f),
                LocalSmartRecognitionV1FixtureCorpus.Group.CAR to GroupBaseline(100f, 0f),
                LocalSmartRecognitionV1FixtureCorpus.Group.HOUSING_CONTRACT to GroupBaseline(100f, 77.14f),
                LocalSmartRecognitionV1FixtureCorpus.Group.WORK to GroupBaseline(100f, 28.57f),
                LocalSmartRecognitionV1FixtureCorpus.Group.NEGATIVE_OTHER_ADVERSARIAL to GroupBaseline(100f, 0f)
            ),
            minimumNamingAlignment = 68f
        )
        private val RAW_REPORT_FORBIDDEN_FRAGMENTS = listOf(
            "Synthetic supplier invoice",
            "Synthetic market receipt",
            "Synthetic account statement",
            "Synthetic insurance policy",
            "Synthetic tax office notice",
            "Synthetic clinic visit summary",
            "Synthetic car service document",
            "Synthetic housing fee notice",
            "Synthetic service contract",
            "Synthetic employment document",
            "DEMO-TAX-",
            "DEMO-POL-",
            "DEMO-BANK-",
            "DEMO-CON-",
            "DEMO-WORK-",
            "DE00TEST"
        )

        private fun Float.formatScore(): String = "%.2f".format(this)

        private fun percentage(numerator: Int, denominator: Int): Float =
            if (denominator == 0) 0f else numerator * 100f / denominator

        private fun percentageOrPerfect(numerator: Int, denominator: Int): Float =
            if (denominator == 0) 100f else percentage(numerator, denominator)

        private fun List<CorpusBenchmarkRow>.highConfidenceWrongSummaries(): String =
            filter { it.isHighConfidenceWrong }.joinToString { it.summary() }

        private fun List<CorpusBenchmarkRow>.nonAbstainingNegativeSummaries(): String =
            filter { it.isNegativeOrAdversarial && !it.abstained }.joinToString { it.summary() }

        private fun List<CorpusBenchmarkRow>.forbiddenHighConfidenceSummaries(): String =
            filter { it.hasForbiddenHighConfidenceHit }.joinToString { it.summary() }
    }
}
