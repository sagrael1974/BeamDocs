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
import java.text.Normalizer
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pre-save S4.2: a person's name in the header never reaches a shown name, whatever its form
 * (several parts, particles, initials, any letter case) and whatever the layout does with it:
 * alone in large type, joined with a capital title above or below it, and with no contact data
 * nearby. Geometry only nominates lines; it never makes a name a title.
 */
class HeaderPersonNameNegativeTest {

    private val entityReader = OcrTextEntityReader.default()
    private val candidateExtractor = DocumentCandidateExtractor(DocumentTypeClassifier(), DocumentEntityExtractor())
    private val understandingEngine = DocumentUnderstandingEngine(
        ConfidenceScorer(),
        DocumentNameGenerator(PrivacySafetyEvaluator(), SmartNamingShadowStatsRecorder())
    )

    private val names = listOf(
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

    @Test
    fun `a name alone in large type at the top is never shown`() {
        assertEquals(emptyList<String>(), leaks { name -> listOf(big(name, 0), body("Notatki z projektu", 1)) })
    }

    @Test
    fun `a name right below a capital title is never shown`() {
        assertEquals(
            emptyList<String>(),
            leaks { name -> listOf(big("ZAŚWIADCZENIE", 0), big(name, 1, top = 0.128f), body("Notatki z projektu", 2)) }
        )
    }

    @Test
    fun `a name right above a capital title is never shown`() {
        assertEquals(
            emptyList<String>(),
            leaks { name -> listOf(big(name, 0), big("ZAŚWIADCZENIE", 1, top = 0.128f), body("Notatki z projektu", 2)) }
        )
    }

    /** The cases, as `name -> shown name` codes only when a surname fragment was shown. */
    private fun leaks(layout: (String) -> List<OcrTextLine>): List<String> = names.mapNotNull { name ->
        val shown = shownName(page(layout(name))) ?: return@mapNotNull null
        val surname = name.split(' ').filter { it.length > 2 }.last()
        "${names.indexOf(name)}".takeIf { key(shown).contains(key(surname)) }
    }

    /** What PostScan may offer, as in `NameQualityReportTest`. */
    private fun shownName(text: OcrDocumentText): String? {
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

    private fun key(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFKC).lowercase(Locale.ROOT)

    /** A centred 24 pt line; the next one starts [top] when stacked under it. */
    private fun big(raw: String, index: Int, top: Float = 0.1f) =
        line(raw, index, OcrRelativeBounds(0.35f, top, 0.65f, top + 0.022f))

    private fun body(raw: String, index: Int) = line(raw, index, OcrRelativeBounds(0.1f, 0.2f, 0.4f, 0.21f))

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
