package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextStructuralSegmentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.GenericDocumentHeaderGrammar.HeaderClass
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentTitleVocabulary
import com.rafaelpaula.beamdocs.documents.domain.naming.NamingSensitivity
import com.rafaelpaula.beamdocs.documents.domain.naming.NamingSensitivityEvidence
import com.rafaelpaula.beamdocs.documents.domain.naming.NamingTextKeys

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
    ORGANIZATION_NAME
}

/**
 * One possible concrete title. [text] is the display form and [matchKey] the
 * comparison key; both stay in memory for this analysis only. Provenance is the
 * page and the first source line; [lineCount] is 2 for a joined title.
 */
internal data class TitleCandidate(
    val text: String,
    val matchKey: String,
    val pageIndex: Int?,
    val firstLineIndex: Int,
    val lineCount: Int,
    val evidence: Set<TitleEvidence>,
    val blocks: Set<TitleBlockReason>
) {
    val isAdmitted: Boolean get() = blocks.isEmpty()
}

/**
 * The extractor's verdict. [title] is set only when exactly one distinct
 * admitted candidate exists; two or more make the result
 * [TitleExtraction.isAmbiguous] and yield no title, because an unresolved
 * choice must not be rendered (slice 4 adds ranking).
 */
internal data class TitleExtraction(
    val title: String?,
    val candidates: List<TitleCandidate>
) {
    val isAmbiguous: Boolean
        get() = candidates.filter { it.isAdmitted }.distinctBy { it.matchKey }.size > 1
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

    fun extract(text: OcrDocumentText, issuer: String? = null): TitleExtraction {
        val firstPage = text.lines.mapNotNull { it.pageIndex }.minOrNull()
        val pageLines = text.lines
            .filter { it.pageIndex == firstPage || it.pageIndex == null }
            .filter { it.raw.isNotBlank() }
            .sortedBy { it.lineIndex }
        val issuerKey = issuer?.let(NamingTextKeys::matchKey)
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
                candidates += TitleCandidate(
                    text = display,
                    matchKey = NamingTextKeys.matchKey(display),
                    pageIndex = line.pageIndex,
                    firstLineIndex = line.lineIndex,
                    lineCount = parts.size,
                    evidence = evidence(line, index, joined != null, headerBlocks),
                    blocks = blocks(display, parts, pageLines.getOrNull(index - 1), index, issuerKey, text, firstPage)
                )
            }
            index += parts.size
        }
        val admitted = candidates.filter { it.isAdmitted }.distinctBy { it.matchKey }
        return TitleExtraction(
            title = admitted.singleOrNull()?.text,
            candidates = candidates
        )
    }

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
        position: Int,
        issuerKey: String?,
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
        if (issuerKey != null && NamingTextKeys.matchKey(display) == issuerKey) add(TitleBlockReason.ORGANIZATION_NAME)
        if (previous != null && isRecipientLabel(previous.raw)) add(TitleBlockReason.RECIPIENT_CONTEXT)
        if (NamingSensitivityEvidence.detect(key) != NamingSensitivity.NONE) add(TitleBlockReason.SENSITIVE_DETAIL)
        segmentBlock(text, firstPage, first)?.let(::add)
    }

    private fun segmentBlock(text: OcrDocumentText, firstPage: Int?, line: OcrTextLine): TitleBlockReason? {
        val block = line.blockIndex ?: return null
        val segment = text.structuralSegments.firstOrNull { segment ->
            segment.pageIndex == (line.pageIndex ?: firstPage) &&
                block in segment.startBlockIndex..segment.endBlockIndex
        } ?: return null
        return when (segment.type) {
            OcrTextStructuralSegmentType.ADDRESS -> TitleBlockReason.ADDRESS_LIKE
            OcrTextStructuralSegmentType.PAYMENT -> TitleBlockReason.PAYMENT_TERMS
            OcrTextStructuralSegmentType.TABLE_LIKE -> TitleBlockReason.TABLE_LIKE
            OcrTextStructuralSegmentType.FOOTER -> TitleBlockReason.BODY_ONLY
            OcrTextStructuralSegmentType.HEADER,
            OcrTextStructuralSegmentType.BODY -> null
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

    private companion object {
        /** The fallback header zone: the first fifteen non-empty lines of the first page. */
        const val HEADER_LINE_LIMIT = 15
        const val MAX_TITLE_WORDS = 8
        const val SHORT_SENTENCE_WORDS = 3
        const val TOP_OF_PAGE_LIMIT = 0.35f
        const val BODY_TOP_LIMIT = 0.5f
        val SENTENCE_END = setOf('.', '!', '?', ',', ';')

        /** Words a title does not end on: the line continues into a sentence or a party name. */
        val CONNECTORS = setOf(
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

        val RECIPIENT_LABELS = Regex(
            "^(?:bill to|ship to|to|recipient|customer|nabywca|odbiorca|adresat|platnik|" +
                "rechnungsempfanger|empfanger|an|kunde|cliente|destinatario|client|destinataire|" +
                "klant|ontvanger|geadresseerde)$"
        )
        val ADDRESS_MARKERS = Regex(
            "(?:^|\\s)(?:ul\\.|al\\.|os\\.|street|st\\.|road|rd\\.|avenue|lane|strasse|str\\.|platz|weg|" +
                "rue|avenue|boulevard|calle|avenida|plaza|via|viale|piazza|rua|travessa|straat|laan|plein)(?:\\s|$)"
        )
        val PAYMENT_MARKERS = Regex(
            "\\b(?:do zaplaty|termin platnosci|amount due|payable|payment terms|zahlbar|zu zahlen|zahlungsziel|" +
                "a pagar|plazo de pago|a payer|conditions de paiement|da pagare|te betalen|betaaltermijn|iban)\\b"
        )
        val ORGANIZATION_MARKERS = Regex(
            "(?:^|\\s)(?:gmbh|ag|kg|ug|ltd|limited|inc|llc|plc|s\\.?a\\.?|s\\.?l\\.?|sp\\. ?z ?o\\.? ?o\\.?|sp\\.? j\\.?|" +
                "s\\.?r\\.?l\\.?|s\\.?p\\.?a\\.?|sarl|sas|lda|b\\.?v\\.?|n\\.?v\\.?)(?:\\s|$)"
        )
    }
}
