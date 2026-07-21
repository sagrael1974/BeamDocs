package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.components.CreateFolderDialog
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.list.HOME_RECENT_PREVIEW_LIMIT
import com.rafaelpaula.beamdocs.documents.ui.list.HomeViewCounts
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

@Composable
internal fun HomeDashboardContent(
    documents: List<DocumentUiModel>,
    folders: List<FolderItem>,
    counts: HomeViewCounts,
    remindersByDocumentId: Map<Long, DocumentReminderUiModel> = emptyMap(),
    selectedIds: Set<Long>,
    onSearchClick: () -> Unit,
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
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var listVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { listVisible = true }
    val homeContentState = homeContentStateFor(documents.size)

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
            BoxWithConstraints(modifier = Modifier.fillMaxHeight()) {
                val recentHomeDocuments = documents.take(HOME_RECENT_PREVIEW_LIMIT)
                val showViewAllDocuments = shouldShowViewAllDocuments(
                    totalDocumentCount = documents.size,
                    visibleDocumentCount = recentHomeDocuments.size
                )
                val showLowContentState = homeContentState == HomeContentState.SingleDocument
                val recentListMaxHeight = homeRecentListMaxHeight(
                    maxHeight = maxHeight,
                    adaptivePolicy = layout.adaptivePolicy
                )
                if (showLowContentState) {
                    LazyColumn(
                        modifier = Modifier.fillMaxHeight(),
                        userScrollEnabled = false,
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
                                showOverflowMenu = selectedIds.isEmpty(),
                                importPdfEnabled = importPdfEnabled,
                                onImportPdfClick = onImportPdfClick,
                                onViewAllDocumentsClick = onViewAllDocumentsClick
                            )
                        }

                        item {
                            RecentDocumentsSection(
                                modifier = Modifier.padding(top = HOME_HEADER_TO_RECENT_SECTION_SPACING),
                                documents = recentHomeDocuments,
                                thumbnailSize = BeamUi.homeCardThumbnailSize,
                                cardVerticalPadding = BeamUi.homeCardVerticalPadding,
                                listMaxHeight = recentListMaxHeight,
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

                        item {
                            HomeLowContentState(
                                modifier = Modifier.padding(top = BeamUi.space24)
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
                            showOverflowMenu = selectedIds.isEmpty(),
                            importPdfEnabled = importPdfEnabled,
                            onImportPdfClick = onImportPdfClick,
                            onViewAllDocumentsClick = onViewAllDocumentsClick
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

    if (showCreateFolderDialog) {
        CreateFolderDialog(
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { folderName ->
                onCreateFolder(folderName)
                showCreateFolderDialog = false
            }
        )
    }
}

@Composable
private fun HomeLowContentState(
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space8),
        color = palette.surfaceMuted.copy(alpha = if (palette.isDark) 0.42f else 1f),
        contentColor = palette.text,
        shape = RoundedCornerShape(BeamRadius.md),
        tonalElevation = 0.dp,
        border = androidx.compose.foundation.BorderStroke(
            BeamUi.borderHairline,
            palette.borderSoft
        )
    ) {
        Row(
            modifier = Modifier.padding(BeamUi.space16),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(BeamUi.minTouchTarget)
                    .clip(RoundedCornerShape(BeamRadius.md))
                    .background(palette.surface)
                    .border(
                        BeamUi.borderHairline,
                        palette.borderSoft.copy(alpha = if (palette.isDark) 0.72f else 0.64f),
                        RoundedCornerShape(BeamRadius.md)
                    ),
                contentAlignment = androidx.compose.ui.Alignment.Center
            ) {
                Icon(
                    imageVector = BeamIcons.Document,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
            }
            Spacer(Modifier.width(BeamUi.space12))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                Text(
                    text = stringResource(R.string.home_low_content_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.home_low_content_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSub,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun homeRecentListMaxHeight(
    maxHeight: Dp,
    adaptivePolicy: BeamUi.AdaptivePolicy
): Dp {
    val reservedHeight = if (adaptivePolicy.useLargeTextRows) 456.dp else 332.dp
    val minimumHeight = if (adaptivePolicy.useLargeTextRows) {
        BeamUi.largeTextRowMinHeight * 3f + BeamUi.space8 * 2
    } else {
        val cardHeight = BeamUi.homeCardThumbnailSize + BeamUi.homeCardVerticalPadding * 2
        cardHeight * HOME_RECENT_MIN_VISIBLE_DOCUMENTS.toFloat() +
            BeamUi.space12 * (HOME_RECENT_MIN_VISIBLE_DOCUMENTS - 1).toFloat() +
            10.dp
    }
    val maximumHeight = if (adaptivePolicy.useLargeTextRows) 420.dp else 560.dp
    val safeMaximumHeight = maxOf(minimumHeight, maximumHeight)
    return (maxHeight - reservedHeight).coerceIn(minimumHeight, safeMaximumHeight)
}

private const val HOME_RECENT_MIN_VISIBLE_DOCUMENTS = 4
private val HOME_HEADER_TO_RECENT_SECTION_SPACING = BeamUi.space12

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
