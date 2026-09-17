package com.rafaelpaula.beamdocs.documents.ui.list.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListLayout
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsScreenBinding
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsScreenState
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsUiState
import com.rafaelpaula.beamdocs.documents.ui.list.FolderHubSearchBinding
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubActions
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubContent
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubData
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubFilterInput
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchInput
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchResults
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

/** What the folder hub renders; empty and loaded folder roots differ only in this payload. */
@Stable
internal data class FoldersRootData(
    val documents: List<DocumentUiModel>,
    val folders: List<FolderItem>,
    val reminders: List<DocumentReminderUiModel>,
    val isLoading: Boolean,
    val activeQuickFilter: QuickFilter?
)

/** The folder hub payload for [uiState]; anything but a loaded list maps to an empty library. */
internal fun DocumentsScreenBinding.foldersRootData(uiState: DocumentsUiState): FoldersRootData {
    val success = uiState as? DocumentsUiState.Success
    return FoldersRootData(
        documents = success?.documents.orEmpty(),
        folders = folders,
        reminders = success?.allReminders.orEmpty(),
        isLoading = uiState is DocumentsUiState.Loading,
        activeQuickFilter = filters.quickFilter
    )
}

/**
 * Folders root: the folder hub, wired to the screen-owned sort/filter state. The root never
 * shows search results itself; they live in the search overlay, so the hub gets a blank query.
 */
@Composable
internal fun FoldersRootContent(
    data: FoldersRootData,
    search: FolderHubSearchBinding,
    onSearchClose: () -> Unit,
    screenState: DocumentsScreenState,
    callbacks: DocumentsListCallbacks,
    onRootWithoutCustomFoldersVisibleChanged: (Boolean) -> Unit,
    bottomContentPadding: Dp
) {
    FolderHubContent(
        bottomContentPadding = bottomContentPadding,
        data = data.toHubData(),
        search = search.toHubInput(query = ""),
        filters = data.toFilterInput(screenState),
        actions = folderHubActionsOf(
            screenState = screenState,
            callbacks = callbacks,
            onSearchClose = onSearchClose,
            onRootWithoutCustomFoldersVisibleChanged = onRootWithoutCustomFoldersVisibleChanged
        )
    )
}

/** Folder search results inside the search overlay, from the same hub state and actions. */
@Composable
internal fun FoldersSearchResultsContent(
    data: FoldersRootData,
    search: FolderHubSearchBinding,
    onSearchClose: () -> Unit,
    screenState: DocumentsScreenState,
    callbacks: DocumentsListCallbacks,
    layout: DocumentsListLayout
) {
    FolderHubSearchResults(
        data = data.toHubData(),
        search = search.toHubInput(query = search.query),
        filters = data.toFilterInput(screenState),
        // The overlay is not the root: it reports nothing about the root's empty state.
        actions = folderHubActionsOf(
            screenState = screenState,
            callbacks = callbacks,
            onSearchClose = onSearchClose,
            onRootWithoutCustomFoldersVisibleChanged = {}
        ),
        horizontalPadding = layout.horizontalContentPadding,
        bottomContentPadding = layout.bottomContentPadding
    )
}

private fun FoldersRootData.toHubData(): FolderHubData =
    FolderHubData(
        documents = documents,
        folders = folders,
        reminders = reminders,
        isLoading = isLoading
    )

private fun FoldersRootData.toFilterInput(screenState: DocumentsScreenState): FolderHubFilterInput =
    FolderHubFilterInput(
        activeQuickFilter = activeQuickFilter,
        sort = screenState.folderSort,
        showFilters = screenState.folderShowFilters
    )

private fun FolderHubSearchBinding.toHubInput(query: String): FolderHubSearchInput =
    FolderHubSearchInput(
        query = query,
        uiState = uiState,
        isActive = false,
        createdFolder = createdFromSearch,
        tabReselectionVersion = tabReselectionVersion
    )

private fun folderHubActionsOf(
    screenState: DocumentsScreenState,
    callbacks: DocumentsListCallbacks,
    onSearchClose: () -> Unit,
    onRootWithoutCustomFoldersVisibleChanged: (Boolean) -> Unit
): FolderHubActions =
    FolderHubActions(
        onResetFolderFilters = screenState::resetFolderShowFilters,
        onFilterActionAvailableChanged = { screenState.folderFilterActionAvailable = it },
        onSearchClose = onSearchClose,
        onQuickFilterSelected = { callbacks.onAction(DocumentsAction.SetQuickFilter(it)) },
        onDocumentListFilterSelected = {
            callbacks.onAction(DocumentsAction.OpenDocumentListFilter(it))
        },
        onViewAllRemindersClick = { callbacks.onAction(DocumentsAction.ViewAllRemindersClick) },
        onDocumentPressStart = callbacks.onDocumentPressStart,
        onDocumentAction = callbacks.onAction,
        thumbnails = callbacks.thumbnails,
        onFolderClick = {
            callbacks.onAction(DocumentsAction.SetFilter(FolderFilter.Folder(it.id, it.name)))
        },
        onFolderOptionsClick = { callbacks.onAction(DocumentsAction.RequestDeleteFolder(it)) },
        onCreateFolder = { callbacks.onAction(DocumentsAction.CreateFolder(it)) },
        onCreateFolderFromSearch = {
            callbacks.onAction(DocumentsAction.CreateFolderFromSearch(it))
        },
        onRootWithoutCustomFoldersVisibleChanged = onRootWithoutCustomFoldersVisibleChanged
    )
