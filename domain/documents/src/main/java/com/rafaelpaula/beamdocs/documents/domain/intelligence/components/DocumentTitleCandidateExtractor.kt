package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextStructuralSegment
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextStructuralSegmentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.GenericDocumentHeaderGrammar.HeaderClass
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentTitleVocabulary
import com.rafaelpaula.beamdocs.documents.domain.naming.NamingSensitivity
import com.rafaelpaula.beamdocs.documents.domain.naming.NamingSensitivityEvidence
import com.rafaelpaula.beamdocs.documents.domain.naming.NamingTextKeys
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceComponent
import com.rafaelpaula.beamdocs.documents.domain.naming.SemanticConfidenceScore
import com.rafaelpaula.beamdocs.documents.domain.naming.extractors.semanticConfidence

/** Why a title candidate was admitted. Closed codes only; never the candidate's text. */
internal enum class TitleEvidence {
    FAMILY_WORD,
    HEADER_ZONE,
    HEADER_SEGMENT,
    TOP_OF_PAGE,
    JOINED_LINES
}

/** Why a title candidate was refused. Closed codes, safe for diagnostics. */
internal enum class TitleBlockReason {
    BODY_ONLY,
    ADDRESS_LIKE,
    RECIPIENT_CONTEXT,
    SENSITIVE_DETAIL,
    PAYMENT_TERMS,
    TABLE_LIKE,
    FIELD_VALUE,
    GENERIC_HEADER,
    ORGANIZATION_NAME,

    /** The line speaks to the reader (`Przeglądaj swoje polisy`, `Your account`): copy, not a title. */
    READER_ADDRESS
}

/**
 * One possible concrete title. [text] is the display form and [matchKey] the
 * comparison key; both stay in memory for this analysis only. Provenance is the
 * page and the first source line; [lineCount] is 2 for a joined title.
 * [confidence] ranks admitted candidates; a blocked candidate has none.
 */
internal data class TitleCandidate(
    val text: String,
    val matchKey: String,
    val pageIndex: Int?,
    val firstLineIndex: Int,
    val lineCount: Int,
    val evidence: Set<TitleEvidence>,
    val blocks: Set<TitleBlockReason>,
    val confidence: SemanticConfidenceScore? = null
) {
    val isAdmitted: Boolean get() = blocks.isEmpty()
}

/** Why no title was chosen although admitted candidates exist. Closed codes, safe for diagnostics. */
internal enum class TitleAbstention {
    /** The best candidate scored below [DocumentTitleCandidateExtractor.ADMISSION_THRESHOLD]. */
    LOW_CONFIDENCE,

    /** Another distinct candidate scored within [DocumentTitleCandidateExtractor.MIN_MARGIN]. */
    AMBIGUOUS_CANDIDATES,

    /** A title without type evidence must head the page; the leader stands lower (slice 4d). */
    NOT_IN_HEADER
}

/**
 * The extractor's verdict. [title] and [confidence] are set only when the best
 * distinct admitted candidate clears the admission threshold and leads every
 * other distinct candidate by the minimum margin. Otherwise [abstention] says
 * why; an unresolved choice is never rendered.
 */
internal data class TitleExtraction(
    val title: String?,
    val candidates: List<TitleCandidate>,
    val confidence: SemanticConfidenceScore? = null,
    val abstention: TitleAbstention? = null
) {
    val isAmbiguous: Boolean get() = abstention == TitleAbstention.AMBIGUOUS_CANDIDATES
}

/**
 * Concrete title candidates from the first page (OCR naming quality plan, slice 3).
 *
 * A line becomes a candidate only when it carries a title-family word from
 * [DocumentTitleVocabulary]; being near the top is evidence, never enough on its
 * own. Candidates come from the first [HEADER_LINE_LIMIT] non-empty lines of
 * the first page; later lines are reported as [TitleBlockReason.BODY_ONLY].
 * Two neighbouring lines of one OCR block may form one title when the first
 * ends on a connector or the second continues in lowercase.
 *
 * Geometry is optional. When a line has a page-relative box, a line in the
 * lower half of the page is body text; a missing or invalid box leaves the
 * reading order in charge and adds no confidence.
 *
 * The extractor decides nothing about privacy. The naming privacy table and
 * `PrivacySafetyEvaluator` still judge the chosen title.
 */
