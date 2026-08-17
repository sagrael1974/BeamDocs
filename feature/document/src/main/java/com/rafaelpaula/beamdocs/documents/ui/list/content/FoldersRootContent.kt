package com.rafaelpaula.beamdocs.documents.ui.list.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsScreenState
import com.rafaelpaula.beamdocs.documents.ui.list.FolderHubSearchBinding
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubContent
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

/** Folders root: the folder hub, wired to the screen-owned sort/filter state. */
@Composable
internal fun FoldersRootContent(
    data: FoldersRootData,
    search: FolderHubSearchBinding,
    screenState: DocumentsScreenState,
    callbacks: DocumentsListCallbacks,
    onRootWithoutCustomFoldersVisibleChanged: (Boolean) -> Unit
) {
    FolderHubContent(
        documents = data.documents,
        folders = data.folders,
        reminders = data.reminders,
        isLoading = data.isLoading,
        searchQuery = search.query,
        searchUiState = search.uiState,
        folderCreatedFromSearch = search.createdFromSearch,
        tabReselectionVersion = search.tabReselectionVersion,
        searchOpenRequestVersion = screenState.folderSearchOpenRequestVersion,
        searchActive = false,
        activeQuickFilter = data.activeQuickFilter,
        folderSort = screenState.folderSort,
        folderShowFilters = screenState.folderShowFilters,
        onResetFolderFilters = screenState::resetFolderShowFilters,
        onFilterActionAvailableChanged = { screenState.folderFilterActionAvailable = it },
        onSearchQueryChange = search.onQueryChange,
        onQuickFilterSelected = { callbacks.onAction(DocumentsAction.SetQuickFilter(it)) },
        onDocumentListFilterSelected = { callbacks.onAction(DocumentsAction.OpenDocumentListFilter(it)) },
        onViewAllRemindersClick = { callbacks.onAction(DocumentsAction.ViewAllRemindersClick) },
        onDocumentPressStart = callbacks.onDocumentPressStart,
        onDocumentAction = callbacks.onAction,
        onRequestThumbnail = callbacks.onRequestThumbnail,
        onFolderClick = {
            callbacks.onAction(DocumentsAction.SetFilter(FolderFilter.Folder(it.id, it.name)))
        },
        onFolderOptionsClick = { callbacks.onAction(DocumentsAction.RequestDeleteFolder(it)) },
        onCreateFolder = { callbacks.onAction(DocumentsAction.CreateFolder(it)) },
        onCreateFolderFromSearch = { callbacks.onAction(DocumentsAction.CreateFolderFromSearch(it)) },
        onRootWithoutCustomFoldersVisibleChanged = onRootWithoutCustomFoldersVisibleChanged
    )
}
