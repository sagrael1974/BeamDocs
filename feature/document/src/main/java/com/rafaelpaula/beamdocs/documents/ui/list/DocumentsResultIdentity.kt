package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter

/**
 * The query inputs a documents result was computed from: the "result identity" of
 * `docs/codex/LIST_ENTRY_MOTION_PLAN.md`. A screen presents a result only for the view it asked
 * for, so a result left in the shared ViewModel by another view is never drawn as this one.
 */
sealed interface DocumentsResultIdentity {
    /** Start's recent preview. It reads no view input, so every preview result has this identity. */
    data object HomePreview : DocumentsResultIdentity

    /**
     * A full-library result. A folder is keyed by its id alone ([folderIdentityOf]), so a rename is
     * the same view. [toString] is redacted: the category and the query are user text.
     */
    data class Library(
        val topLevelMode: DocumentsTopLevelMode,
        val folder: FolderFilter,
        val quickFilter: QuickFilter?,
        val categoryFilter: String?,
        val searchQuery: String,
        val sortOrder: SortOrder
    ) : DocumentsResultIdentity {
        override fun toString(): String = "[documents-result-identity]"
    }

    /** Dokumenty's Search over the whole library (`FolderHubSearchStateHolder`); its query is in the tag. */
    data object DokumentySearch : DocumentsResultIdentity
}

/**
 * One Search's typed text with its session and revision (SR-19). A session starts each time the
 * query turns from blank to text, so closing Search (which clears the query) and reopening it with
 * the same words is a new session; each change of the text is a new revision. Never saved.
 *
 * [toString] is redacted: the query is user text.
 */
data class DocumentSearchRevision(
    val session: Int,
    val revision: Int,
    val query: String
) {
    /** The revision after the field shows [newQuery]; the same one when the text did not change. */
    fun next(newQuery: String): DocumentSearchRevision =
        if (newQuery == query) {
            this
        } else {
            DocumentSearchRevision(
                session = if (query.isBlank() && newQuery.isNotBlank()) session + 1 else session,
                revision = revision + 1,
                query = newQuery
            )
        }

    override fun toString(): String = "[document-search-revision session=$session revision=$revision]"

    companion object {
        val Initial = DocumentSearchRevision(session = 0, revision = 0, query = "")

        /** A search restored with [query] already typed, e.g. from saved state. */
        fun restored(query: String): DocumentSearchRevision = Initial.next(query)
    }
}

/**
 * What a Search match was computed for: the result [scope] and the [search] (session, query
 * revision, query). A match is shown only when both equal the current ones
 * ([DocumentSearchMatches.forSearch]); unlike [answers], the query is compared exactly.
 *
 * [toString] is redacted.
 */
data class DocumentSearchMatchTag(
    val scope: DocumentsResultIdentity,
    val search: DocumentSearchRevision
) {
    override fun toString(): String = "[document-search-match-tag]"
}

/** The folder part of a view: its id without its name. */
internal fun folderIdentityOf(filter: FolderFilter): FolderFilter =
    if (filter is FolderFilter.Folder) filter.copy(name = "") else filter

/** The identity of a result state; loading and the screen-wide error have none. */
internal val DocumentsUiState.resultIdentity: DocumentsResultIdentity?
    get() = when (this) {
        is DocumentsUiState.Success -> identity
        is DocumentsUiState.Empty -> identity
        DocumentsUiState.Loading,
        is DocumentsUiState.Error -> null
    }

/**
 * Whether a result with this identity answers [requested]. The search query is not compared: the
 * field is live and its result follows 300 ms later, so a result of the same view under an earlier
 * query is that view being refined while typing, not another view's rows.
 */
internal fun DocumentsResultIdentity.answers(requested: DocumentsResultIdentity): Boolean =
    when (this) {
        DocumentsResultIdentity.HomePreview -> requested == DocumentsResultIdentity.HomePreview
        is DocumentsResultIdentity.Library ->
            requested is DocumentsResultIdentity.Library && copy(searchQuery = requested.searchQuery) == requested
        DocumentsResultIdentity.DokumentySearch -> requested == DocumentsResultIdentity.DokumentySearch
    }