internal class DocumentTitleCandidateExtractor {

    fun extract(text: OcrDocumentText): TitleExtraction {
        val firstPage = text.lines.mapNotNull { it.pageIndex }.minOrNull()
        val pageLines = text.lines
            .filter { it.pageIndex == firstPage || it.pageIndex == null }
            .filter { it.raw.isNotBlank() }
            .sortedBy { it.lineIndex }
        val headerBlocks = headerBlockRange(text, firstPage)
        val candidates = mutableListOf<TitleCandidate>()
        var index = 0
        while (index < pageLines.size) {
            val line = pageLines[index]
            val next = pageLines.getOrNull(index + 1)
            val joined = next?.takeIf { canJoin(line, it) }
            val parts = listOfNotNull(line, joined)
            val display = NamingTextKeys.display(parts.joinToString(" ") { it.raw })
            if (DocumentTitleVocabulary.hasFamilyWord(display)) {
                val evidence = evidence(line, index, joined != null, headerBlocks)
                val previous = pageLines.getOrNull(index - 1)
                val following = pageLines.getOrNull(index + parts.size)
                val blocks = blocks(display, parts, previous, following, index, text, firstPage)
                candidates += TitleCandidate(
                    text = display,
                    matchKey = NamingTextKeys.matchKey(display),
                    pageIndex = line.pageIndex,
                    firstLineIndex = line.lineIndex,
                    lineCount = parts.size,
                    evidence = evidence,
                    blocks = blocks,
                    confidence = if (blocks.isEmpty()) confidence(display, index, evidence) else null
                )
            }
            index += parts.size
        }
        return rank(candidates)
    }

    /**
     * Candidates with one match key are one title: its best-scored reading stands
     * for all. The leader must clear [ADMISSION_THRESHOLD] and beat every other
     * distinct title by [MIN_MARGIN]; a tie or a near tie is ambiguous.
     */
    /**
     * The title of a document without type evidence (slice 4d). The title is
     * then the only evidence, so on top of the usual ranking it must stand in
     * the leading lines or in a header box; a family word lower down (`Rappel
     * banque ferme vendredi` in a memo) is not enough.
     */
    fun extractStandalone(text: OcrDocumentText): TitleExtraction {
        val ranked = extract(text)
        val layout = ranked.confidence?.components?.get(SemanticConfidenceComponent.LAYOUT_CONSISTENCY)
            ?: return ranked
        return if (layout >= LEADING_LAYOUT) {
            ranked
        } else {
            ranked.copy(title = null, confidence = null, abstention = TitleAbstention.NOT_IN_HEADER)
        }
    }

    private fun rank(candidates: List<TitleCandidate>): TitleExtraction {
        val distinct = candidates
            .filter { it.isAdmitted }
            .groupBy { it.matchKey }
            .map { (_, same) -> same.maxBy { it.score() } }
            .sortedByDescending { it.score() }
        val best = distinct.firstOrNull() ?: return TitleExtraction(title = null, candidates = candidates)
        val runnerUp = distinct.getOrNull(1)
        val abstention = when {
            best.score() < ADMISSION_THRESHOLD -> TitleAbstention.LOW_CONFIDENCE
            runnerUp != null && best.score() - runnerUp.score() < MIN_MARGIN -> TitleAbstention.AMBIGUOUS_CANDIDATES
            else -> null
        }
        return TitleExtraction(
            title = best.text.takeIf { abstention == null },
            candidates = candidates,
            confidence = best.confidence.takeIf { abstention == null },
            abstention = abstention
        )
    }

    private fun TitleCandidate.score(): Float = confidence?.value ?: 0f

