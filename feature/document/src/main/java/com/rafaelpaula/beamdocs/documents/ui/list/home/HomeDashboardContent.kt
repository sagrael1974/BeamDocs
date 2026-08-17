package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsImportAction
import com.rafaelpaula.beamdocs.documents.ui.list.InlineSearchBinding

@Composable
internal fun HomeDashboardContent(
    data: HomeDashboardData,
    search: InlineSearchBinding,
    callbacks: HomeDashboardCallbacks,
    importAction: DocumentsImportAction
) {
    var listVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { listVisible = true }

    BeamAdaptiveContent { adaptive ->
        val layout = HomeDashboardLayout(
            horizontalPadding = adaptive.screenPaddingHorizontal,
            bottomContentPadding = BeamUi.topLevelScrollableBottomPadding(adaptive.adaptivePolicy)
        )
        when (homeContentStateFor(data.totalDocumentCount)) {
            HomeContentState.Empty -> HomeEmptyDashboard(
                data = data,
                search = search,
                callbacks = callbacks,
                importAction = importAction,
                layout = layout,
                heroVisible = listVisible
            )
            HomeContentState.SingleDocument -> HomeSingleDocumentDashboard(
                data = data,
                search = search,
                callbacks = callbacks,
                importAction = importAction,
                layout = layout
            )
            HomeContentState.Populated -> HomePopulatedDashboard(
                data = data,
                search = search,
                callbacks = callbacks,
                importAction = importAction,
                layout = layout
            )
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
