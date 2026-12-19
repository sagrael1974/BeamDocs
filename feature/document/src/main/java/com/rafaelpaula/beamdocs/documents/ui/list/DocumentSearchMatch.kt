package com.rafaelpaula.beamdocs.documents.ui.list

/**
 * Part of a shown text, [start] inclusive to [end] exclusive, always on whole original characters
 * (no split surrogate pair, no base letter without its combining marks).
 */
data class DocumentSearchRange(val start: Int, val end: Int) {
    init {
        require(start in 0..end) { "Invalid range" }
    }
}

/**
 * Where a Search query matches one found document (szukaj-b P5, owner `BeamDocs_App_Flow.md`
 * "2026-12-19 Search match"): [titleHighlights] in the document's `listTitle`, and the one
 * recognised-text [textLine], or `null` when the rules show none.
 *
 * [toString] is redacted: the line is recognised text.
 */
data class DocumentSearchMatch(
    val titleHighlights: List<DocumentSearchRange>,
    val textLine: DocumentSearchTextLine?
) {
    override fun toString(): String =
        "[document-search-match titleHighlights=${titleHighlights.size} line=${textLine != null}]"
}

/**
 * One line of recognised text around the match: line breaks and repeated spaces collapsed to one
 * space, "…" where the text is cut. [highlights] are ranges of [text]; [matchStart] is where the
 * first highlighted match begins. The line is already bounded around the match; how much of it fits
 * is the card's measure: [droppingWordsBeforeMatch] drops the words before the match first.
 *
 * [toString] is redacted: [text] is recognised text.
 */
data class DocumentSearchTextLine(
    val text: String,
    val highlights: List<DocumentSearchRange>,
    val matchStart: Int
) {
    /** The whole words between the line's start (after a leading "…") and [matchStart]. */
    val wordsBeforeMatch: Int
        get() = wordStartsBeforeMatch().size

    /**
     * This line without its first [count] words before the match, "…" in their place. From
     * [wordsBeforeMatch] on, the line starts with "…" directly followed by the match.
     */
    fun droppingWordsBeforeMatch(count: Int): DocumentSearchTextLine {
        if (count <= 0) return this
        val starts = wordStartsBeforeMatch()
        if (starts.isEmpty()) return this
        val cut = if (count < starts.size) starts[count] else matchStart
        val shift = cut - Ellipsis.length
        return DocumentSearchTextLine(
            text = Ellipsis + text.substring(cut),
            highlights = highlights.filter { it.start >= cut }.map { DocumentSearchRange(it.start - shift, it.end - shift) },
            matchStart = matchStart - shift
        )
    }

    private fun wordStartsBeforeMatch(): List<Int> {
        val first = if (text.startsWith(Ellipsis)) Ellipsis.length else 0
        return (first until matchStart).filter { index ->
            text[index] != ' ' && (index == first || text[index - 1] == ' ')
        }
    }

    override fun toString(): String =
        "[document-search-text-line length=${text.length} highlights=${highlights.size}]"

    companion object {
        const val Ellipsis = "…"
    }
}

/**
 * The matches of one result, beside its documents (never fields of [DocumentUiModel]), tagged with
 * the Search they were computed for. [forSearch] hands them out only to that exact Search.
 *
 * [toString] is redacted: it counts only.
 */
class DocumentSearchMatches(
    val tag: DocumentSearchMatchTag,
    private val byDocumentId: Map<Long, DocumentSearchMatch>
) {
    /**
     * The matches by document id when [scope] and [search] are the ones they were computed for,
     * otherwise none: a match of another session, query revision or result scope is never shown.
     */
    fun forSearch(scope: DocumentsResultIdentity?, search: DocumentSearchRevision): Map<Long, DocumentSearchMatch> =
        if (scope != null && tag == DocumentSearchMatchTag(scope, search)) byDocumentId else emptyMap()

    override fun equals(other: Any?): Boolean =
        other is DocumentSearchMatches && other.tag == tag && other.byDocumentId == byDocumentId

    override fun hashCode(): Int = 31 * tag.hashCode() + byDocumentId.hashCode()

    override fun toString(): String = "[document-search-matches count=${byDocumentId.size}]"

    companion object {
        /**
         * The matches of [documents] (the found documents only) under [tag]'s query: one finder
         * call per document. Documents without anything to show are left out.
         */
        fun of(documents: List<DocumentUiModel>, tag: DocumentSearchMatchTag): DocumentSearchMatches {
            val tokens = DocumentSearchMatcher.queryTokens(tag.search.query)
            val byId = if (tokens.isEmpty()) {
                emptyMap()
            } else {
                documents.mapNotNull { document ->
                    DocumentSearchMatchFinder.find(document.listTitle, document.extractedText, tokens)
                        ?.let { document.id to it }
                }.toMap()
            }
            return DocumentSearchMatches(tag, byId)
        }
    }
}
