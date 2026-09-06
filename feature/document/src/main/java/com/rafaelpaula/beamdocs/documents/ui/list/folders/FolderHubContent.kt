package com.rafaelpaula.beamdocs.documents.ui.list.folders

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.FocusManager
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.CreateFolderBottomSheet
import com.rafaelpaula.beamdocs.documents.ui.list.folders.content.folderHubSections
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

@Composable
internal fun FolderHubContent(
    data: FolderHubData,
    search: FolderHubSearchInput,
    filters: FolderHubFilterInput,
    actions: FolderHubActions
) {
    val state = rememberFolderHubContentState(data = data, search = search, filters = filters)
    val interaction = state.interaction
    val searchFocusManager = LocalFocusManager.current
    BackHandler(enabled = interaction.searchFieldFocused.value) {
        searchFocusManager.clearFocus()
    }
    BackHandler(
        enabled = !interaction.searchFieldFocused.value &&
            (state.query.isNotBlank() || interaction.searchExpanded.value)
    ) {
        actions.onSearchQueryChange("")
        interaction.searchExpanded.value = false
    }
    FolderHubHostEffects(state = state, search = search, actions = actions)
    BeamAdaptiveContent { layout ->
        val rootListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
        val searchListState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
        val listState = if (state.isSearchActive) searchListState else rootListState
        FolderHubScrollEffects(
            state = state,
            search = search,
            listState = listState,
            focusManager = searchFocusManager,
            onSearchQueryChange = actions.onSearchQueryChange
        )
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = layout.screenPaddingHorizontal,
                        top = BeamUi.space16,
                        end = layout.screenPaddingHorizontal
                    )
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(bottom = BeamUi.topLevelBottomShellListPadding)
                ) {
                    folderHubSections(
                        state = state,
                        search = search,
                        filters = filters,
                        actions = actions
                    )
                }
            }
        }
    }

    if (interaction.showCreateFolderSheet.value) {
        CreateFolderBottomSheet(
            onDismiss = { interaction.showCreateFolderSheet.value = false },
            onConfirm = { folderName ->
                actions.onCreateFolder(folderName)
                interaction.showCreateFolderSheet.value = false
            }
        )
    }
}

/**
 * What the hub reports to its host, plus the selection it has to give up: a
 * selected or swiped-open folder that leaves the visible set stops being either.
 */
@Composable
private fun FolderHubHostEffects(
    state: FolderHubContentState,
    search: FolderHubSearchInput,
    actions: FolderHubActions
) {
    val interaction = state.interaction
    LaunchedEffect(state.isRootWithoutCustomFolders) {
        actions.onRootWithoutCustomFoldersVisibleChanged(state.isRootWithoutCustomFolders)
    }
    LaunchedEffect(state.isFilterActionAvailable) {
        actions.onFilterActionAvailableChanged(state.isFilterActionAvailable)
    }
    LaunchedEffect(search.openRequestVersion) {
        if (search.openRequestVersion > 0) {
            interaction.searchExpanded.value = true
            interaction.searchFieldFocused.value = true
        }
    }
    LaunchedEffect(state.isSearchActive, state.selectableFolderIds) {
        interaction.selectedFolderIds.value =
            interaction.selectedFolderIds.value.intersect(state.selectableFolderIds)
        val openSwipeFolderId = interaction.openSwipeFolderId.value
        if (openSwipeFolderId != null && openSwipeFolderId !in state.selectableFolderIds) {
            interaction.openSwipeFolderId.value = null
        }
        if (state.isSearchActive) {
            interaction.selectedFolderIds.value = emptySet()
            interaction.openSwipeFolderId.value = null
        }
    }
}

/**
 * Scroll behaviour of the hub list. A folder created from search is only scrolled
 * to once it actually appears in the visible items, which is why the effect polls
 * the latest list instead of trusting the emission that created it.
 */
