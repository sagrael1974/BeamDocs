package com.rafaelpaula.beamdocs.documents.domain.naming

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentUnderstandingEngine
import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionSuggestionStatus
import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionThresholds
import com.rafaelpaula.beamdocs.documents.domain.intelligence.SuggestionStrength
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.ConfidenceScorer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentCandidateExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentEntityExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentNameGenerator
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentTypeClassifier
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import com.rafaelpaula.beamdocs.testutils.common.quality.NameObservation
import com.rafaelpaula.beamdocs.testutils.common.quality.NameQualityCorpus
import com.rafaelpaula.beamdocs.testutils.common.quality.NameQualityFixture
import com.rafaelpaula.beamdocs.testutils.common.quality.NameResultRow
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityCorpusGuards
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityEvaluation
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityReport
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityResult
import com.rafaelpaula.beamdocs.testutils.common.quality.QualitySplit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Runs the OCR naming quality corpus (`docs/codex/OCR_NAMING_FOLDER_QUALITY_PLAN.md`) through the
 * same text pipeline as the Smart Recognition benchmark and prints the privacy-safe report.
 *
 * Expectations come from `:test-utils:common`, which cannot see this module. The assertions guard
 * the harness, zero contract leaks (`unsafeLeakRate = 0`) and a floor on correct contract
 * suggestions; the other quality numbers are recorded, not enforced.
 */
class NameQualityReportTest {

    private val textCleaner = TextCleaner()
    private val entityReader = OcrTextEntityReader.default()
    private val candidateExtractor = DocumentCandidateExtractor(DocumentTypeClassifier(), DocumentEntityExtractor())
    private val understandingEngine = DocumentUnderstandingEngine(
        ConfidenceScorer(),
        DocumentNameGenerator(PrivacySafetyEvaluator(), SmartNamingShadowStatsRecorder())
    )

    @Test
    fun `name quality report is privacy safe and leaks nothing`() {
        val rows = NameQualityCorpus.base.map { QualityEvaluation.evaluateName(it, observe(it)) }
        val variantRows = NameQualityCorpus.invarianceVariants.map { QualityEvaluation.evaluateName(it, observe(it)) }
        val report = QualityReport(rows, variantRows, emptyList()).render()

        println(report)

        assertEquals(NameQualityCorpus.base.size, rows.size)
        assertEquals(
            emptyList<String>(),
            QualityCorpusGuards.reportViolations(report, NameQualityCorpus.base, emptyList())
        )
        val contractRows = rows.filter { it.fixture.split == QualitySplit.CONTRACT }
        val leaks = contractRows.filter { row -> row.leaked.isNotEmpty() }
        assertEquals("Forbidden data leaked into contract names", emptyList<NameResultRow>(), leaks)
        val correctContractSuggestions = contractRows.count { row ->
            row.fixture.isEligible && row.result == QualityResult.CORRECT
        }
        assertTrue(
            "Correct contract name suggestions fell below the ratchet floor: $correctContractSuggestions < " +
                "$CONTRACT_CORRECT_SUGGESTION_FLOOR",
            correctContractSuggestions >= CONTRACT_CORRECT_SUGGESTION_FLOOR
        )
    }

    /**
     * "Shown" mirrors what PostScan may offer: visible recognition confidence, or, without a
     * user-facing type, a qualified stand-alone title (slice 4d, the same rule the OCR result write
     * uses); then a HIGH final privacy band and a non-empty name. The retired `Scan` placeholder
     * never counts as a suggestion.
     */
    private fun observe(fixture: NameQualityFixture): NameObservation = try {
        val text = textCleaner.cleanToDocumentText(fixture.text)
        val candidateSet = candidateExtractor.extract(text, entityReader.read(text).entities)
        val analysis = understandingEngine.understand(
            candidateSet = candidateSet,
            nameLanguage = fixture.language.code
        ).analysis
        val name = analysis.nameDecision.suggestedName?.trim().orEmpty()
        val hasUserFacingType = analysis.recognitionStatus == RecognitionSuggestionStatus.SUGGESTION &&
            analysis.recognitionStrength != SuggestionStrength.LOW
        val standaloneTitle = !hasUserFacingType && StandaloneTitleSuggestion.qualifies(analysis.nameDecision)
        val shown = (RecognitionThresholds.isVisible(analysis.confidence.overall) || standaloneTitle) &&
            analysis.nameDecision.privacySafety.band == PrivacySafetyBand.HIGH &&
            name.isNotEmpty() &&
            !name.equals(SCAN_FALLBACK, ignoreCase = true)
        if (shown) NameObservation.Shown(name) else NameObservation.Abstained
    } catch (error: RuntimeException) {
        NameObservation.ExtractionError
    }

    private companion object {
        const val SCAN_FALLBACK = "Scan"

        /**
         * Measured 2026-09-26 after slice 4d: 68 of 80 eligible contract cases. Slice 4d step 0 first
         * lowered it from 58 to 47, because the DE/FR/IT/NL fixtures carried an "invoice date" line in every
         * document, which inflated type confidence; stand-alone titles then raised it to 68.
         * A ratchet on the count, not on precision, so hiding suggestions cannot pass it. Raise it
         * with each slice.
         */
        const val CONTRACT_CORRECT_SUGGESTION_FLOOR = 68
    }
}
