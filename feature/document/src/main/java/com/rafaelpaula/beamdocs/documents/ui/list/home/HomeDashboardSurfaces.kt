package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsImportAction
import com.rafaelpaula.beamdocs.documents.ui.list.InlineSearchBinding
import com.rafaelpaula.beamdocs.documents.ui.list.components.TopLevelInlineSearchRow
import com.rafaelpaula.beamdocs.documents.ui.list.home.card.DocumentCardMetrics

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
                bottom = BeamUi.space24
            ),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        HomeTopBar(
            onSearchClick = search.onOpen,
            selectionCount = data.selectedIds.size,
            onClearSelection = callbacks.onClearSelection
        )
        HomeInlineSearchRow(search = search)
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

/**
 * Exactly one document: the recent section scrolls with the header, so the single card never has to
 * carry the whole screen height.
 */
@Composable
internal fun HomeSingleDocumentDashboard(
    data: HomeDashboardData,
    search: InlineSearchBinding,
    callbacks: HomeDashboardCallbacks,
    importAction: DocumentsImportAction,
    layout: HomeDashboardLayout
) {
    val recent = data.recentDocuments()
    LazyColumn(
        modifier = Modifier.fillMaxHeight(),
        contentPadding = PaddingValues(
            start = layout.horizontalPadding,
            end = layout.horizontalPadding,
            bottom = layout.bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        item {
            HomeDashboardTopBar(
                data = data,
                search = search,
                callbacks = callbacks,
                importAction = importAction
            )
        }
        item {
            HomeInlineSearchRow(
                search = search,
                modifier = Modifier.padding(top = HOME_HEADER_TO_RECENT_SECTION_SPACING)
            )
        }
        data.nextReminder?.let { next ->
            item {
                HomeReminderSummaryBar(
                    activeCount = data.activeReminderCount,
                    nextReminder = next,
                    onClick = callbacks.onViewAllRemindersClick,
                    modifier = Modifier.padding(top = HOME_HEADER_TO_RECENT_SECTION_SPACING)
                )
            }
        }
        item {
            RecentDocumentsSection(
                data = recent,
                layout = homeRecentLayout(bottomPadding = layout.bottomContentPadding),
                showViewAll = shouldShowViewAllDocuments(
                    totalDocumentCount = data.totalDocumentCount,
                    visibleDocumentCount = recent.documents.size
                ),
                callbacks = callbacks,
                modifier = Modifier.padding(top = HOME_HEADER_TO_RECENT_SECTION_SPACING)
            )
        }
    }
}

/** The regular dashboard: the recent section owns the remaining height and scrolls on its own. */
@Composable
internal fun HomePopulatedDashboard(
    data: HomeDashboardData,
    search: InlineSearchBinding,
    callbacks: HomeDashboardCallbacks,
    importAction: DocumentsImportAction,
    layout: HomeDashboardLayout
) {
    val recent = data.recentDocuments()
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .padding(start = layout.horizontalPadding, end = layout.horizontalPadding),
        verticalArrangement = Arrangement.spacedBy(HOME_HEADER_TO_RECENT_SECTION_SPACING)
    ) {
        HomeDashboardTopBar(
            data = data,
            search = search,
            callbacks = callbacks,
            importAction = importAction
        )
        HomeInlineSearchRow(search = search)
        data.nextReminder?.let { next ->
            HomeReminderSummaryBar(
                activeCount = data.activeReminderCount,
                nextReminder = next,
                onClick = callbacks.onViewAllRemindersClick
            )
        }
        RecentDocumentsSection(
            data = recent,
            layout = homeRecentLayout(
                bottomPadding = layout.bottomContentPadding,
                fillAvailableHeight = true
            ),
            showViewAll = shouldShowViewAllDocuments(
                totalDocumentCount = data.totalDocumentCount,
                visibleDocumentCount = recent.documents.size
            ),
            callbacks = callbacks,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun HomeDashboardTopBar(
    data: HomeDashboardData,
    search: InlineSearchBinding,
    callbacks: HomeDashboardCallbacks,
    importAction: DocumentsImportAction
) {
    HomeTopBar(
        onSearchClick = search.onOpen,
        selectionCount = data.selectedIds.size,
        onClearSelection = callbacks.onClearSelection,
        showImportAction = data.selectedIds.isEmpty(),
        importPdfEnabled = importAction.enabled,
        onImportPdfClick = importAction.onClick
    )
}

@Composable
private fun HomeInlineSearchRow(
    search: InlineSearchBinding,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = search.state.expanded || search.query.isNotBlank(),
        modifier = modifier,
        enter = fadeIn(animationSpec = BeamMotion.fast()) +
            expandVertically(animationSpec = BeamMotion.fast()),
        exit = fadeOut(animationSpec = BeamMotion.fast()) +
            shrinkVertically(animationSpec = BeamMotion.fast())
    ) {
        TopLevelInlineSearchRow(
            query = search.query,
            placeholder = stringResource(R.string.search_documents_pro),
            openRequestVersion = search.state.openRequestVersion,
            onQueryChange = search.onQueryChange,
            onFocusChanged = search.onFocusChanged
        )
    }
}

private fun homeRecentLayout(
    bottomPadding: Dp,
    fillAvailableHeight: Boolean = false
): RecentDocumentsLayout = RecentDocumentsLayout(
    metrics = DocumentCardMetrics(
        thumbnailSize = BeamUi.homeCardThumbnailSize,
        verticalPadding = BeamUi.homeCardVerticalPadding
    ),
    fillAvailableHeight = fillAvailableHeight,
    listBottomPadding = bottomPadding
)

private val HOME_HEADER_TO_RECENT_SECTION_SPACING = BeamUi.space12
