package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.runtime.Stable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.ThumbnailCallbacks
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.list.HOME_RECENT_PREVIEW_LIMIT
import com.rafaelpaula.beamdocs.documents.ui.list.documents
import com.rafaelpaula.beamdocs.documents.ui.list.takeDocuments
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardMetrics
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderSummary

/**
 * What the home dashboard renders. [totalDocumentCount] is the library total, not the size of
 * [documents], because the dashboard only previews the newest few.
 */
@Stable
internal data class HomeDashboardData(
    val documents: List<DocumentUiModel>,
    /** [documents] with their day headings, prepared by the stream. */
    val listItems: List<DocumentListItem>,
    val remindersByDocumentId: Map<Long, DocumentReminderUiModel>,
    val selectedIds: Set<Long>,
    val totalDocumentCount: Int,
    val reminderSummary: ReminderSummary?
)

/** Everything the home dashboard reports back to the route. */
@Stable
internal data class HomeDashboardCallbacks(
    val onDocumentClick: (DocumentUiModel) -> Unit,
    val onDocumentPressStart: (DocumentUiModel) -> Unit,
    val onDocumentLongClick: (DocumentUiModel) -> Unit,
    val onDocumentMenuAction: (DocumentsAction) -> Unit,
    val onDocumentMenuExpandedChange: (Boolean) -> Unit,
    val thumbnails: ThumbnailCallbacks,
    val onClearSelection: () -> Unit,
    val onViewAllDocumentsClick: () -> Unit,
    val onViewAllRemindersClick: () -> Unit,
    val onScanClick: () -> Unit
)

/** The newest documents, their day headings, and the reminder and selection state they render with. */
@Stable
internal data class RecentDocumentsData(
    val items: List<DocumentListItem>,
    val documents: List<DocumentUiModel>,
    val remindersByDocumentId: Map<Long, DocumentReminderUiModel>,
    val selectedIds: Set<Long>
)

internal fun HomeDashboardData.recentDocuments(
    limit: Int = HOME_RECENT_PREVIEW_LIMIT
): RecentDocumentsData {
    val items = listItems.takeDocuments(limit)
    return RecentDocumentsData(
        items = items,
        documents = items.documents(),
        remindersByDocumentId = remindersByDocumentId,
        selectedIds = selectedIds
    )
}

/** How the recent-documents section lays its cards out. */
@Stable
internal data class RecentDocumentsLayout(
    val metrics: DocumentCardMetrics = DocumentCardMetrics(),
    val cardSpacing: Dp = BeamUi.space12,
    val listMaxHeight: Dp? = null,
    val fillAvailableHeight: Boolean = false,
    val listBottomPadding: Dp = 0.dp
)

/** Adaptive paddings the dashboard surfaces share. */
@Stable
internal data class HomeDashboardLayout(
    val horizontalPadding: Dp,
    val bottomContentPadding: Dp
)
