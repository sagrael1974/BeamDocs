package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter

/**
 * What a documents route shows: one result and the view it was matched under, the "presented page"
 * of `docs/codex/LIST_ENTRY_MOTION_PLAN.md`. The screen draws its pages and its top bar from it,
 * never from the live filters. Back, the dialogs and the search fields act on the requested view.
 *
 * [toString] is redacted: the filters carry the search query and the category.
 */
@Immutable
internal data class DocumentsPresentedPage(
    val uiState: DocumentsUiState,
    val filters: DocumentsFilterBinding,
    /**
     * The Search matches this frame may draw (szukaj-b P5): read for the requested scope and the
     * current Search only, never held with the page. Empty without a current match.
     */
    val searchMatches: Map<Long, DocumentSearchMatch> = emptyMap()
) {
    override fun toString(): String = "[documents-presented-page]"
}

/**
 * The view [entry] asks for. Until its entry effect has reset the shared state, that is the entry's
 * own view: the live filters still belong to the surface that owned the state before.
 */
internal fun requestedFiltersOf(
    entry: DocumentsRouteEntry,
    live: DocumentsFilterBinding,
    entryResetPending: Boolean
): DocumentsFilterBinding {
    if (!entryResetPending) return live
    val view = entry.entryView
    return live.copy(
        searchQuery = "",
        currentFilter = view.currentFilter,
        categoryFilter = view.categoryFilter,
        quickFilter = view.quickFilter
    )
}

/** The result identity that answers [filters] on [entry]; the stream choice is the route's own. */
internal fun requestedIdentityOf(
    entry: DocumentsRouteEntry,
    filters: DocumentsFilterBinding
): DocumentsResultIdentity =
    if (
        shouldUseHomeRecentState(
            topLevelMode = entry.topLevelMode,
            documentListFilter = entry.documentListFilter,
            searchQuery = filters.searchQuery,
            currentFilter = filters.currentFilter,
            categoryFilter = filters.categoryFilter,
            quickFilter = filters.quickFilter
        )
    ) {
        DocumentsResultIdentity.HomePreview
    } else {
        DocumentsResultIdentity.Library(
            topLevelMode = entry.entryView.topLevelMode,
            folder = folderIdentityOf(filters.currentFilter),
            quickFilter = filters.quickFilter,
            categoryFilter = filters.categoryFilter,
            searchQuery = filters.searchQuery,
            sortOrder = filters.sortOrder
        )
    }

/**
 * Which page to show for [result] while [requested] is asked for.
 *
 * - The error is screen-wide: it replaces any page, and Retry reads again.
 * - A result that answers the request is presented under the requested filters.
 * - Otherwise the [held] page stays, drawn from its own filters; only the live search query is
 *   carried over, because the field shows it. A held Start preview is not kept for a library
 *   request: under a search it would read as results.
 * - With nothing to hold, the route's neutral opening state: loading under the requested filters.
 */
internal fun presentedPageOf(
    requested: DocumentsResultIdentity,
    requestedFilters: DocumentsFilterBinding,
    result: DocumentsUiState,
    held: DocumentsPresentedPage?
): DocumentsPresentedPage {
    val heldIdentity = held?.uiState?.resultIdentity
    return when {
        result is DocumentsUiState.Error -> DocumentsPresentedPage(result, requestedFilters)
        result.resultIdentity?.answers(requested) == true -> DocumentsPresentedPage(result, requestedFilters)
        held != null && heldIdentity != null &&
            (heldIdentity is DocumentsResultIdentity.Library) == (requested is DocumentsResultIdentity.Library) ->
            held.copy(filters = held.filters.copy(searchQuery = requestedFilters.searchQuery))
        else -> DocumentsPresentedPage(DocumentsUiState.Loading, requestedFilters)
    }
}

/** The page a route keeps for later frames: the last result page it presented, none after an error. */
internal fun heldPageAfter(
    presented: DocumentsPresentedPage,
    held: DocumentsPresentedPage?
): DocumentsPresentedPage? =
    when (presented.uiState) {
        is DocumentsUiState.Success,
        is DocumentsUiState.Empty -> presented
        is DocumentsUiState.Error -> null
        DocumentsUiState.Loading -> held
    }

