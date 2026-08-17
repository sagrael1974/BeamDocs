package com.rafaelpaula.beamdocs.documents.ui.list.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsImportAction
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.HomeViewCounts
import com.rafaelpaula.beamdocs.documents.ui.list.InlineSearchBinding
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeDashboardContent
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

@Stable
internal data class HomeRootData(
    val documents: List<DocumentUiModel>,
    val folders: List<FolderItem>,
    val counts: HomeViewCounts,
    val remindersByDocumentId: Map<Long, DocumentReminderUiModel>
)

/**
 * Home root dashboard.
 *
 * [documentInteractionsEnabled] is false for the empty state, where document and folder taps stay
 * inert exactly as before the split; scan, import and search stay live in both cases.
 */
@Composable
internal fun HomeRootContent(
    data: HomeRootData,
    selectedIds: Set<Long>,
    search: InlineSearchBinding,
    callbacks: DocumentsListCallbacks,
    importAction: DocumentsImportAction,
    documentInteractionsEnabled: Boolean
) {
    HomeDashboardContent(
        documents = data.documents,
        folders = data.folders,
        counts = data.counts,
        remindersByDocumentId = data.remindersByDocumentId,
        selectedIds = selectedIds,
        onSearchClick = search.onOpen,
        searchQuery = search.query,
        searchExpanded = search.state.expanded,
        searchOpenRequestVersion = search.state.openRequestVersion,
        onSearchQueryChange = search.onQueryChange,
        onSearchFocusChanged = search.onFocusChanged,
        onSettingsClick = { callbacks.onAction(DocumentsAction.SettingsClick) },
        onDocumentClick = {
            if (documentInteractionsEnabled) callbacks.onAction(DocumentsAction.DocumentClick(it))
        },
        onDocumentPressStart = {
            if (documentInteractionsEnabled) callbacks.onDocumentPressStart(it)
        },
        onDocumentLongClick = {
            if (documentInteractionsEnabled) callbacks.onAction(DocumentsAction.ToggleSelection(it.id))
        },
        onDocumentMenuAction = callbacks.onAction,
        onClearSelection = { callbacks.onAction(DocumentsAction.ClearSelection) },
        onUnfiledClick = {
            if (documentInteractionsEnabled) callbacks.onAction(DocumentsAction.SetFilter(FolderFilter.Unfiled))
        },
        onFolderClick = {
            if (documentInteractionsEnabled) {
                callbacks.onAction(DocumentsAction.SetFilter(FolderFilter.Folder(it.id, it.name)))
            }
        },
        onFolderOptionsClick = {
            if (documentInteractionsEnabled) callbacks.onAction(DocumentsAction.RequestDeleteFolder(it))
        },
        onCreateFolder = { callbacks.onAction(DocumentsAction.CreateFolder(it)) },
        onScanClick = { callbacks.onAction(DocumentsAction.ScanClick) },
        importPdfEnabled = importAction.enabled,
        onImportPdfClick = importAction.onClick,
        onViewAllDocumentsClick = { callbacks.onAction(DocumentsAction.ViewAllDocumentsClick) },
        onQuickFilterSelected = { callbacks.onAction(DocumentsAction.SetQuickFilter(it)) },
        onRequestThumbnail = callbacks.onRequestThumbnail,
        onDocumentMenuExpandedChange = callbacks.onDocumentMenuExpandedChange
    )
}
