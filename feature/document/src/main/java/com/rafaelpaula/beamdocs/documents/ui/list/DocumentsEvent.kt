package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.annotation.StringRes
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem

sealed class DocumentsEvent {
    data class DocumentsDeleted(val count: Int) : DocumentsEvent()
    data class RequestDeleteConfirmation(val ids: List<Long>) : DocumentsEvent()
    /** [folderName] is null when documents are moved to unfiled (no folder). UI maps null to [R.string.unfiled_documents]. */
    data class DocumentsMoved(val count: Int, val folderName: String?, val folderId: Long?) : DocumentsEvent()
    data class FolderDeleted(val documentCount: Int) : DocumentsEvent()
    data class ShowFolderOptions(val folder: FolderItem, val count: Int) : DocumentsEvent()
    object FolderRenamed : DocumentsEvent()
    data class FolderPinnedChanged(val pinned: Boolean) : DocumentsEvent()
    data class FolderCreated(val folder: FolderItem) : DocumentsEvent()
    data class FolderCreatedFromSearch(val folder: FolderItem) : DocumentsEvent()
    /** [messageRes] is a string resource ID – no hardcoded strings in ViewModel. */
    data class Error(@StringRes val messageRes: Int) : DocumentsEvent()

    data class NavigateToSignDocument(val documentId: Long, val thumbnailUri: String?) : DocumentsEvent()

    /** Route handles building the actual share intent via ShareManager. */
    data class ShareSelectedDocuments(val documents: List<DocumentItem>) : DocumentsEvent()

    /** The single-document share of a list row, with the row's artifact path already resolved. */
    data class ShareDocument(val document: DocumentItem) : DocumentsEvent()
    data class FavoriteChanged(val isFavorite: Boolean) : DocumentsEvent()
    data object ReminderDeleted : DocumentsEvent()
}