@Composable
private fun FolderHubScrollEffects(
    state: FolderHubContentState,
    search: FolderHubSearchInput,
    listState: LazyListState,
    focusManager: FocusManager,
    onSearchQueryChange: (String) -> Unit
) {
    val interaction = state.interaction
    val latestVisibleFolderItems by rememberUpdatedState(state.visibleFolderItems)
    val latestListState by rememberUpdatedState(listState)
    val latestHasUtilityHeader by rememberUpdatedState(state.showFolderUtilityHeader)
    val latestUsePinnedSections by rememberUpdatedState(state.usePinnedSections)
    val hasRootShortcutRow = state.hasRootShortcutRow
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            interaction.openSwipeFolderId.value = null
        }
    }
    LaunchedEffect(search.tabReselectionVersion) {
        if (search.tabReselectionVersion > 0) {
            interaction.openSwipeFolderId.value = null
            listState.animateScrollToItem(0)
        }
    }
    LaunchedEffect(search.createdFolder?.version) {
        val created = search.createdFolder ?: return@LaunchedEffect
        focusManager.clearFocus()
        onSearchQueryChange("")
        interaction.searchExpanded.value = false
        withTimeoutOrNull<Unit>(FolderCreateFromSearchTimeoutMillis) {
            var currentIndex = latestVisibleFolderItems.indexOfFirst { item ->
                item.folder?.id == created.folder.id
            }
            while (currentIndex < 0) {
                delay(FolderCreateFromSearchPollMillis)
                currentIndex = latestVisibleFolderItems.indexOfFirst { item ->
                    item.folder?.id == created.folder.id
                }
            }
        } ?: return@LaunchedEffect
        latestListState.animateScrollToItem(
            index = folderRootListIndexForFolder(
                folderId = created.folder.id,
                visibleItems = latestVisibleFolderItems,
                hasShortcutRow = hasRootShortcutRow,
                hasUtilityHeader = latestHasUtilityHeader,
                usePinnedSections = latestUsePinnedSections
            )
        )
        interaction.highlightedFolderId.value = created.folder.id
        delay(FolderCreatedHighlightMillis)
        if (interaction.highlightedFolderId.value == created.folder.id) {
            interaction.highlightedFolderId.value = null
        }
    }
}

internal fun isFoldersRootWithoutCustomFoldersVisible(
    isLoading: Boolean,
    isSearchActive: Boolean,
    activeQuickFilter: QuickFilter?,
    showFilters: Set<FolderHubShowFilter>,
    customFolderCount: Int
): Boolean =
    !isLoading &&
        !isSearchActive &&
        activeQuickFilter == null &&
        showFilters.isEmpty() &&
        customFolderCount == 0

internal fun folderRootListIndexForFolder(
    folderId: Long,
    visibleItems: List<FolderHubItemUiModel>,
    hasShortcutRow: Boolean,
    hasUtilityHeader: Boolean,
    usePinnedSections: Boolean
): Int {
    // Fixed items before the folder rows: shortcuts (conditional), the always-emitted
    // selection bar, and the utility header (conditional).
    val contentStartIndex = (if (hasShortcutRow) 1 else 0) +
        1 +
        (if (hasUtilityHeader) 1 else 0)
    val sections = splitPinnedFolderSections(visibleItems)
    if (!usePinnedSections || !sections.hasBothGroups) {
        val folderIndex = visibleItems.indexOfFirst { it.folder?.id == folderId }.coerceAtLeast(0)
        return contentStartIndex + folderIndex
    }

    val pinnedItems = sections.pinnedItems
    val regularItems = sections.regularItems
    val pinnedIndex = pinnedItems.indexOfFirst { it.folder?.id == folderId }
    if (pinnedIndex >= 0) {
        return contentStartIndex + 1 + pinnedIndex
    }

    val regularIndex = regularItems.indexOfFirst { it.folder?.id == folderId }.coerceAtLeast(0)
    val pinnedHeader = if (pinnedItems.isNotEmpty()) 1 else 0
    val otherHeader = if (pinnedItems.isNotEmpty() && regularItems.isNotEmpty()) 1 else 0
    return contentStartIndex + pinnedHeader + pinnedItems.size + otherHeader + regularIndex
}

private const val FolderCreateFromSearchTimeoutMillis = 1_500L
private const val FolderCreateFromSearchPollMillis = 50L
private const val FolderCreatedHighlightMillis = 1_200L
