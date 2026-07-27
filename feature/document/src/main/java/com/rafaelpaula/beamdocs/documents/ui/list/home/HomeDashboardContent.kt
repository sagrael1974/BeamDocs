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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.list.HOME_RECENT_PREVIEW_LIMIT
import com.rafaelpaula.beamdocs.documents.ui.list.HomeViewCounts
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter
import com.rafaelpaula.beamdocs.documents.ui.list.components.TopLevelInlineSearchRow
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

@Composable
internal fun HomeDashboardContent(
    documents: List<DocumentUiModel>,
    folders: List<FolderItem>,
    counts: HomeViewCounts,
    remindersByDocumentId: Map<Long, DocumentReminderUiModel> = emptyMap(),
    selectedIds: Set<Long>,
    onSearchClick: () -> Unit,
    searchQuery: String = "",
    searchExpanded: Boolean = false,
    searchOpenRequestVersion: Int = 0,
    onSearchQueryChange: (String) -> Unit = {},
    onSearchFocusChanged: (Boolean) -> Unit = {},
    onSettingsClick: () -> Unit,
    onDocumentClick: (DocumentUiModel) -> Unit,
    onDocumentPressStart: (DocumentUiModel) -> Unit = {},
    onDocumentLongClick: (DocumentUiModel) -> Unit,
    onDocumentMenuAction: (DocumentsAction) -> Unit,
    onClearSelection: () -> Unit,
    onUnfiledClick: () -> Unit,
    onFolderClick: (FolderItem) -> Unit,
    onFolderOptionsClick: (FolderItem) -> Unit,
    onCreateFolder: (String) -> Unit,
    onScanClick: () -> Unit,
    importPdfEnabled: Boolean = true,
    onImportPdfClick: () -> Unit,
    onViewAllDocumentsClick: () -> Unit,
    onQuickFilterSelected: (QuickFilter?) -> Unit,
    onRequestThumbnail: (Long, String?) -> Unit,
    onDocumentMenuExpandedChange: (Boolean) -> Unit = {}
) {
    var listVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { listVisible = true }
    val homeContentState = homeContentStateFor(counts.all)

    BeamAdaptiveContent { layout ->
        val rootHeaderTopPadding = 0.dp
        val homeBottomContentPadding = BeamUi.topLevelScrollableBottomPadding(layout.adaptivePolicy)
        if (homeContentState == HomeContentState.Empty) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(
                        start = layout.screenPaddingHorizontal,
                        end = layout.screenPaddingHorizontal,
                        top = rootHeaderTopPadding,
                        bottom = BeamUi.space24
                    ),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                HomeTopBar(
                    onSearchClick = onSearchClick,
                    selectionCount = selectedIds.size,
                    onClearSelection = onClearSelection
                )
                HomeInlineSearchRow(
                    query = searchQuery,
                    expanded = searchExpanded,
                    openRequestVersion = searchOpenRequestVersion,
                    onQueryChange = onSearchQueryChange,
                    onFocusChanged = onSearchFocusChanged
                )
                AnimatedVisibility(
                    visible = listVisible,
                    modifier = Modifier.weight(1f),
                    enter = fadeIn(BeamMotion.emphasized()) + slideInVertically(BeamMotion.emphasized()) { it / 3 }
                ) {
                    HomeEmptyState(
                        onScanClick = onScanClick,
                        onImportPdfClick = onImportPdfClick
                    )
                }
            }
        } else {
            val recentHomeDocuments = documents.take(HOME_RECENT_PREVIEW_LIMIT)
            val showViewAllDocuments = shouldShowViewAllDocuments(
                totalDocumentCount = counts.all,
                visibleDocumentCount = recentHomeDocuments.size
            )
            val showLowContentState = homeContentState == HomeContentState.SingleDocument
            if (showLowContentState) {
                LazyColumn(
                    modifier = Modifier.fillMaxHeight(),
                    contentPadding = PaddingValues(
                        start = layout.screenPaddingHorizontal,
                        end = layout.screenPaddingHorizontal,
                        top = rootHeaderTopPadding,
                        bottom = homeBottomContentPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    item {
                        HomeTopBar(
                            onSearchClick = onSearchClick,
                            selectionCount = selectedIds.size,
                            onClearSelection = onClearSelection,
                            showImportAction = selectedIds.isEmpty(),
                            importPdfEnabled = importPdfEnabled,
                            onImportPdfClick = onImportPdfClick
                        )
                    }
                    item {
                        HomeInlineSearchRow(
                            query = searchQuery,
                            expanded = searchExpanded,
                            openRequestVersion = searchOpenRequestVersion,
                            onQueryChange = onSearchQueryChange,
                            onFocusChanged = onSearchFocusChanged,
                            modifier = Modifier.padding(top = HOME_HEADER_TO_RECENT_SECTION_SPACING)
                        )
                    }

                    item {
                        RecentDocumentsSection(
                            modifier = Modifier.padding(top = HOME_HEADER_TO_RECENT_SECTION_SPACING),
                            documents = recentHomeDocuments,
                            thumbnailSize = BeamUi.homeCardThumbnailSize,
                            cardVerticalPadding = BeamUi.homeCardVerticalPadding,
                            showViewAll = showViewAllDocuments,
                            listBottomPadding = BeamUi.topLevelBottomShellListPadding,
                            remindersByDocumentId = remindersByDocumentId,
                            onViewAllClick = onViewAllDocumentsClick,
                            selectedIds = selectedIds,
                            onDocumentClick = onDocumentClick,
                            onDocumentPressStart = onDocumentPressStart,
                            onDocumentLongClick = onDocumentLongClick,
                            onAction = onDocumentMenuAction,
                            onDocumentMenuExpandedChange = { _, expanded ->
                                onDocumentMenuExpandedChange(expanded)
                            },
                            onRequestThumbnail = onRequestThumbnail
                        )
                    }

                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(
                            start = layout.screenPaddingHorizontal,
                            end = layout.screenPaddingHorizontal,
                            top = rootHeaderTopPadding
                        ),
                    verticalArrangement = Arrangement.spacedBy(HOME_HEADER_TO_RECENT_SECTION_SPACING)
                ) {
                    HomeTopBar(
                        onSearchClick = onSearchClick,
                        selectionCount = selectedIds.size,
                        onClearSelection = onClearSelection,
                        showImportAction = selectedIds.isEmpty(),
                        importPdfEnabled = importPdfEnabled,
                        onImportPdfClick = onImportPdfClick
                    )
                    HomeInlineSearchRow(
                        query = searchQuery,
                        expanded = searchExpanded,
                        openRequestVersion = searchOpenRequestVersion,
                        onQueryChange = onSearchQueryChange,
                        onFocusChanged = onSearchFocusChanged
                    )
                    RecentDocumentsSection(
                        modifier = Modifier.weight(1f),
                        documents = recentHomeDocuments,
                        thumbnailSize = BeamUi.homeCardThumbnailSize,
                        cardVerticalPadding = BeamUi.homeCardVerticalPadding,
                        fillAvailableHeight = true,
                        showViewAll = showViewAllDocuments,
                        listBottomPadding = BeamUi.topLevelBottomShellListPadding,
                        remindersByDocumentId = remindersByDocumentId,
                        onViewAllClick = onViewAllDocumentsClick,
                        selectedIds = selectedIds,
                        onDocumentClick = onDocumentClick,
                        onDocumentPressStart = onDocumentPressStart,
                        onDocumentLongClick = onDocumentLongClick,
                        onAction = onDocumentMenuAction,
                        onDocumentMenuExpandedChange = { _, expanded ->
                            onDocumentMenuExpandedChange(expanded)
                        },
                        onRequestThumbnail = onRequestThumbnail
                    )
                }
            }
        }
    }
}

private val HOME_HEADER_TO_RECENT_SECTION_SPACING = BeamUi.space12

@Composable
private fun HomeInlineSearchRow(
    query: String,
    expanded: Boolean,
    openRequestVersion: Int,
    onQueryChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = expanded || query.isNotBlank(),
        modifier = modifier,
        enter = fadeIn(animationSpec = BeamMotion.fast()) +
            expandVertically(animationSpec = BeamMotion.fast()),
        exit = fadeOut(animationSpec = BeamMotion.fast()) +
            shrinkVertically(animationSpec = BeamMotion.fast())
    ) {
        TopLevelInlineSearchRow(
            query = query,
            placeholder = stringResource(R.string.search_documents_pro),
            openRequestVersion = openRequestVersion,
            onQueryChange = onQueryChange,
            onFocusChanged = onFocusChanged
        )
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