    /**
     * Heuristic ranking components on the shared semantic-confidence scale, not
     * probabilities: the family word is the anchor, a short line is valid form,
     * the header position or box is the layout, and a line standing on its own
     * (not joined with the next one) is the context.
     */
    private fun confidence(display: String, position: Int, evidence: Set<TitleEvidence>): SemanticConfidenceScore =
        semanticConfidence(
            inputQuality = NEUTRAL_INPUT_QUALITY,
            anchorStrength = FAMILY_ANCHOR,
            formatValidity = if (words(display).size <= SHORT_TITLE_WORDS) SHORT_FORM else LONG_FORM,
            layoutConsistency = when {
                TitleEvidence.TOP_OF_PAGE in evidence || TitleEvidence.HEADER_SEGMENT in evidence -> HEADER_LAYOUT
                position < LEADING_LINES -> LEADING_LAYOUT
                position < UPPER_LINES -> UPPER_LAYOUT
                else -> LOWER_LAYOUT
            },
            crossFieldConsistency = if (TitleEvidence.JOINED_LINES in evidence) JOINED_CONTEXT else STANDALONE_CONTEXT
        )

    private fun canJoin(first: OcrTextLine, second: OcrTextLine): Boolean {
        if (first.blockIndex == null || first.blockIndex != second.blockIndex) return false
        if (first.pageIndex != second.pageIndex || second.lineIndex != first.lineIndex + 1) return false
        if (second.raw.any { it.isDigit() || it == ':' }) return false
        val endsOnConnector = lastWord(first.raw) in CONNECTORS
        val continuesLowercase = second.raw.trimStart().firstOrNull()?.isLowerCase() == true
        if (!endsOnConnector && !continuesLowercase) return false
        val joined = NamingTextKeys.display("${first.raw} ${second.raw}")
        return words(joined).size <= MAX_TITLE_WORDS &&
            joined.codePointCount(0, joined.length) <= DocumentNamingPolicy.MAX_SUGGESTED_NAME_LENGTH
    }

    private fun evidence(
        line: OcrTextLine,
        position: Int,
        joined: Boolean,
        headerBlocks: IntRange?
    ): Set<TitleEvidence> = buildSet {
        add(TitleEvidence.FAMILY_WORD)
        if (position < HEADER_LINE_LIMIT) add(TitleEvidence.HEADER_ZONE)
        if (headerBlocks != null && line.blockIndex != null && line.blockIndex in headerBlocks) {
            add(TitleEvidence.HEADER_SEGMENT)
        }
        if (line.bounds?.let { it.top <= TOP_OF_PAGE_LIMIT } == true) add(TitleEvidence.TOP_OF_PAGE)
        if (joined) add(TitleEvidence.JOINED_LINES)
    }

    private fun blocks(
        display: String,
        parts: List<OcrTextLine>,
        previous: OcrTextLine?,
        following: OcrTextLine?,
        position: Int,
        text: OcrDocumentText,
        firstPage: Int?
    ): Set<TitleBlockReason> = buildSet {
        val key = NamingTextKeys.dictionaryKey(display)
        val allWords = words(display)
        val first = parts.first()
        if (position >= HEADER_LINE_LIMIT) add(TitleBlockReason.BODY_ONLY)
        if (first.bounds?.let { it.top > BODY_TOP_LIMIT } == true) add(TitleBlockReason.BODY_ONLY)
        if (allWords.size > MAX_TITLE_WORDS) add(TitleBlockReason.BODY_ONLY)
        if (lastWord(display) in CONNECTORS) add(TitleBlockReason.BODY_ONLY)
        if (display.last() in SENTENCE_END && allWords.size > SHORT_SENTENCE_WORDS) add(TitleBlockReason.BODY_ONLY)
        if (display.any { it.isDigit() } || display.contains(':')) add(TitleBlockReason.FIELD_VALUE)
        if (GenericDocumentHeaderGrammar.classify(display) != HeaderClass.NOT_GENERIC) {
            add(TitleBlockReason.GENERIC_HEADER)
        }
        if (ADDRESS_MARKERS.containsMatchIn(key)) add(TitleBlockReason.ADDRESS_LIKE)
        if (PAYMENT_MARKERS.containsMatchIn(key)) add(TitleBlockReason.PAYMENT_TERMS)
        if (ORGANIZATION_MARKERS.containsMatchIn(key)) add(TitleBlockReason.ORGANIZATION_NAME)
        if (key.split(' ').any { it in READER_PRONOUNS }) add(TitleBlockReason.READER_ADDRESS)
        if (previous != null && isRecipientLabel(previous.raw)) add(TitleBlockReason.RECIPIENT_CONTEXT)
        if (NamingSensitivityEvidence.detect(key) != NamingSensitivity.NONE) add(TitleBlockReason.SENSITIVE_DETAIL)
        if (segmentOf(text, firstPage, first)?.type == OcrTextStructuralSegmentType.FOOTER) {
            add(TitleBlockReason.BODY_ONLY)
        }
        val window = (listOfNotNull(previous) + parts + listOfNotNull(following))
            .filter { it.pageIndex == first.pageIndex }
        addAll(localSegmentBlocks(text, firstPage, window))
    }

