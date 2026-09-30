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

/**
 * Why a title candidate of [DocumentTitleCandidateExtractor] is refused: the closed
 * [TitleBlockReason] codes of one candidate. An empty set admits it to the ranking. The local
 * address, recipient and payment context is [TitleLocalContext]'s.
 */
internal object TitleCandidateRefusals {

    fun of(
        display: String,
        parts: List<OcrTextLine>,
        pageLines: List<OcrTextLine>,
        position: Int,
        text: OcrDocumentText,
        firstPage: Int?,
        core: String? = null
    ): Set<TitleBlockReason> = buildSet {
        val key = NamingTextKeys.dictionaryKey(display)
        val allWords = words(display)
        val first = parts.first()
        if (position >= HEADER_LINE_LIMIT) add(TitleBlockReason.BODY_ONLY)
        if (first.bounds?.let { it.top > BODY_TOP_LIMIT } == true) add(TitleBlockReason.BODY_ONLY)
        if (allWords.size > MAX_TITLE_WORDS) add(TitleBlockReason.BODY_ONLY)
        if (endsOnConnector(display)) add(TitleBlockReason.BODY_ONLY)
        if (display.last() in SENTENCE_END && allWords.size > SHORT_SENTENCE_WORDS) add(TitleBlockReason.BODY_ONLY)
        if (display.any { it.isDigit() } || display.contains(':')) add(TitleBlockReason.FIELD_VALUE)
        if (GenericDocumentHeaderGrammar.classify(display) != HeaderClass.NOT_GENERIC) {
            add(TitleBlockReason.GENERIC_HEADER)
        }
        if (TitleLocalContext.ADDRESS_MARKERS.containsMatchIn(key)) add(TitleBlockReason.ADDRESS_LIKE)
        if (TitleLocalContext.PAYMENT_MARKERS.containsMatchIn(key)) add(TitleBlockReason.PAYMENT_TERMS)
        if (ORGANIZATION_MARKERS.containsMatchIn(key)) add(TitleBlockReason.ORGANIZATION_NAME)
        if (key.split(' ').any { it in READER_PRONOUNS }) add(TitleBlockReason.READER_ADDRESS)
        val previous = pageLines.getOrNull(position - 1)
        val above = TitleLocalContext.neighbours(parts, pageLines, position).first
        if (listOfNotNull(previous, above).any { TitleLocalContext.isRecipientLabel(it.raw) }) {
            add(TitleBlockReason.RECIPIENT_CONTEXT)
        }
        if (NamingSensitivityEvidence.detect(key) != NamingSensitivity.NONE) add(TitleBlockReason.SENSITIVE_DETAIL)
        if (segmentOf(text, firstPage, first)?.type == OcrTextStructuralSegmentType.FOOTER) {
            add(TitleBlockReason.BODY_ONLY)
        }
        // A header judged without its number ([core], R3a) is read without it here too: the digits of
        // the cut number are no table row.
        addAll(TitleLocalContext.refusals(parts, pageLines, position, ownText = core))
    }

    private fun segmentOf(text: OcrDocumentText, firstPage: Int?, line: OcrTextLine): OcrTextStructuralSegment? {
        val block = line.blockIndex ?: return null
        return text.structuralSegments.firstOrNull { segment ->
            segment.pageIndex == (line.pageIndex ?: firstPage) &&
                block in segment.startBlockIndex..segment.endBlockIndex
        }
    }

    /**
     * Whether the words of a numbered header's [core] beside its title-family words could be a
     * person's name: an initial, or more than one capitalised word (`Rechnung für MAX MUSTERMANN`,
     * `Umowa J. Pellow`). Such a header keeps its number and with it its field refusal (R3a,
     * policy A): cutting the number must not turn a line with a name into a title. A name written
     * without capitals is not told from a qualifier (`Umowa najmu lokalu`) here.
     */
    fun coreMayNameAPerson(core: String): Boolean {
        val others = core.split(' ').filterNot(DocumentTitleVocabulary::hasFamilyWord)
        return others.any(INITIAL::matches) ||
            others.count { word -> word.firstOrNull(Char::isLetter)?.isUpperCase() == true } > 1
    }

    /** Whether [value] ends on a word a title does not end on. */
    fun endsOnConnector(value: String): Boolean = lastWord(value) in CONNECTORS

    fun words(value: String): List<String> = value.split(' ').filter { word -> word.any(Char::isLetterOrDigit) }

    private fun lastWord(value: String): String =
        NamingTextKeys.dictionaryKey(value).split(' ').lastOrNull { it.isNotBlank() }.orEmpty()

    /** The fallback header zone: the first fifteen non-empty lines of the first page. */
    const val HEADER_LINE_LIMIT = 15
    const val MAX_TITLE_WORDS = 8
    private const val SHORT_SENTENCE_WORDS = 3
    private const val BODY_TOP_LIMIT = 0.5f
    private val SENTENCE_END = setOf('.', '!', '?', ',', ';')
    private val INITIAL = Regex("\\p{Lu}\\.")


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

    private val ORGANIZATION_MARKERS = Regex(
        "(?:^|\\s)(?:gmbh|ag|kg|ug|ltd|limited|inc|llc|plc|s\\.?a\\.?|s\\.?l\\.?|sp\\. ?z ?o\\.? ?o\\.?|sp\\.? j\\.?|" +
            "s\\.?r\\.?l\\.?|s\\.?p\\.?a\\.?|sarl|sas|lda|b\\.?v\\.?|n\\.?v\\.?)(?:\\s|$)"
    )
}
