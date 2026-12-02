package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Whether the content of a tab draws a result computed for a typed query (App Flow, Start / Home
 * Route, search overlay). On Start and Favorites such a result belongs to the search overlay that
 * covers the tab; drawn on the tab's saved scroll state it would clamp the position the tab
 * returns to when the search closes.
 *
 * It goes by the result's identity, never by the live field: after close Favorites still presents
 * the query's result until its own arrives. Only `""` is the tab's own view; spaces are a query.
 * Folders, a drill-down and a nested list ([documentsSearchSurfaceOf] gives no Start or Favorites
 * surface for them) always use the saved state.
 */
internal fun drawsCoveredQueryResult(
    surface: DocumentsSearchSurface?,
    identity: DocumentsResultIdentity?
): Boolean =
    (surface == DocumentsSearchSurface.Home || surface == DocumentsSearchSurface.Favorites) &&
        identity is DocumentsResultIdentity.Library &&
        identity.searchQuery.isNotEmpty()

/**
 * The scroll state the content of [binding]'s page draws with: [saved], or, while it draws a
 * covered query result ([drawsCoveredQueryResult]), a throwaway state that is never saved. One
 * throwaway state per page, so a page's frames and its first-screen tracking keep one instance.
 */
@Composable
internal fun rememberContentListState(
    saved: LazyListState,
    binding: DocumentsScreenBinding,
    uiState: DocumentsUiState
): LazyListState {
    val queryResultState = remember(binding.pageKey) { LazyListState() }
    val surface = documentsSearchSurfaceOf(
        topLevelMode = binding.topLevelMode,
        forceDocumentList = binding.forceDocumentList,
        hasActiveViewFilter = binding.filters.hasActiveViewFilter
    )
    return if (drawsCoveredQueryResult(surface, uiState.resultIdentity)) queryResultState else saved
}
