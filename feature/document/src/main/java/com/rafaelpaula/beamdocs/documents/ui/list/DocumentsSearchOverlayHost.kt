package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchOverlay
import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchOverlayField
import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchOverlaySelection
import com.rafaelpaula.beamdocs.documents.ui.list.content.DocumentsListSection
import com.rafaelpaula.beamdocs.documents.ui.list.content.FoldersSearchResultsContent
import com.rafaelpaula.beamdocs.documents.ui.list.content.foldersRootData
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardPresentation

/** A top-level tab whose search opens as the full-screen [SearchOverlay]. */
internal enum class DocumentsSearchSurface { Home, Favorites, Folders }

/**
 * The tab whose overlay search is available, or null. A nested list or a drill-down keeps the
 * search top bar it already has.
 */
internal fun documentsSearchSurfaceOf(
    topLevelMode: DocumentsTopLevelMode,
    forceDocumentList: Boolean,
    hasActiveViewFilter: Boolean
): DocumentsSearchSurface? =
    if (forceDocumentList || hasActiveViewFilter) {
        null
    } else {
        when (topLevelMode) {
            DocumentsTopLevelMode.Home -> DocumentsSearchSurface.Home
            DocumentsTopLevelMode.Favorites -> DocumentsSearchSurface.Favorites
            DocumentsTopLevelMode.Folders -> DocumentsSearchSurface.Folders
        }
    }

/** An open field or a query that is still applied keeps the overlay up, as it kept the inline field. */
internal fun isSearchOverlayVisible(search: InlineSearchBinding?): Boolean =
    search != null && (search.state.expanded || search.query.isNotBlank())

/**
 * Hosts the search overlay above the whole documents screen, header included, and reports its
 * visibility so the shell can step its navigation aside while the keyboard is up.
 */
@Composable
internal fun DocumentsSearchOverlayHost(
    binding: DocumentsScreenBinding,
    state: DocumentsScreenState,
    uiState: DocumentsUiState,
    selectedIds: Set<Long>,
    layout: DocumentsListLayout,
    onVisibleChanged: (Boolean) -> Unit
) {
    val surface = documentsSearchSurfaceOf(
        topLevelMode = binding.topLevelMode,
        forceDocumentList = binding.forceDocumentList,
        hasActiveViewFilter = binding.filters.hasActiveViewFilter
    )
    val search = when (surface) {
        DocumentsSearchSurface.Home -> binding.homeSearchBinding(state)
        DocumentsSearchSurface.Favorites -> binding.favoritesSearchBinding(state)
        DocumentsSearchSurface.Folders -> binding.folderSearchBinding(state)
        null -> null
    }
    val visible = isSearchOverlayVisible(search)
    val latestOnVisibleChanged by rememberUpdatedState(onVisibleChanged)
    LaunchedEffect(visible) { latestOnVisibleChanged(visible) }
    DisposableEffect(Unit) { onDispose { latestOnVisibleChanged(false) } }
    if (search == null) return

    // The overlay is pinned to its own design (the registry entry of Search), also over a screen in
    // Redesign B. The visibility report above stays outside, whatever renders.
    BeamScreenTheme(BeamScreen.Search) {
        SearchOverlay(
            visible = visible,
            field = SearchOverlayField(
                query = search.query,
                placeholder = stringResource(
                    if (surface == DocumentsSearchSurface.Folders) {
                        R.string.folder_search_placeholder
                    } else {
                        R.string.search_documents_pro
                    }
                ),
                openRequestVersion = search.state.openRequestVersion,
                onQueryChange = search.onQueryChange,
                onFocusChanged = search.onFocusChanged,
                onClose = search.onClose
            ),
            selection = selectedIds.takeIf { it.isNotEmpty() }?.let { ids ->
                SearchOverlaySelection(
                    count = ids.size,
                    onClear = { binding.callbacks.onAction(DocumentsAction.ClearSelection) }
                )
            },
            horizontalPadding = layout.horizontalContentPadding
        ) {
            if (search.query.isBlank()) return@SearchOverlay
            if (surface == DocumentsSearchSurface.Folders) {
                FoldersSearchResultsContent(
                    data = binding.foldersRootData(uiState),
                    search = binding.folderSearch,
                    onSearchClose = search.onClose,
                    screenState = state,
                    callbacks = binding.callbacks,
                    layout = layout
                )
            } else {
                DocumentSearchResults(
                    binding = binding,
                    uiState = uiState,
                    selectedIds = selectedIds,
                    layout = layout,
                    presentation = DocumentsListPresentation(
                        card = if (surface == DocumentsSearchSurface.Favorites) {
                            DocumentCardPresentation.FavoritesList
                        } else {
                            DocumentCardPresentation.Standard
                        }
                    )
                )
            }
        }
    }
}

/** Results of the query the view model already applies; a blank query shows nothing. */
@Composable
private fun DocumentSearchResults(
    binding: DocumentsScreenBinding,
    uiState: DocumentsUiState,
    selectedIds: Set<Long>,
    layout: DocumentsListLayout,
    presentation: DocumentsListPresentation
) {
    val success = uiState as? DocumentsUiState.Success
    // Loading and error keep the overlay quiet rather than flashing a "no results" state.
    if (success == null && uiState !is DocumentsUiState.Empty) return
    val remindersByDocumentId = remember(success?.allReminders) {
        success?.allReminders.orEmpty().associateBy { it.documentId }
    }
    val resultsListState = rememberLazyListState()
    DocumentsListSection(
        data = success?.let { DocumentListData(it.documents, it.listItems) } ?: DocumentListData.Empty,
        selectedIds = selectedIds,
        filters = binding.filters,
        layout = layout.copy(listState = resultsListState),
        callbacks = binding.callbacks,
        remindersByDocumentId = remindersByDocumentId,
        presentation = presentation,
        modifier = Modifier.fillMaxSize()
    )
}
