package com.rafaelpaula.beamdocs.documents.ui.list

/**
 * All user actions from DocumentsScreen funneled through a single sealed class.
 * Screen emits actions → Route handles them.
 */
sealed class DocumentsAction {
    data object ScanClick : DocumentsAction()
    data class DocumentClick(val id: Long) : DocumentsAction()
    data class DeleteClick(val id: Long) : DocumentsAction()
    data object SettingsClick : DocumentsAction()
    data object RetryClick : DocumentsAction()
    data class ShareClick(val document: DocumentUiModel) : DocumentsAction()
    data class ConfirmRename(val name: String, val uri: android.net.Uri, val pageCount: Int) : DocumentsAction()
    data object CancelScan : DocumentsAction()
    data object SortClick : DocumentsAction()
    data class ChangeSortOrder(val order: SortOrder) : DocumentsAction()
    data class SearchQueryChanged(val query: String) : DocumentsAction()
    
    // Selection & Folders
    data class ToggleSelection(val id: Long) : DocumentsAction()
    data object ClearSelection : DocumentsAction()
    data class MoveToFolder(val folderId: Long?) : DocumentsAction()
    data class CreateAndMoveToFolder(val name: String) : DocumentsAction()
    data object DeleteSelected : DocumentsAction()
    data class SetFilter(val filter: com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter) : DocumentsAction()
    data class SetCategoryFilter(val category: String?) : DocumentsAction()
    
    // Folder Management
    data class RequestDeleteFolder(val folder: com.rafaelpaula.beamdocs.documents.domain.model.FolderItem) : DocumentsAction()
    data class ConfirmDeleteFolder(val folderId: Long) : DocumentsAction()
    data class RenameFolder(val folderId: Long, val newName: String) : DocumentsAction()
}
