package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsImportAction

/** No documents yet: the welcome hero under the fixed Start header. */
@Composable
internal fun HomeEmptyDashboard(
    callbacks: HomeDashboardCallbacks,
    importAction: DocumentsImportAction,
    layout: HomeDashboardLayout,
    heroVisible: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .padding(
                start = layout.horizontalPadding,
                top = BeamUi.space12,
                end = layout.horizontalPadding,
                bottom = layout.bottomContentPadding
            )
    ) {
        AnimatedVisibility(
            visible = heroVisible,
            modifier = Modifier.weight(1f),
            enter = fadeIn(BeamMotion.emphasized()) +
                slideInVertically(BeamMotion.emphasized()) { it / 3 }
        ) {
            HomeEmptyState(
                onScanClick = callbacks.onScanClick,
                onImportPdfClick = importAction.onClick
            )
        }
    }
}

/** The non-empty Start list under the fixed header: bento, section heading and cards. */
@Composable
internal fun HomeDocumentsDashboard(
    data: HomeDashboardData,
    callbacks: HomeDashboardCallbacks,
    layout: HomeDashboardLayout,
    listState: LazyListState
) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxHeight()
            .testTag(DocumentListTestTags.List),
        contentPadding = PaddingValues(
            start = layout.horizontalPadding,
            end = layout.horizontalPadding,
            bottom = layout.bottomContentPadding
        )
    ) {
        homeDashboardItems(data = data, callbacks = callbacks, titleExtraInset = layout.titleExtraInset)
    }
}
