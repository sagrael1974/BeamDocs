package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.unit.Dp

/**
 * Whether the content of a tab draws a result computed for a typed query (App Flow, Start / Home
 * Route, search overlay). On Start such a result belongs to the search overlay that
 * covers the tab; drawn on the tab's saved scroll state it would clamp the position the tab
 * returns to when the search closes.
 *
 * It goes by the result's identity, never by the live field. Only `""` is the tab's own view;
 * spaces are a query.
 * Every other list ([documentsSearchSurfaceOf] gives no Start surface for them) is decided by
 * [drawsFolderSearchState] or draws on the saved state.
 */
internal fun drawsCoveredQueryResult(
    surface: DocumentsSearchSurface?,
    identity: DocumentsResultIdentity?
): Boolean =
    surface == DocumentsSearchSurface.Home && identity.carriesQuery()

/**
 * Whether a list scoped to one folder ([isScopedToOneFolder], the one owner) draws on its page's
 * search state (App Flow, folder interior item 7): while inline Search is open, or while the drawn
 * result's identity has a non-empty query (spaces are a query; the result of a closed Search's
 * query is still drawn until the unfiltered one is presented). Otherwise it draws on the saved
 * state, which therefore only ever draws the folder's own view with hero and heading. It reads the
 * Search flag and the result's identity, never the live query field. The Dokumenty root, nested
 * `Wszystkie` / `Ostatnie` and quick-filter or category drill-downs are not folder lists: false.
 */
internal fun drawsFolderSearchState(
    filters: DocumentsFilterBinding,
    isSearchMode: Boolean,
    identity: DocumentsResultIdentity?
): Boolean =
    isScopedToOneFolder(filters.currentFilter, filters.documentListFilter) &&
        (isSearchMode || identity.carriesQuery())

private fun DocumentsResultIdentity?.carriesQuery(): Boolean =
    this is DocumentsResultIdentity.Library && searchQuery.isNotEmpty()

/**
 * The scroll state a page's content draws on and the inline Search flag it was chosen with. The
 * content frame carries both, so "no hero, no heading" ([DocumentsListLayout.isSearchMode]) and the
 * state always come from the same value of the flag, also in a frame held by a crossfade.
 */
@Stable
internal data class DocumentsContentList(
    val listState: LazyListState,
    val isSearchMode: Boolean
) {
    fun layout(horizontalContentPadding: Dp, bottomContentPadding: Dp): DocumentsListLayout =
        DocumentsListLayout(
            listState = listState,
            isSearchMode = isSearchMode,
            horizontalContentPadding = horizontalContentPadding,
            bottomContentPadding = bottomContentPadding
        )
}

/**
 * The scroll state the content of [binding]'s page draws with: [saved]; while it draws a covered
 * query result ([drawsCoveredQueryResult]), a throwaway state that is never saved, one per page, so
 * a page's frames and its first-screen tracking keep one instance; while a folder list draws on
 * its search state ([drawsFolderSearchState]), that search state. The search state belongs to the
 * page like [saved] (saved with it, new for a new page) and lives exactly while the rule holds: a
 * Search opened from the folder's own view starts at the start of the list.
 */
@Composable
internal fun rememberContentListState(
    saved: LazyListState,
    binding: DocumentsScreenBinding,
    uiState: DocumentsUiState,
    state: DocumentsScreenState
): DocumentsContentList {
    val isSearchMode = state.isSearchMode
    val identity = uiState.resultIdentity
    val queryResultState = remember(binding.pageKey) { LazyListState() }
    val surface = documentsSearchSurfaceOf(
        topLevelMode = binding.topLevelMode,
        forceDocumentList = binding.forceDocumentList,
        hasActiveViewFilter = binding.filters.hasActiveViewFilter
    )
    val listState = when {
        drawsCoveredQueryResult(surface, identity) -> queryResultState
        drawsFolderSearchState(binding.filters, isSearchMode, identity) ->
            rememberSaveable(binding.pageKey, saver = LazyListState.Saver) { LazyListState() }
        else -> saved
    }
    return DocumentsContentList(listState = listState, isSearchMode = isSearchMode)
}
