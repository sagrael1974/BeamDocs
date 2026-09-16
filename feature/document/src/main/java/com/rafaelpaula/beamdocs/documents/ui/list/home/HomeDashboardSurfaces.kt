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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsImportAction
import com.rafaelpaula.beamdocs.documents.ui.list.InlineSearchBinding
import com.rafaelpaula.beamdocs.documents.ui.list.components.InlineDocumentSearchRow
import kotlinx.coroutines.launch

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
    val scope = rememberCoroutineScope()
    // The inline field lives under the header, so a scrolled list must return to it first.
    val openSearch: () -> Unit = {
        search.onOpen()
        scope.launch { listState.animateScrollToItem(0) }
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
                importAction = importAction
            )
        }
        HomeScrollActionPill(
            visible = data.selectedIds.isEmpty(),
            horizontalPadding = layout.horizontalPadding,
            importAction = importAction,
            onSearchClick = openSearch
        )
    }
}

@Composable
internal fun HomeDashboardTopBar(
    data: HomeDashboardData,
    search: InlineSearchBinding,
    callbacks: HomeDashboardCallbacks,
    importAction: DocumentsImportAction
) {
    HomeTopBar(
        onSearchClick = search.onOpen,
        selectionCount = data.selectedIds.size,
        onClearSelection = callbacks.onClearSelection,
        pinnedActions = homeHeaderActions(importAction, search.onOpen)
    )
}
