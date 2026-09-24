package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.Modifier
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/** The ordered content of the single non-empty Home list; the header sits above it, outside. */
internal fun LazyListScope.homeDashboardItems(
    data: HomeDashboardData,
    callbacks: HomeDashboardCallbacks
) {
    val recent = data.recentDocuments()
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
