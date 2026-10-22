package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter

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
    }
