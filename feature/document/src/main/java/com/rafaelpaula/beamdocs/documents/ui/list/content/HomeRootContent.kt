package com.rafaelpaula.beamdocs.documents.ui.list.content

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsImportAction
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsListCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.HomeViewCounts
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeDashboardCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeDashboardContent
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeDashboardData
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeLatestScan
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderSummary

@Stable
internal data class HomeRootData(
    val documents: List<DocumentUiModel>,
    val listItems: List<DocumentListItem>,
    val counts: HomeViewCounts,
    val remindersByDocumentId: Map<Long, DocumentReminderUiModel>,
    val reminderSummary: ReminderSummary?,
    val latestScan: HomeLatestScan? = null
)

/**
 * Home root dashboard.
 *
 * [documentInteractionsEnabled] is false for the empty state, where document taps stay inert
 * exactly as before the split; scan, import and search stay live in both cases. With
 * [enterAtRest] the dashboard is composed under the start-up splash and skips its entrance.
 */
@Composable
internal fun HomeRootContent(
    data: HomeRootData,
    selectedIds: Set<Long>,
    callbacks: DocumentsListCallbacks,
    importAction: DocumentsImportAction,
    documentInteractionsEnabled: Boolean,
    bottomContentPadding: Dp,
    listState: LazyListState,
    enterAtRest: Boolean = false
) {
    HomeDashboardContent(
        bottomContentPadding = bottomContentPadding,
        data = HomeDashboardData(
            documents = data.documents,
            listItems = data.listItems,
            remindersByDocumentId = data.remindersByDocumentId,
            selectedIds = selectedIds,
            totalDocumentCount = data.counts.all,
            reminderSummary = data.reminderSummary,
            unfiledCount = data.counts.unfiled,
            latestScan = data.latestScan
        ),
        callbacks = HomeDashboardCallbacks(
            onDocumentClick = {
                if (documentInteractionsEnabled) callbacks.onAction(DocumentsAction.DocumentClick(it))
            },
            onDocumentPressStart = {
                if (documentInteractionsEnabled) callbacks.onDocumentPressStart(it)
            },
            onDocumentLongClick = {
                if (documentInteractionsEnabled) {
                    callbacks.onAction(DocumentsAction.ToggleSelection(it.id))
                }
            },
            onDocumentMenuAction = callbacks.onAction,
            onDocumentMenuExpandedChange = callbacks.onDocumentMenuExpandedChange,
            thumbnails = callbacks.thumbnails,
            onClearSelection = { callbacks.onAction(DocumentsAction.ClearSelection) },
            onViewAllDocumentsClick = {
                callbacks.onAction(DocumentsAction.ViewAllDocumentsClick)
            },
            onViewAllRemindersClick = {
                callbacks.onAction(DocumentsAction.ViewAllRemindersClick)
            },
            onUnfiledClick = {
                callbacks.onAction(DocumentsAction.OpenDocumentListFilter(DocumentListFilter.UNASSIGNED))
            },
            onScanClick = { callbacks.onAction(DocumentsAction.ScanClick) }
        ),
        importAction = importAction,
        listState = listState,
        enterAtRest = enterAtRest
    )
}
