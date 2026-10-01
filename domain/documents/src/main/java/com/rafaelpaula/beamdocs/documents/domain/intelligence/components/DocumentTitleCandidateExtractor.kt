package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextStructuralSegmentType
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentTitleShortForms
import com.rafaelpaula.beamdocs.documents.domain.naming.DocumentTitleVocabulary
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
    JOINED_LINES,

    /** The candidate is a header without its closing document number (plan R3a). */
    NUMBER_CUT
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
 * [shortForm] is the controlled short name of its family, if the closed table
 * has one ([DocumentTitleShortForms], S4.3); ranking and refusals use [text].
 */
internal data class TitleCandidate(
    val text: String,
    val matchKey: String,
    val pageIndex: Int?,
    val firstLineIndex: Int,
    val lineCount: Int,
    val evidence: Set<TitleEvidence>,
    val blocks: Set<TitleBlockReason>,
    val confidence: SemanticConfidenceScore? = null,
    val shortForm: String? = null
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
 * why; an unresolved choice is never rendered. [shortTitle] is the short form
 * of [title], set only with it.
 */
internal data class TitleExtraction(
    val title: String?,
    val candidates: List<TitleCandidate>,
    val confidence: SemanticConfidenceScore? = null,
    val abstention: TitleAbstention? = null,
    val shortTitle: String? = null
) {
    val isAmbiguous: Boolean get() = abstention == TitleAbstention.AMBIGUOUS_CANDIDATES
}

/**
 * Concrete title candidates from the first page (OCR naming quality plan, slice 3).
 *
 * A line becomes a candidate only when it carries a title-family word from
 * [DocumentTitleVocabulary]; being near the top is evidence, never enough on its
 * own. Candidates come from the first [TitleCandidateRefusals.HEADER_LINE_LIMIT] non-empty lines of
 * the first page, not counting letterhead data ([TitleHeaderZone], Z4); later lines are reported as
 * [TitleBlockReason.BODY_ONLY].
 * Two neighbouring lines of one OCR block may form one title when the first
 * ends on a connector or the second continues in lowercase; a capital title
 * block of up to three lines is rebuilt from the page layout by
 * [TitleBlockReconstructor] (pre-save S4.1). A header that closes with its marked
 * document number is a candidate without it
 * ([GenericDocumentHeaderGrammar.coreBeforeNumber], plan R3a), unless its other
 * words could name a person or an admitted title already stands above it.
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
        val zone = TitleHeaderZone(pageLines)
        val candidates = mutableListOf<TitleCandidate>()
        var index = 0
        while (index < pageLines.size) {
            val parts = TitleBlockReconstructor.block(pageLines, index, ::canJoin)
            val line = parts.first()
            val printed = TitleBlockReconstructor.display(parts)
            // A header that closes with its document number is judged, and shown, without it (R3a).
            val core = GenericDocumentHeaderGrammar.coreBeforeNumber(printed)
                ?.takeUnless(TitleCandidateRefusals::coreMayNameAPerson)
            val display = core ?: printed
            if (DocumentTitleVocabulary.hasFamilyWord(display)) {
                val evidence = evidence(line, index, parts.size > 1, headerBlocks) +
                    setOfNotNull(TitleEvidence.NUMBER_CUT.takeIf { core != null })
                // Under a title the page already has, a numbered line is a reference to another
                // document (a statement row, `Faktura korygująca nr 12/2026`), not a second heading.
                val reference = core != null && candidates.any { it.isAdmitted && TitleEvidence.NUMBER_CUT !in it.evidence }
                val blocks = TitleCandidateRefusals.of(
                    display, parts, pageLines, index, text, firstPage, core, zone.position(index)
                ) +
                    setOfNotNull(TitleBlockReason.BODY_ONLY.takeIf { reference })
                val subject = pageLines.getOrNull(index + parts.size)
                    ?.takeIf { TitleBlockReconstructor.isSubjectLine(parts.last(), it) }
                candidates += TitleCandidate(
                    text = display,
                    matchKey = NamingTextKeys.matchKey(display),
                    pageIndex = line.pageIndex,
                    firstLineIndex = line.lineIndex,
                    lineCount = parts.size,
                    evidence = evidence,
                    blocks = blocks,
                    confidence = if (blocks.isEmpty()) confidence(display, index, evidence) else null,
                    shortForm = DocumentTitleShortForms.shorten(display, subject?.raw)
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
            ranked.copy(title = null, confidence = null, abstention = TitleAbstention.NOT_IN_HEADER, shortTitle = null)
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
            abstention = abstention,
            shortTitle = best.shortForm.takeIf { abstention == null }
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
            formatValidity = if (TitleCandidateRefusals.words(display).size <= SHORT_TITLE_WORDS) SHORT_FORM else LONG_FORM,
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
        val endsOnConnector = TitleCandidateRefusals.endsOnConnector(first.raw)
        val continuesLowercase = second.raw.trimStart().firstOrNull()?.isLowerCase() == true
        if (!endsOnConnector && !continuesLowercase) return false
        val joined = NamingTextKeys.display("${first.raw} ${second.raw}")
        return TitleCandidateRefusals.words(joined).size <= TitleCandidateRefusals.MAX_TITLE_WORDS &&
            joined.codePointCount(0, joined.length) <= DocumentNamingPolicy.MAX_SUGGESTED_NAME_LENGTH
    }

    private fun evidence(
        line: OcrTextLine,
        position: Int,
        joined: Boolean,
        headerBlocks: IntRange?
    ): Set<TitleEvidence> = buildSet {
        add(TitleEvidence.FAMILY_WORD)
        if (position < TitleCandidateRefusals.HEADER_LINE_LIMIT) add(TitleEvidence.HEADER_ZONE)
        if (headerBlocks != null && line.blockIndex != null && line.blockIndex in headerBlocks) {
            add(TitleEvidence.HEADER_SEGMENT)
        }
        if (line.bounds?.let { it.top <= TOP_OF_PAGE_LIMIT } == true) add(TitleEvidence.TOP_OF_PAGE)
        if (joined) add(TitleEvidence.JOINED_LINES)
    }

    private fun headerBlockRange(text: OcrDocumentText, firstPage: Int?): IntRange? =
        text.structuralSegments
            .firstOrNull { it.type == OcrTextStructuralSegmentType.HEADER && it.pageIndex == (firstPage ?: 0) }
            ?.let { it.startBlockIndex..it.endBlockIndex }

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

        private const val TOP_OF_PAGE_LIMIT = 0.35f
    }
}
