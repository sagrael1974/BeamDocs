package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsImportAction
import com.rafaelpaula.beamdocs.documents.ui.list.InlineSearchBinding
import com.rafaelpaula.beamdocs.documents.ui.list.components.InlineDocumentSearchRow

/** No documents yet: header, inline search and the welcome hero. */
@Composable
internal fun HomeEmptyDashboard(
    data: HomeDashboardData,
    search: InlineSearchBinding,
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
                end = layout.horizontalPadding,
                bottom = layout.bottomContentPadding
            ),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        HomeTopBar(
            onSearchClick = search.onOpen,
            selectionCount = data.selectedIds.size,
            onClearSelection = callbacks.onClearSelection
        )
        InlineDocumentSearchRow(search = search)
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
/** All non-empty Home content shares one list so its header, reminder and cards scroll together. */
@Composable
internal fun HomeDocumentsDashboard(
    data: HomeDashboardData,
    search: InlineSearchBinding,
    callbacks: HomeDashboardCallbacks,
    importAction: DocumentsImportAction,
    layout: HomeDashboardLayout,
    listState: LazyListState
) {
    val thresholdPx = with(LocalDensity.current) { HomeActionPillScrollThreshold.toPx() }
    val headerPassed by remember(listState, thresholdPx) {
        derivedStateOf {
            hasHomeHeaderPassed(
                firstVisibleItemIndex = listState.firstVisibleItemIndex,
                firstVisibleItemScrollOffset = listState.firstVisibleItemScrollOffset,
                thresholdPx = thresholdPx
            )
        }
    }
    Box(modifier = Modifier.fillMaxHeight()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxHeight(),
            contentPadding = PaddingValues(
                start = layout.horizontalPadding,
                end = layout.horizontalPadding,
                bottom = layout.bottomContentPadding
            )
        ) {
            homeDashboardItems(
                data = data,
                search = search,
                callbacks = callbacks,
                importAction = importAction,
                showHeaderActions = !headerPassed
            )
        }
        HomeScrollActionPill(
            visible = headerPassed && data.selectedIds.isEmpty(),
            horizontalPadding = layout.horizontalPadding,
            importAction = importAction,
            onSearchClick = search.onOpen
        )
    }
}

@Composable
internal fun HomeDashboardTopBar(
    data: HomeDashboardData,
    search: InlineSearchBinding,
    callbacks: HomeDashboardCallbacks,
    importAction: DocumentsImportAction,
    showActions: Boolean
) {
    HomeTopBar(
        onSearchClick = search.onOpen,
        selectionCount = data.selectedIds.size,
        onClearSelection = callbacks.onClearSelection,
        showActions = showActions,
        showImportAction = data.selectedIds.isEmpty(),
        importPdfEnabled = importAction.enabled,
        onImportPdfClick = importAction.onClick
    )
}
