package com.rafaelpaula.beamdocs.documents.ui.list.folders

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

/**
 * Interaction state of the folder hub.
 *
 * The holder keeps the `MutableState` references rather than their values, so
 * every field keeps the `remember` key it had while it lived in the composable.
 */
@Stable
internal class FolderHubInteractionState(
    val showCreateFolderSheet: MutableState<Boolean>,
    val selectedFolderIds: MutableState<Set<Long>>,
    val openSwipeFolderId: MutableState<Long?>,
    val searchExpanded: MutableState<Boolean>,
    val searchFieldFocused: MutableState<Boolean>,
    val highlightedFolderId: MutableState<Long?>
) {
    /** Folder selection is entered by selecting, and left by clearing it. */
    val isSelectionMode: Boolean
        get() = selectedFolderIds.value.isNotEmpty()

    /** Closing search clears the query and collapses the field; Back and the close arrow share it. */
    fun closeSearch(onSearchQueryChange: (String) -> Unit) {
        onSearchQueryChange("")
        searchExpanded.value = false
    }

    fun toggleFolderSelection(folderId: Long) {
        val current = selectedFolderIds.value
        selectedFolderIds.value = if (folderId in current) {
            current - folderId
        } else {
            current + folderId
        }
    }
}

@Composable
private fun rememberFolderHubInteractionState(): FolderHubInteractionState {
    val showCreateFolderSheet = remember { mutableStateOf(false) }
    val selectedFolderIds = remember { mutableStateOf(emptySet<Long>()) }
    val openSwipeFolderId = remember { mutableStateOf<Long?>(null) }
    val searchExpanded = remember { mutableStateOf(false) }
    val searchFieldFocused = remember { mutableStateOf(false) }
    val highlightedFolderId = remember { mutableStateOf<Long?>(null) }
    return remember {
        FolderHubInteractionState(
            showCreateFolderSheet = showCreateFolderSheet,
            selectedFolderIds = selectedFolderIds,
            openSwipeFolderId = openSwipeFolderId,
            searchExpanded = searchExpanded,
            searchFieldFocused = searchFieldFocused,
            highlightedFolderId = highlightedFolderId
        )
    }
}

/** What the folder hub renders, once the inputs and the interaction state are combined. */
@Stable
internal data class FolderHubContentState(
    val interaction: FolderHubInteractionState,
    val query: String,
    val isSearchActive: Boolean,
    val isLoading: Boolean,
    val shortcutItems: List<FolderHubShortcutItem>,
    val hasRootShortcutRow: Boolean,
    val visibleFolderItems: List<FolderHubItemUiModel>,
    val visibleDocumentItems: List<DocumentUiModel>,
    val visibleDocumentListItems: List<DocumentListItem>,
    val remindersByDocumentId: Map<Long, DocumentReminderUiModel>,
    val selectableFolderIds: Set<Long>,
    val showSearchGlobalEmpty: Boolean,
    val showFolderUtilityHeader: Boolean,
    val isFilterActionAvailable: Boolean,
    val isRootWithoutCustomFolders: Boolean,
    val hasAnyDocuments: Boolean,
    val usePinnedSections: Boolean
)

/**
 * Derives what the hub shows from its inputs. Every `remember` key is the one
 * the value carried inside `FolderHubContent`; the search-active rule (`isActive`
 * or a non-blank query) is the switch the whole derivation hangs on.
 */
@Composable
internal fun rememberFolderHubContentState(
    data: FolderHubData,
    search: FolderHubSearchInput,
    filters: FolderHubFilterInput
): FolderHubContentState {
    val interaction = rememberFolderHubInteractionState()
    val unfiledName = stringResource(R.string.folders_unfiled_title)
    val hub = remember(data.documents, data.folders, data.reminders, unfiledName) {
        FolderHubUiMapper.map(
            documents = data.documents,
            folders = data.folders,
            reminders = data.reminders,
            unfiledName = unfiledName
        )
    }
    val customItems = remember(hub.items) {
        hub.items.filter { it.kind == FolderHubItemKind.CUSTOM_FOLDER }
    }
    val remindersByDocumentId = remember(data.reminders) {
        data.reminders.associateBy { it.documentId }
    }
    val savedReminderCount = remember(data.reminders) { data.reminders.size }
    val query = search.query.trim()
    val isSearchActive = search.isActive || query.isNotBlank()
    val shortcuts = rememberFolderHubShortcuts(
        unfiledDocumentCount = hub.summary.unfiledDocuments,
        savedReminderCount = savedReminderCount,
        isSearchActive = isSearchActive
    )
    val visibleFolderItems = rememberVisibleFolderItems(
        hubItems = hub.items,
        customItems = customItems,
        filters = filters,
        folderResults = search.uiState.folderResults,
        query = query,
        isSearchActive = isSearchActive
    )
    val visibleDocumentItems = if (isSearchActive) search.uiState.documentResults else emptyList()
    val visibleDocumentListItems = if (isSearchActive) search.uiState.documentResultItems else emptyList()
    val selectableFolderIds = remember(visibleFolderItems) {
        visibleFolderItems.mapNotNull { it.folder?.id }.toSet()
    }
    return FolderHubContentState(
        interaction = interaction,
        query = query,
        isSearchActive = isSearchActive,
        isLoading = data.isLoading,
        shortcutItems = shortcuts.items,
        hasRootShortcutRow = shortcuts.hasRootRow,
        visibleFolderItems = visibleFolderItems,
        visibleDocumentItems = visibleDocumentItems,
        visibleDocumentListItems = visibleDocumentListItems,
        remindersByDocumentId = remindersByDocumentId,
        selectableFolderIds = selectableFolderIds,
        showSearchGlobalEmpty = isSearchActive &&
            search.uiState.documentSearchStatus == DocumentSearchStatus.Completed &&
            visibleFolderItems.isEmpty() &&
            visibleDocumentItems.isEmpty(),
        showFolderUtilityHeader = shouldShowFolderRootUtilityHeader(
            isSearchActive = isSearchActive,
            searchExpanded = interaction.searchExpanded.value,
            activeQuickFilter = filters.activeQuickFilter,
            showFilters = filters.showFilters,
            customFolderCount = customItems.size,
            query = query
        ),
        isFilterActionAvailable = shouldShowFolderFilterAction(
            isSearchActive = isSearchActive,
            searchExpanded = interaction.searchExpanded.value,
            activeQuickFilter = filters.activeQuickFilter,
            showFilters = filters.showFilters,
            customFolderCount = customItems.size,
            query = query
        ),
        isRootWithoutCustomFolders = isFoldersRootWithoutCustomFoldersVisible(
            isLoading = data.isLoading,
            isSearchActive = isSearchActive,
            activeQuickFilter = filters.activeQuickFilter,
            showFilters = filters.showFilters,
            customFolderCount = customItems.size
        ),
        hasAnyDocuments = hub.summary.totalDocuments > 0,
        usePinnedSections = shouldUsePinnedFolderSections(
            isSearchActive = isSearchActive,
            activeQuickFilter = filters.activeQuickFilter,
            showFilters = filters.showFilters,
            items = visibleFolderItems
        )
    )
}

