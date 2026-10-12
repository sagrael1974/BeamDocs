package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.debug.StartupProbeSurface
import com.rafaelpaula.beamdocs.core.ui.debug.StartupSurface
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsImportAction

@Composable
internal fun HomeDashboardContent(
    data: HomeDashboardData,
    callbacks: HomeDashboardCallbacks,
    importAction: DocumentsImportAction,
    bottomContentPadding: Dp,
    listState: LazyListState,
    enterAtRest: Boolean = false
) {
    // Under the start-up splash the welcome is already in place when the splash lifts.
    var listVisible by remember { mutableStateOf(enterAtRest) }
    LaunchedEffect(Unit) { listVisible = true }

    BeamAdaptiveContent { adaptive ->
        val layout = HomeDashboardLayout(
            horizontalPadding = adaptive.screenPaddingHorizontal,
            bottomContentPadding = bottomContentPadding
        )
        when (homeContentStateFor(data.totalDocumentCount)) {
            HomeContentState.Empty -> {
                StartupProbeSurface(StartupSurface.HOME_EMPTY_WELCOME)
                HomeEmptyDashboard(
                    callbacks = callbacks,
                    importAction = importAction,
                    layout = layout,
                    heroVisible = listVisible
                )
            }
            HomeContentState.SingleDocument,
            HomeContentState.Populated -> {
                StartupProbeSurface(StartupSurface.HOME_CONTENT)
                HomeDocumentsDashboard(
                    data = data,
                    callbacks = callbacks,
                    layout = layout,
                    listState = listState
                )
            }
        }
    }
}

internal enum class HomeContentState {
    Empty,
    SingleDocument,
    Populated
}

internal fun homeContentStateFor(documentCount: Int): HomeContentState = when {
    documentCount <= 0 -> HomeContentState.Empty
    documentCount == 1 -> HomeContentState.SingleDocument
    else -> HomeContentState.Populated
}

internal fun shouldShowViewAllDocuments(
    totalDocumentCount: Int,
    visibleDocumentCount: Int
): Boolean = totalDocumentCount > visibleDocumentCount
