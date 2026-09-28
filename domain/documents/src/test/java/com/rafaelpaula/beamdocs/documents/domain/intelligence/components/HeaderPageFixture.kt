package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentUnderstandingEngine
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrRelativeBounds
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionSuggestionStatus
import com.rafaelpaula.beamdocs.documents.domain.intelligence.RecognitionThresholds
import com.rafaelpaula.beamdocs.documents.domain.intelligence.SuggestionStrength
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.documents.domain.naming.StandaloneTitleSuggestion

/**
 * A synthetic first page with line geometry, run through the full analysis to the name PostScan
 * may show (pre-save S4 header tests).
 */
internal class HeaderPageFixture {

    private val entityReader = OcrTextEntityReader.default()
    private val candidateExtractor = DocumentCandidateExtractor(DocumentTypeClassifier(), DocumentEntityExtractor())
    private val understandingEngine = DocumentUnderstandingEngine(
        ConfidenceScorer(),
        DocumentNameGenerator(PrivacySafetyEvaluator(), SmartNamingShadowStatsRecorder())
    )

    /** What PostScan may offer, as in `NameQualityReportTest`. */
    fun shownName(lines: List<OcrTextLine>): String? {
        val text = page(lines)
        val candidateSet = candidateExtractor.extract(text, entityReader.read(text).entities)
        val analysis = understandingEngine.understand(candidateSet = candidateSet, nameLanguage = "pl").analysis
        val name = analysis.nameDecision.suggestedName?.trim().orEmpty()
        val typed = analysis.recognitionStatus == RecognitionSuggestionStatus.SUGGESTION &&
            analysis.recognitionStrength != SuggestionStrength.LOW
        val standalone = !typed && StandaloneTitleSuggestion.qualifies(analysis.nameDecision)
        val shown = (RecognitionThresholds.isVisible(analysis.confidence.overall) || standalone) &&
            analysis.nameDecision.privacySafety.band == PrivacySafetyBand.HIGH &&
            name.isNotEmpty()
        return name.takeIf { shown }
    }

    /** A centred 24 pt line; the next one starts [top] when stacked under it. */
    fun big(raw: String, index: Int, top: Float = 0.1f) =
        line(raw, index, OcrRelativeBounds(0.35f, top, 0.65f, top + 0.022f))

    fun body(raw: String, index: Int) = line(raw, index, OcrRelativeBounds(0.1f, 0.2f, 0.4f, 0.21f))

    private fun line(raw: String, index: Int, bounds: OcrRelativeBounds) = OcrTextLine(
        raw = raw,
        normalized = raw.lowercase(),
        pageIndex = 0,
        blockIndex = index,
        lineIndex = index,
        bounds = bounds
    )

    private fun page(lines: List<OcrTextLine>) = OcrDocumentText(
        rawText = lines.joinToString("\n") { it.raw },
        extractionReady = lines.joinToString(" ") { it.raw },
        matchingReady = lines.joinToString(" ") { it.normalized },
        lines = lines
    )
}

/**
 * Person-name forms a header must never show (pre-save S4.2): several parts, particles, initials,
 * any letter case.
 */
internal object HeaderPersonNames {

    val all = listOf(
        "ANNA MARIA KOWALSKA-NOWAK",
        "MARÍA JOSÉ GARCÍA LÓPEZ",
        "JEAN-PIERRE DE LA FONTAINE",
        "JAN VAN DER BERG",
        "OLIWIA WIŚNIEWSKA-ZAJĄC",
        "María José García López",
        "Jean-Pierre de la Fontaine",
        "Jan van der Berg",
        "A. Testowska",
        "J. P. Pellow",
        "Anna T.",
        "anna testowska",
        "ANNA testowska",
        "ANNA TESTOWSKA",
        "Anna Testowska"
    )
}