    /**
     * An address, payment or table segment refuses a title only on local
     * evidence (slice 8b): the lines of the window (the candidate and the line
     * right before and after it, in reading order on the page) that lie in
     * such a segment must carry a structural signal, and the signal names the
     * reason. A payment or address line further away does not disqualify an
     * independent header. The window is counted in lines and the reason comes
     * from the line, not from the segment type, which follows the OCR blocks:
     * the same street line sits in an address segment on a scan and in a
     * table segment when the whole page is one block. Dates and years are
     * masked first: they are not a postal code, an amount or a table row.
     */
    private fun localSegmentBlocks(
        text: OcrDocumentText,
        firstPage: Int?,
        window: List<OcrTextLine>
    ): Set<TitleBlockReason> = buildSet {
        val lines = window
            .filter { segmentOf(text, firstPage, it)?.type in REFUSING_SEGMENTS }
            .map { OcrStructuralSignals.withoutDates(it.raw) }
        if (lines.isEmpty()) return@buildSet
        val raw = lines.joinToString("\n")
        if (OcrStructuralSignals.hasAddressCue(raw)) add(TitleBlockReason.ADDRESS_LIKE)
        if (OcrStructuralSignals.isPaymentText(raw)) add(TitleBlockReason.PAYMENT_TERMS)
        if (lines.any(OcrStructuralSignals::isDenseLine)) add(TitleBlockReason.TABLE_LIKE)
    }

    private fun segmentOf(text: OcrDocumentText, firstPage: Int?, line: OcrTextLine): OcrTextStructuralSegment? {
        val block = line.blockIndex ?: return null
        return text.structuralSegments.firstOrNull { segment ->
            segment.pageIndex == (line.pageIndex ?: firstPage) &&
                block in segment.startBlockIndex..segment.endBlockIndex
        }
    }

    private fun headerBlockRange(text: OcrDocumentText, firstPage: Int?): IntRange? =
        text.structuralSegments
            .firstOrNull { it.type == OcrTextStructuralSegmentType.HEADER && it.pageIndex == (firstPage ?: 0) }
            ?.let { it.startBlockIndex..it.endBlockIndex }

    private fun isRecipientLabel(raw: String): Boolean {
        val key = NamingTextKeys.dictionaryKey(raw).trimEnd(':', ' ')
        return RECIPIENT_LABELS.matches(key)
    }

    private fun words(value: String): List<String> = value.split(' ').filter { word -> word.any(Char::isLetterOrDigit) }

    private fun lastWord(value: String): String =
        NamingTextKeys.dictionaryKey(value).split(' ').lastOrNull { it.isNotBlank() }.orEmpty()

