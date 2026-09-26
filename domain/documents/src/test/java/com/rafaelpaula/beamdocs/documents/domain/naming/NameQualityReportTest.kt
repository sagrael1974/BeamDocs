package com.rafaelpaula.beamdocs.documents.domain.naming

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentUnderstandingEngine
import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionThresholds
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.ConfidenceScorer
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentCandidateExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentEntityExtractor
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentNameGenerator
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.DocumentTypeClassifier
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.OcrTextEntityReader
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import com.rafaelpaula.beamdocs.testutils.common.quality.ForbiddenClass
import com.rafaelpaula.beamdocs.testutils.common.quality.NameObservation
import com.rafaelpaula.beamdocs.testutils.common.quality.NameQualityCorpus
import com.rafaelpaula.beamdocs.testutils.common.quality.NameQualityFixture
import com.rafaelpaula.beamdocs.testutils.common.quality.NameResultRow
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityCorpusGuards
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityEvaluation
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityReport
import com.rafaelpaula.beamdocs.testutils.common.quality.QualitySplit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Runs the OCR naming quality corpus (`docs/codex/OCR_NAMING_FOLDER_QUALITY_PLAN.md`) through the
 * same text pipeline as the Smart Recognition benchmark and prints the privacy-safe report.
 *
 * Expectations come from `:test-utils:common`, which cannot see this module. The assertions guard
 * the harness and the leak ceiling; product-quality numbers are recorded, not enforced, until the
 * plan's later slices change the policy.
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
    fun `name quality report is privacy safe and within the leak ceiling`() {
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
        val personalLeaks = contractRows.filter { row -> (row.leaked - ForbiddenClass.SENSITIVE_ISSUER).isNotEmpty() }
        assertEquals("Personal data leaked into contract names", emptyList<NameResultRow>(), personalLeaks)
        val sensitiveIssuerLeaks = contractRows.count { ForbiddenClass.SENSITIVE_ISSUER in it.leaked }
        assertTrue(
            "Sensitive-issuer leaks rose above the slice-1 baseline: $sensitiveIssuerLeaks > " +
                "$SENSITIVE_ISSUER_LEAK_CEILING",
            sensitiveIssuerLeaks <= SENSITIVE_ISSUER_LEAK_CEILING
        )
    }

    /**
     * "Shown" mirrors what PostScan may offer: visible recognition confidence, a HIGH final privacy
     * band and a non-empty name other than the `Scan` fallback.
     */
    private fun observe(fixture: NameQualityFixture): NameObservation = try {
        val text = textCleaner.cleanToDocumentText(fixture.text)
        val candidateSet = candidateExtractor.extract(text, entityReader.read(text).entities)
        val analysis = understandingEngine.understand(
            candidateSet = candidateSet,
            nameLanguage = fixture.language.code
        ).analysis
        val name = analysis.nameDecision.suggestedName.trim()
        val shown = RecognitionThresholds.isVisible(analysis.confidence.overall) &&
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
         * Measured 2026-09-26: the pre-plan policy names medical documents after the clinic, which
         * the 2026-09-26 privacy table forbids. Slice 3 lowers this to zero; it must never grow.
         */
        const val SENSITIVE_ISSUER_LEAK_CEILING = 8
    }
}
