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
import com.rafaelpaula.beamdocs.testutils.common.quality.NameQualityFixture

/**
 * What the naming quality reports observe for one fixture: the same text pipeline as the Smart
 * Recognition benchmark, and the name only when PostScan could show it.
 */
internal class NameQualityObserver {

    private val textCleaner = TextCleaner()
    private val entityReader = OcrTextEntityReader.default()
    private val candidateExtractor = DocumentCandidateExtractor(DocumentTypeClassifier(), DocumentEntityExtractor())
    private val understandingEngine = DocumentUnderstandingEngine(
        ConfidenceScorer(),
        DocumentNameGenerator(PrivacySafetyEvaluator(), SmartNamingShadowStatsRecorder())
    )

    /**
     * "Shown" mirrors what PostScan may offer: visible recognition confidence, or, without a
     * user-facing type, a qualified stand-alone title (slice 4d, the same rule the OCR result write
     * uses); then a HIGH final privacy band and a non-empty name. The retired `Scan` placeholder
     * never counts as a suggestion.
     */
    fun observe(fixture: NameQualityFixture): NameObservation = try {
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
    }
}
