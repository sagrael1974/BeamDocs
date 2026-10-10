package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

/**
 * All user actions from DocumentsScreen funneled through a single sealed class.
 * Screen emits actions → Route handles them.
 */
sealed class DocumentsAction {
    data object AddClick : DocumentsAction()
    data object ScanClick : DocumentsAction()
    data object ImportPdfClick : DocumentsAction()
    data class DocumentClick(val document: DocumentUiModel) : DocumentsAction()
    data object ViewAllRemindersClick : DocumentsAction()
    data object ViewAllDocumentsClick : DocumentsAction()
    data class OpenDocumentListFilter(val filter: DocumentListFilter) : DocumentsAction()
    /** [thumbnailUri] stands in for the page while Detail opens, as on a row tap. */
    data class AddReminderClick(val id: Long, val thumbnailUri: String?) : DocumentsAction()
    data class DeleteClick(val id: Long) : DocumentsAction()
    data object SettingsClick : DocumentsAction()
    data object RetryClick : DocumentsAction()
    data class ShareClick(val document: DocumentUiModel) : DocumentsAction()
    data class ToggleFavorite(val id: Long, val isFavorite: Boolean) : DocumentsAction()
    data object SortClick : DocumentsAction()
    data class ChangeSortOrder(val order: SortOrder) : DocumentsAction()
    data class SearchQueryChanged(val query: String) : DocumentsAction()
    data class SetQuickFilter(val filter: QuickFilter?) : DocumentsAction()
    data class DeleteReminder(val reminderId: String) : DocumentsAction()
    /** Asks for the confirmation; [DeleteReminder] is what the answered dialog sends. */
    data class DeleteReminderClick(val reminder: DocumentReminderUiModel) : DocumentsAction()
    
    // Selection & Folders
    data class ToggleSelection(val id: Long) : DocumentsAction()
    data object ClearSelection : DocumentsAction()
    data object BulkMoveOpened : DocumentsAction()
    data class SingleMoveOpened(val documentId: Long) : DocumentsAction()
    data class MoveToFolder(val folderId: Long?) : DocumentsAction()
    data class CreateAndMoveToFolder(val name: String) : DocumentsAction()
    data class MoveDocumentToFolder(val documentId: Long, val folderId: Long?) : DocumentsAction()
    data class CreateAndMoveDocumentToFolder(val documentId: Long, val name: String) : DocumentsAction()
    data object DeleteSelected : DocumentsAction()
    data object ShareSelected : DocumentsAction()
    data class SetFilter(val filter: com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter) : DocumentsAction()
    data class SetCategoryFilter(val category: String?) : DocumentsAction()
    
    // Folder Management
    data class RequestDeleteFolder(val folder: com.rafaelpaula.beamdocs.documents.domain.model.FolderItem) : DocumentsAction()
    data class ConfirmDeleteFolder(val folderId: Long) : DocumentsAction()
    data class RenameFolder(val folderId: Long, val newName: String) : DocumentsAction()
    data class SetFolderPinned(val folderId: Long, val pinned: Boolean) : DocumentsAction()
    data class CreateFolder(val name: String) : DocumentsAction()
    data class CreateFolderFromSearch(val query: String) : DocumentsAction()
    data class ConfirmDelete(val ids: List<Long>) : DocumentsAction()

    // Signature
    /** [thumbnailUri] is set only when the page signing opens on is the one it pictures. */
    data class SignNow(val id: Long, val thumbnailUri: String?) : DocumentsAction()
}
