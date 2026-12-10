package com.rafaelpaula.beamdocs.documents.ui.list.folders.content

import androidx.compose.foundation.lazy.LazyListScope
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubActions
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubContentState
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchInput

/** The hub's search results as the search overlay lists them: selection bar, then results. */
internal fun LazyListScope.folderHubSearchSections(
    state: FolderHubContentState,
    search: FolderHubSearchInput,
    actions: FolderHubActions
) {
    folderHubSelectionBar(state, actions)
    folderHubSearchResultSection(state, search, actions)
}

private fun LazyListScope.folderHubSelectionBar(
    state: FolderHubContentState,
    actions: FolderHubActions
) {
    val interaction = state.interaction
    folderSelectionBarSection(
        visible = interaction.isSelectionMode,
        selectedCount = interaction.selectedFolderIds.value.size,
        totalCount = state.selectableFolderIds.size,
        selectedSingleFolder = interaction.selectedFolderIds.value.singleOrNull()
            ?.let { selectedId -> state.visibleFolderItems.firstOrNull { it.folder?.id == selectedId } }
            ?.folder,
        onSelectAll = { interaction.selectedFolderIds.value = state.selectableFolderIds },
        onClearSelection = { interaction.selectedFolderIds.value = emptySet() },
        onOptionsClick = { folder ->
            interaction.selectedFolderIds.value = emptySet()
            actions.onFolderOptionsClick(folder)
        }
    )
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
        selectedFolderIds = interaction.selectedFolderIds.value,
        isSelectionMode = interaction.isSelectionMode,
        openSwipeFolderId = interaction.openSwipeFolderId.value,
        onSwipeFolderChange = { folderId -> interaction.openSwipeFolderId.value = folderId },
        onFolderClick = actions.onFolderClick,
        onFolderOptionsClick = actions.onFolderOptionsClick,
        onFolderSelectionChange = interaction::toggleFolderSelection,
        onDocumentPressStart = actions.onDocumentPressStart,
        onDocumentAction = actions.onDocumentAction,
        thumbnails = actions.thumbnails,
        highlightedFolderId = interaction.highlightedFolderId.value,
        createFolderName = search.uiState.createFolderName,
        onCreateFolderFromSearch = actions.onCreateFolderFromSearch,
        showGlobalEmpty = state.showSearchGlobalEmpty
    )
}