/** Shortcut pills of the folders root, and whether the root shows a shortcut row at all. */
private data class FolderHubShortcuts(
    val items: List<FolderHubShortcutItem>,
    val hasRootRow: Boolean
)

@Composable
private fun rememberFolderHubShortcuts(
    unfiledDocumentCount: Int,
    savedReminderCount: Int,
    isSearchActive: Boolean
): FolderHubShortcuts {
    val items = remember(unfiledDocumentCount, savedReminderCount, isSearchActive) {
        folderHubShortcutItems(
            unfiledDocumentCount = unfiledDocumentCount,
            reminderCount = savedReminderCount,
            isSearchActive = isSearchActive
        )
    }
    // The root row keeps its own derivation: search hides the pills, but the row is
    // still what the scroll-to-folder index counts.
    val hasRootRow = remember(unfiledDocumentCount, savedReminderCount) {
        folderHubShortcutItems(
            unfiledDocumentCount = unfiledDocumentCount,
            reminderCount = savedReminderCount,
            isSearchActive = false
        ).isNotEmpty()
    }
    return FolderHubShortcuts(items = items, hasRootRow = hasRootRow)
}

/**
 * The folder rows the hub shows: search results resolve back to mapped items,
 * everything else is the filtered and sorted root.
 */
@Composable
private fun rememberVisibleFolderItems(
    hubItems: List<FolderHubItemUiModel>,
    customItems: List<FolderHubItemUiModel>,
    filters: FolderHubFilterInput,
    folderResults: List<FolderItem>,
    query: String,
    isSearchActive: Boolean
): List<FolderHubItemUiModel> {
    val baseItems = remember(
        hubItems,
        customItems,
        filters.activeQuickFilter,
        filters.showFilters,
        isSearchActive
    ) {
        if (isSearchActive) {
            customItems
        } else {
            when (filters.activeQuickFilter) {
                QuickFilter.Unfiled -> hubItems.filter { it.kind == FolderHubItemKind.SYSTEM_UNFILED }
                else -> customFolderItemsForMode(
                    customItems = customItems,
                    showFilters = filters.showFilters,
                    isSearchActive = false
                )
            }
        }
    }
    val customItemsById = remember(customItems) {
        customItems.mapNotNull { item -> item.folder?.id?.let { it to item } }.toMap()
    }
    return remember(
        baseItems,
        customItemsById,
        folderResults,
        query,
        filters.sort,
        filters.activeQuickFilter,
        isSearchActive
    ) {
        if (isSearchActive && query.isNotBlank()) {
            folderResults.mapNotNull { folder -> customItemsById[folder.id] }
        } else {
            val filtered = if (query.isBlank()) {
                baseItems
            } else {
                baseItems.filter { item -> item.name.contains(query, ignoreCase = true) }
            }
            if (filters.activeQuickFilter == QuickFilter.Unfiled && query.isBlank()) {
                filtered
            } else {
                sortFolderCards(filtered, filters.sort)
            }
        }
    }
}

internal fun shouldUsePinnedFolderSections(
    isSearchActive: Boolean,
    activeQuickFilter: QuickFilter?,
    showFilters: Set<FolderHubShowFilter>,
    items: List<FolderHubItemUiModel>
): Boolean =
    !isSearchActive &&
        activeQuickFilter == null &&
        showFilters.isEmpty() &&
        splitPinnedFolderSections(items).hasBothGroups
