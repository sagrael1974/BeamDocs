package com.rafaelpaula.beamdocs.documents.ui.list.folders.content

import androidx.compose.foundation.lazy.LazyListScope
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubActions
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubContentState
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubFilterInput
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchInput
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubShortcutTarget
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.folderLoadingRows

/**
 * The folder hub list, top to bottom: shortcuts, selection bar, utility header
 * and then exactly one body — loading, search results, empty state or the folder
 * rows. `folderRootListIndexForFolder` mirrors this order when the hub scrolls
 * to a freshly created folder, so a new fixed section has to be added there too.
 */
internal fun LazyListScope.folderHubSections(
    state: FolderHubContentState,
    search: FolderHubSearchInput,
    filters: FolderHubFilterInput,
    actions: FolderHubActions
) {
    val interaction = state.interaction
    folderShortcutSection(
        shortcuts = state.shortcutItems,
        onShortcutClick = { target ->
            when (target) {
                is FolderHubShortcutTarget.DocumentList ->
                    actions.onDocumentListFilterSelected(target.filter)
                FolderHubShortcutTarget.Reminders ->
                    actions.onViewAllRemindersClick()
            }
        }
    )
    folderHubSelectionBar(state, actions)
    if (state.showFolderUtilityHeader) {
        folderUtilityHeaderSection(
            isSearchActive = state.isSearchActive,
            activeQuickFilter = filters.activeQuickFilter,
            showFilters = filters.showFilters,
            onResetFilters = actions.onResetFolderFilters,
            onCreateFolderClick = {
                interaction.showCreateFolderSheet.value = true
            }
        )
    }
    when {
        state.isLoading -> folderLoadingRows()
        state.isSearchActive -> folderHubSearchResultSection(state, search, actions)
        state.visibleFolderItems.isEmpty() -> folderEmptySection(
            isQueryBlank = state.query.isBlank(),
            hasAnyDocuments = state.hasAnyDocuments,
            searchQuery = search.query,
            createFolderName = search.uiState.createFolderName,
            onCreateFolderClick = { interaction.showCreateFolderSheet.value = true },
            onCreateFolderFromSearch = actions.onCreateFolderFromSearch
        )
        else -> folderHubRootSection(state, filters, actions)
    }
}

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

private fun LazyListScope.folderHubRootSection(
    state: FolderHubContentState,
    filters: FolderHubFilterInput,
    actions: FolderHubActions
) {
    val interaction = state.interaction
    folderRootRows(
        items = state.visibleFolderItems,
        usePinnedSections = state.usePinnedSections,
        selectedFolderIds = interaction.selectedFolderIds.value,
        isSelectionMode = interaction.isSelectionMode,
        openSwipeFolderId = interaction.openSwipeFolderId.value,
        onSwipeFolderChange = { folderId -> interaction.openSwipeFolderId.value = folderId },
        onFolderClick = actions.onFolderClick,
        onSystemUnfiledClick = { actions.onQuickFilterSelected(QuickFilter.Unfiled) },
        onFolderOptionsClick = actions.onFolderOptionsClick,
        onFolderSelectionChange = interaction::toggleFolderSelection,
        highlightedFolderId = interaction.highlightedFolderId.value
    )
}