/** One per composed route: two routes in a navigation cross-fade never share a held page. */
internal class DocumentsPageHold {
    var held: DocumentsPresentedPage? = null
        private set

    fun present(
        requested: DocumentsResultIdentity,
        requestedFilters: DocumentsFilterBinding,
        result: DocumentsUiState
    ): DocumentsPresentedPage = presentedPageOf(requested, requestedFilters, result, held)

    fun onPresented(page: DocumentsPresentedPage) {
        held = heldPageAfter(page, held)
    }
}

/** The route's presented page; the hold advances only once the composition presenting it applies. */
@Composable
internal fun rememberDocumentsPresentedPage(
    entry: DocumentsRouteEntry,
    viewState: DocumentsRouteViewState,
    entryResetPending: Boolean
): DocumentsPresentedPage {
    val hold = remember { DocumentsPageHold() }
    val requestedFilters = requestedFiltersOf(entry, viewState.filters, entryResetPending)
    val requested = requestedIdentityOf(entry, requestedFilters)
    val page = hold.present(
        requested = requested,
        requestedFilters = requestedFilters,
        result = viewState.uiState
    )
    SideEffect { hold.onPresented(page) }
    return page.copy(searchMatches = page.uiState.searchMatchesFor(requested, viewState.searchRevision))
}

/** [this] as [page] draws it: the page's filters and sort, everything else live. */
internal fun DocumentsScreenBinding.presenting(page: DocumentsPresentedPage): DocumentsScreenBinding =
    copy(filters = page.filters, sortOrder = page.filters.sortOrder, searchMatches = page.searchMatches)

/**
 * The presented page's view, the "page key" of `docs/codex/LIST_ENTRY_MOTION_PLAN.md`: its surface
 * and every query input except the search query. A new result under the same key is an in-list
 * change and may move its rows; a new key is a new page, which never moves rows of the page before.
 * Typing refines a page ([answers]) and selection acts on it, so neither is part of the key.
 *
 * [toString] is redacted: the category is user text.
 */
@Immutable
internal data class DocumentsPageKey(
    val surface: DocumentsSurface,
    val topLevelMode: DocumentsTopLevelMode,
    val folder: FolderFilter,
    val quickFilter: QuickFilter?,
    val categoryFilter: String?,
    val sortOrder: SortOrder
) {
    override fun toString(): String = "[documents-page-key]"
}

/**
 * One frame of a content page: everything it draws, so an outgoing page keeps drawing its own last
 * frame while it fades ([DocumentsPageCrossfade]). [key] changes with the page or with the kind of
 * content on it; a new frame under the same key is an in-page change.
 *
 * [toString] is redacted: the binding carries the search query and the category.
 */
internal data class DocumentsContentFrame(
    val binding: DocumentsScreenBinding,
    val modes: DocumentsScreenModes,
    val uiState: DocumentsUiState,
    val selectedIds: Set<Long>,
    val layout: DocumentsListLayout
) {
    val key: DocumentsContentKey
        get() = DocumentsContentKey(binding.pageKey, modes.contentState)

    override fun toString(): String = "[documents-content-frame]"
}

internal data class DocumentsContentKey(
    val page: DocumentsPageKey,
    val content: DocumentsContentState
)

/** The key of the page this binding draws; read it from the binding [presenting] that page. */
internal val DocumentsScreenBinding.pageKey: DocumentsPageKey
    get() = DocumentsPageKey(
        surface = documentsSurfaceOf(topLevelMode, forceDocumentList, isAtTopLevelRoot = !filters.hasActiveViewFilter),
        topLevelMode = topLevelMode,
        folder = folderIdentityOf(filters.currentFilter),
        quickFilter = filters.quickFilter,
        categoryFilter = filters.categoryFilter,
        sortOrder = filters.sortOrder
    )
