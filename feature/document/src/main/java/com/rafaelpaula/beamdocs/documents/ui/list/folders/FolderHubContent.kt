package com.rafaelpaula.beamdocs.documents.ui.list.folders

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.CreateFolderBottomSheet
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubGridActions
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.folderHubGrid
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The `Foldery` hub (S3-B3b): one grid of folder tiles in the order of [folderHubGridEntries].
 * A tile opens its folder; its options button and accessibility action open the folder options
 * (the one chain behind [FolderHubActions.onFolderOptionsClick]). The hub has no selection and
 * no swipe; Search keeps both in its own list ([FolderHubSearchResults]).
 */
@Composable
internal fun FolderHubContent(
    data: FolderHubData,
    search: FolderHubSearchInput,
    filters: FolderHubFilterInput,
    actions: FolderHubActions,
    bottomContentPadding: Dp
) {
    val state = rememberFolderHubContentState(data = data, search = search, filters = filters)
    val interaction = state.interaction
    val searchFocusManager = LocalFocusManager.current
    LaunchedEffect(state.isFilterActionAvailable) {
        actions.onFilterActionAvailableChanged(state.isFilterActionAvailable)
    }
    val activeFilterCount = visibleActiveFolderFilterCount(filters.showFilters, state.isSearchActive)
    val entries = remember(
        state.visibleFolderItems,
        state.unfiledDocumentCount,
        activeFilterCount,
        state.customFolderCount,
        state.isLoading
    ) {
        folderHubGridEntries(
            folders = state.visibleFolderItems,
            unfiledDocumentCount = state.unfiledDocumentCount,
            activeFilterCount = activeFilterCount,
            customFolderCount = state.customFolderCount,
            isLoading = state.isLoading
        )
    }
    val gridActions = remember(actions, interaction) {
        FolderHubGridActions(
            onFolderClick = actions.onFolderClick,
            onFolderOptionsClick = actions.onFolderOptionsClick,
            onUnfiledClick = { actions.onDocumentListFilterSelected(DocumentListFilter.UNASSIGNED) },
            onCreateFolderClick = { interaction.showCreateFolderSheet.value = true },
            onResetFilters = actions.onResetFolderFilters
        )
    }
    BeamAdaptiveContent { layout ->
        val columns = folderHubGridColumns(layout.widthClass, LocalDensity.current.fontScale)
        val lines = remember(entries, columns) { folderHubGridLines(entries, columns) }
        val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
        FolderHubScrollEffects(
            state = state,
            search = search,
            grid = FolderHubGridSnapshot(entries, columns),
            listState = listState,
            focusManager = searchFocusManager,
            onSearchClose = actions.onSearchClose
        )
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = layout.screenPaddingHorizontal,
                    top = BeamUi.space16,
                    end = layout.screenPaddingHorizontal
                )
                .testTag(FolderHubTestTags.Grid),
            contentPadding = PaddingValues(bottom = bottomContentPadding)
        ) {
            folderHubGrid(
                lines = lines,
                columns = columns,
                highlightedFolderId = interaction.highlightedFolderId.value,
                centerEmpty = entries.singleOrNull() == FolderHubGridEntry.Empty,
                actions = gridActions
            )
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

/** The entries and the column count the grid renders right now. */
private data class FolderHubGridSnapshot(val entries: List<FolderHubGridEntry>, val columns: Int)

/**
 * Scroll behaviour of the hub. Tab reselect scrolls to the top. A folder created from Search is
 * scrolled to only once its tile is in the entries the grid renders, which is why the effect
 * polls the latest entries instead of trusting the emission that created it; then the tile is
 * outlined for 1.2 s (P3).
 */
@Composable
private fun FolderHubScrollEffects(
    state: FolderHubContentState,
    search: FolderHubSearchInput,
    grid: FolderHubGridSnapshot,
    listState: LazyListState,
    focusManager: FocusManager,
    onSearchClose: () -> Unit
) {
    val interaction = state.interaction
    val latestGrid by rememberUpdatedState(grid)
    val latestListState by rememberUpdatedState(listState)
    LaunchedEffect(search.tabReselectionVersion) {
        if (search.tabReselectionVersion > 0) {
            listState.animateScrollToItem(0)
        }
    }
    LaunchedEffect(search.createdFolder?.version) {
        val created = search.createdFolder ?: return@LaunchedEffect
        focusManager.clearFocus()
        onSearchClose()
        val target = withTimeoutOrNull(FolderCreateFromSearchTimeoutMillis) {
            var found = folderHubGridTarget(latestGrid.entries, latestGrid.columns, created.folder.id)
            while (found == null) {
                delay(FolderCreateFromSearchPollMillis)
                found = folderHubGridTarget(latestGrid.entries, latestGrid.columns, created.folder.id)
            }
            found
        } ?: return@LaunchedEffect
        latestListState.animateScrollToItem(index = target.itemIndex)
        interaction.highlightedFolderId.value = created.folder.id
        delay(FolderCreatedHighlightMillis)
        if (interaction.highlightedFolderId.value == created.folder.id) {
            interaction.highlightedFolderId.value = null
        }
    }
}

private const val FolderCreateFromSearchTimeoutMillis = 1_500L
private const val FolderCreateFromSearchPollMillis = 50L
private const val FolderCreatedHighlightMillis = 1_200L
