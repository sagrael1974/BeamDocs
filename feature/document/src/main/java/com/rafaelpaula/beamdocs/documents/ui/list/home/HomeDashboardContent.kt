package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
            val recentHomeDocuments = documents.take(HOME_RECENT_PREVIEW_LIMIT)
            val showViewAllDocuments = shouldShowViewAllDocuments(
                totalDocumentCount = documents.size,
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

                    item {
                        HomeNextActionsModule(
                            onScanClick = onScanClick,
                            onImportPdfClick = onImportPdfClick,
                            onCreateFolderClick = { showCreateFolderDialog = true },
                            modifier = Modifier.padding(top = BeamUi.space20)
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
                    if (shouldShowHomeQuickAccess(folders = folders, counts = counts)) {
                        HomeQuickAccessRow(
                            counts = counts,
                            folders = folders.take(HOME_QUICK_ACCESS_FOLDER_LIMIT),
                            onFilterSelected = onQuickFilterSelected,
                            onUnfiledClick = onUnfiledClick,
                            onFolderClick = onFolderClick,
                            onNewFolderClick = { showCreateFolderDialog = true }
                        )
                    }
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
private fun HomeQuickAccessRow(
    counts: HomeViewCounts,
    folders: List<FolderItem>,
    onFilterSelected: (QuickFilter?) -> Unit,
    onUnfiledClick: () -> Unit,
    onFolderClick: (FolderItem) -> Unit,
    onNewFolderClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HomeQuickFilters(
            counts = counts,
            activeFilter = null,
            onFilterSelected = onFilterSelected,
            folders = folders,
            unfiledCount = counts.unfiled,
            onUnfiledClick = onUnfiledClick,
            onFolderClick = onFolderClick,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 0.dp)
        )
        HomeCreateFolderAction(onClick = onNewFolderClick)
    }
}

@Composable
private fun HomeCreateFolderAction(
    onClick: () -> Unit
) {
    val palette = BeamColors.current
    val label = stringResource(R.string.quick_action_new_folder)
    Surface(
        modifier = Modifier
            .size(BeamUi.minTouchTarget)
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(BeamRadius.pill),
        color = palette.surface,
        contentColor = palette.iconPrimary,
        border = BorderStroke(
            BeamUi.borderHairline,
            palette.borderSoft.copy(alpha = if (palette.isDark) 0.72f else 0.90f)
        )
    ) {
        Box(
            modifier = Modifier.size(BeamUi.minTouchTarget),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = BeamIcons.FolderPlus,
                contentDescription = label,
                tint = palette.iconPrimary,
                modifier = Modifier.size(BeamUi.iconMd)
            )
        }
    }
}

@Composable
private fun HomeNextActionsModule(
    onScanClick: () -> Unit,
    onImportPdfClick: () -> Unit,
    onCreateFolderClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space8),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        Text(
            text = stringResource(R.string.quick_actions_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        HomeNextActionChip(
            label = stringResource(R.string.scan_paper_document),
            icon = BeamIcons.Scan,
            onClick = onScanClick,
            prominent = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            HomeNextActionChip(
                label = stringResource(R.string.import_pdf),
                icon = BeamIcons.Import,
                onClick = onImportPdfClick,
                modifier = Modifier.weight(1f)
            )
            HomeNextActionChip(
                label = stringResource(R.string.quick_action_new_folder),
                icon = BeamIcons.FolderPlus,
                onClick = onCreateFolderClick,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth()
        ) {
            HomeTrustHint()
        }
    }
}

@Composable
private fun HomeTrustHint() {
    val palette = BeamColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = if (palette.isDark) palette.surface else palette.surfaceMuted,
        contentColor = palette.textSub,
        shape = RoundedCornerShape(BeamRadius.pill),
        border = BorderStroke(
            BeamUi.borderHairline,
            palette.borderSoft.copy(alpha = if (palette.isDark) 0.72f else 0.58f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = BeamIcons.Lock,
                contentDescription = null,
                tint = palette.iconSecondary,
                modifier = Modifier.size(BeamUi.iconSm)
            )
            Spacer(Modifier.width(BeamUi.space8))
            Text(
                text = stringResource(R.string.home_trust_encrypted_body),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSub,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HomeNextActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    prominent: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    Surface(
        modifier = modifier
            .heightIn(min = BeamUi.minTouchTarget)
            .clickable(role = Role.Button, onClick = onClick),
        color = if (prominent) palette.primary else palette.surface,
        contentColor = if (prominent) palette.onPrimary else palette.text,
        shape = RoundedCornerShape(BeamRadius.pill),
        border = if (prominent) null else BorderStroke(
            BeamUi.borderHairline,
            palette.borderSoft.copy(alpha = if (palette.isDark) 0.72f else 0.90f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (prominent) palette.onPrimary else palette.primary,
                modifier = Modifier.size(BeamUi.iconSm)
            )
            Spacer(Modifier.width(BeamUi.space8))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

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

internal fun shouldShowHomeQuickAccess(
    folders: List<FolderItem>,
    counts: HomeViewCounts
): Boolean = folders.isNotEmpty() || counts.unfiled > 0

private const val HOME_QUICK_ACCESS_FOLDER_LIMIT = 3
