package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.Modifier
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsImportAction
import com.rafaelpaula.beamdocs.documents.ui.list.InlineSearchBinding
import com.rafaelpaula.beamdocs.documents.ui.list.components.InlineDocumentSearchRow

/** The ordered content of the single non-empty Home list. */
internal fun LazyListScope.homeDashboardItems(
    data: HomeDashboardData,
    search: InlineSearchBinding,
    callbacks: HomeDashboardCallbacks,
    importAction: DocumentsImportAction,
    showHeaderActions: Boolean
) {
    val recent = data.recentDocuments()
    item(key = "home-top-bar") {
        HomeDashboardTopBar(
            data = data,
            search = search,
            callbacks = callbacks,
            importAction = importAction,
            showActions = showHeaderActions
        )
    }
    item(key = "home-inline-search") {
        InlineDocumentSearchRow(
            search = search,
            modifier = Modifier.padding(top = BeamUi.space12)
        )
    }
    data.reminderSummary?.let { summary ->
        item(key = "home-reminder-summary") {
            HomeReminderSummaryBar(
                summary = summary,
                onClick = callbacks.onViewAllRemindersClick,
                modifier = Modifier.padding(top = BeamUi.space12)
            )
        }
    }
    recentDocumentsSectionItems(
        data = recent,
        showViewAll = shouldShowViewAllDocuments(
            totalDocumentCount = data.totalDocumentCount,
            visibleDocumentCount = recent.documents.size
        ),
        callbacks = callbacks
    )
}
