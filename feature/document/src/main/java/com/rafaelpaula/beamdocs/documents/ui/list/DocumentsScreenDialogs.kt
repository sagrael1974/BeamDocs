package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.documents.ui.list.components.MoveToFolderDialog
import com.rafaelpaula.beamdocs.documents.ui.list.components.SortDialog
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubFilterSheet

/** Move-to-folder dialog for both the single-document and the bulk selection request. */
@Composable
internal fun MoveToFolderHost(
    binding: DocumentsScreenBinding,
    state: DocumentsScreenState,
    documents: List<DocumentUiModel>,
    selectedIds: Set<Long>
) {
    val activeMoveRequest = state.moveRequest ?: return
    val selection = activeMoveRequest.resolveDialogSelection(
        documents = documents,
        selectedIds = selectedIds
    )
    val onAction = binding.callbacks.onAction
    MoveToFolderDialog(
        folders = binding.folders,
        selectedFolderId = selection.folderId,
        showSelectedFolderCheck = selection.isKnown,
        onMove = { folderId ->
            when (activeMoveRequest) {
                MoveRequest.Bulk -> onAction(DocumentsAction.MoveToFolder(folderId))
                is MoveRequest.Single -> onAction(
                    DocumentsAction.MoveDocumentToFolder(activeMoveRequest.documentId, folderId)
                )
            }
            state.moveRequest = null
        },
        onCreateAndMove = { name ->
            when (activeMoveRequest) {
                MoveRequest.Bulk -> onAction(DocumentsAction.CreateAndMoveToFolder(name))
                is MoveRequest.Single -> onAction(
                    DocumentsAction.CreateAndMoveDocumentToFolder(activeMoveRequest.documentId, name)
                )
            }
            state.moveRequest = null
        },
        onDismiss = { state.moveRequest = null }
    )
}

/** Sort dialog and folder sort/filter sheet, both triggered from the top bar. */
@Composable
internal fun DocumentsScreenDialogs(
    binding: DocumentsScreenBinding,
    state: DocumentsScreenState
) {
    if (state.showSortDialog) {
        SortDialog(
            currentOrder = binding.sortOrder,
            onOrderSelected = {
                binding.callbacks.onAction(DocumentsAction.ChangeSortOrder(it))
                state.showSortDialog = false
            },
            onDismiss = { state.showSortDialog = false }
        )
    }

    if (state.showFolderFilterSheet) {
        FolderHubFilterSheet(
            sort = state.folderSort,
            showFilters = state.folderShowFilters,
            onSortChange = state::selectFolderSort,
            onShowFilterChange = state::toggleFolderShowFilter,
            onDismiss = { state.showFolderFilterSheet = false }
        )
    }
}
