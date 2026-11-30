package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/** The ordered content of the single non-empty Home list: bento, section heading, recent rows. The header sits above it, outside. */
internal fun LazyListScope.homeDashboardItems(
    data: HomeDashboardData,
    callbacks: HomeDashboardCallbacks,
    titleExtraInset: Dp
) {
    val recent = data.recentDocuments()
    item(key = "home-bento") {
        HomeBento(
            data = data.bento,
            actions = HomeBentoActions(
                interactive = data.selectedIds.isEmpty(),
                onLatestScanClick = { scan -> callbacks.onDocumentClick(scan.document) },
                onDueDatesClick = callbacks.onViewAllRemindersClick,
                onUnfiledClick = callbacks.onUnfiledClick
            ),
            modifier = Modifier.padding(top = BeamUi.space12)
        )
    }
    recentDocumentsSectionItems(
        data = recent,
        titleExtraInset = titleExtraInset,
        showViewAll = shouldShowViewAllDocuments(
            totalDocumentCount = data.totalDocumentCount,
            visibleDocumentCount = recent.documents.size
        ),
        callbacks = callbacks
    )
}