    internal companion object {
        /** Initial thresholds (plan, slice 4); change them only on the tuning split. */
        const val ADMISSION_THRESHOLD = DocumentNamingPolicy.MIN_TITLE_CONFIDENCE
        const val MIN_MARGIN = 0.10f

        /** OCR input quality is not judged here, so it is neutral and equal for every candidate. */
        private const val NEUTRAL_INPUT_QUALITY = 0.8f
        private const val FAMILY_ANCHOR = 0.9f
        private const val SHORT_TITLE_WORDS = 6
        private const val SHORT_FORM = 0.9f
        private const val LONG_FORM = 0.75f
        private const val HEADER_LAYOUT = 0.95f
        private const val LEADING_LINES = 3
        private const val LEADING_LAYOUT = 0.85f
        private const val UPPER_LINES = 8
        private const val UPPER_LAYOUT = 0.7f
        private const val LOWER_LAYOUT = 0.5f
        private const val STANDALONE_CONTEXT = 0.8f
        private const val JOINED_CONTEXT = 0.65f

        /** The fallback header zone: the first fifteen non-empty lines of the first page. */
        private const val HEADER_LINE_LIMIT = 15
        private const val MAX_TITLE_WORDS = 8
        private const val SHORT_SENTENCE_WORDS = 3
        private const val TOP_OF_PAGE_LIMIT = 0.35f
        private const val BODY_TOP_LIMIT = 0.5f
        private val SENTENCE_END = setOf('.', '!', '?', ',', ';')
        private val REFUSING_SEGMENTS = setOf(
            OcrTextStructuralSegmentType.ADDRESS,
            OcrTextStructuralSegmentType.PAYMENT,
            OcrTextStructuralSegmentType.TABLE_LIKE
        )

        /** Words a title does not end on: the line continues into a sentence or a party name. */
        private val CONNECTORS = setOf(
            "and", "or", "of", "for", "the", "to", "by", "with", "between", "from",
            "i", "a", "oraz", "lub", "z", "ze", "w", "we", "o", "dla", "na", "do", "od", "za", "miedzy", "pomiedzy",
            "und", "oder", "von", "vom", "fur", "zu", "zum", "zur", "mit", "der", "die", "das", "des", "dem", "den",
            "zwischen",
            "y", "o", "de", "del", "la", "el", "los", "las", "entre", "para", "por", "con",
            "et", "ou", "du", "des", "le", "les", "pour", "avec",
            "e", "di", "da", "il", "lo", "per", "tra", "fra", "con",
            "do", "da", "dos", "das", "os", "as", "com",
            "en", "of", "van", "het", "een", "voor", "met", "tussen"
        )

        /** Second-person possessives and pronouns per language, in dictionary-key form. */
        private val READER_PRONOUNS = setOf(
            "your", "you",
            "swoj", "swoja", "swoje", "swojej", "swoich", "twoj", "twoja", "twoje", "twojej", "twoich",
            "ihr", "ihre", "ihren", "ihrer", "ihres", "dein", "deine", "deinen",
            "tu", "tus", "su", "sus", "vuestro", "vuestra",
            "votre", "vos", "ton", "ta", "tes",
            "tuo", "tua", "tuoi", "tue", "vostro", "vostra",
            "seu", "seus", "suas", "teu",
            "uw", "jouw", "je"
        )

        private val RECIPIENT_LABELS = Regex(
            "^(?:bill to|ship to|to|recipient|customer|nabywca|odbiorca|adresat|platnik|" +
                "rechnungsempfanger|empfanger|an|kunde|cliente|destinatario|client|destinataire|" +
                "klant|ontvanger|geadresseerde)$"
        )
        private val ADDRESS_MARKERS = Regex(
            "(?:^|\\s)(?:ul\\.|al\\.|os\\.|street|st\\.|road|rd\\.|avenue|lane|strasse|str\\.|platz|weg|" +
                "rue|avenue|boulevard|calle|avenida|plaza|via|viale|piazza|rua|travessa|straat|laan|plein)(?:\\s|$)"
        )
        private val PAYMENT_MARKERS = Regex(
            "\\b(?:do zaplaty|termin platnosci|amount due|payable|payment terms|zahlbar|zu zahlen|zahlungsziel|" +
                "a pagar|plazo de pago|a payer|conditions de paiement|da pagare|te betalen|betaaltermijn|iban)\\b"
        )
        private val ORGANIZATION_MARKERS = Regex(
            "(?:^|\\s)(?:gmbh|ag|kg|ug|ltd|limited|inc|llc|plc|s\\.?a\\.?|s\\.?l\\.?|sp\\. ?z ?o\\.? ?o\\.?|sp\\.? j\\.?|" +
                "s\\.?r\\.?l\\.?|s\\.?p\\.?a\\.?|sarl|sas|lda|b\\.?v\\.?|n\\.?v\\.?)(?:\\s|$)"
        )
    }
}
