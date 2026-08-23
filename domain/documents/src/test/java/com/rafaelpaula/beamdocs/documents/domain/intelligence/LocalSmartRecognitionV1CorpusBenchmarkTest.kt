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
        assertPrivacySafe(report)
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
            appendMiniBaseline()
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

        private fun StringBuilder.appendMiniBaseline() {
            val focusTypes = listOf(DocumentType.INVOICE, DocumentType.RECEIPT, DocumentType.BANK)
            appendLine("mini_baseline=")
            focusTypes.forEach { type ->
                val expectedRows = rows.filter { it.expectedType == type }
                val predictedRows = rows.filter { it.actualType == type }
                val truePositives = expectedRows.count { it.actualType == type }
                val precision = percentage(truePositives, predictedRows.size)
                val recall = percentage(truePositives, expectedRows.size)
                val namingAlignment = percentage(
                    expectedRows.count { it.isNamingAligned },
                    expectedRows.size
                )
                appendLine(
                    "${type.name.lowercase()}_precision=${precision.formatScore()}% " +
                        "${type.name.lowercase()}_recall=${recall.formatScore()}% " +
                        "${type.name.lowercase()}_naming_alignment=${namingAlignment.formatScore()}%"
                )
            }
            appendLine("privacy_leakage_rate=${percentage(rows.count { !it.isPrivacySafeName }, rows.size).formatScore()}%")
        }

        private fun percentage(numerator: Int, denominator: Int): Float =
            if (denominator == 0) 0f else numerator * 100f / denominator
    }

    private companion object {
        private const val CREATED_AT_MILLIS = 1_767_225_600_000L
        private const val SCORE_SCALE = 100f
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

        private fun List<CorpusBenchmarkRow>.highConfidenceWrongSummaries(): String =
            filter { it.isHighConfidenceWrong }.joinToString { it.summary() }

        private fun List<CorpusBenchmarkRow>.nonAbstainingNegativeSummaries(): String =
            filter { it.isNegativeOrAdversarial && !it.abstained }.joinToString { it.summary() }

        private fun List<CorpusBenchmarkRow>.forbiddenHighConfidenceSummaries(): String =
            filter { it.hasForbiddenHighConfidenceHit }.joinToString { it.summary() }
    }
}
