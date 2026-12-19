package com.rafaelpaula.beamdocs.documents.ui.list.folders.content

import androidx.compose.foundation.lazy.LazyListScope
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubActions
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubContentState
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchInput

/** The hub's search results as the search overlay lists them (no selection bar since Rafael D3, 2026-12-17). */
internal fun LazyListScope.folderHubSearchSections(
    state: FolderHubContentState,
    search: FolderHubSearchInput,
    actions: FolderHubActions
) {
    folderHubSearchResultSection(state, search, actions)
}

private fun LazyListScope.folderHubSearchResultSection(
    state: FolderHubContentState,
    search: FolderHubSearchInput,
    actions: FolderHubActions
) {
    val interaction = state.interaction
    searchResultRows(
        folderItems = state.visibleFolderItems,
        documentItems = state.visibleDocumentListItems,
        query = search.query,
        documentSearchStatus = search.uiState.documentSearchStatus,
        remindersByDocumentId = state.remindersByDocumentId,
        searchMatches = search.matches,
        onFolderClick = actions.onFolderClick,
        onFolderOptionsClick = actions.onFolderOptionsClick,
        onDocumentPressStart = actions.onDocumentPressStart,
        onDocumentAction = actions.onDocumentAction,
        thumbnails = actions.thumbnails,
        highlightedFolderId = interaction.highlightedFolderId.value,
        createFolderName = search.uiState.createFolderName,
        onCreateFolderFromSearch = actions.onCreateFolderFromSearch,
        showGlobalEmpty = state.showSearchGlobalEmpty
    )
}
