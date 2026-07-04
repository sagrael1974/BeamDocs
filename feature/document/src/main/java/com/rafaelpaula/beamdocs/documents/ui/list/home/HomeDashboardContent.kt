package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoveToInbox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.components.BeamSectionHeader
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.components.CreateFolderDialog
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.list.HomeViewCounts
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.HomeUpcomingRemindersSection

@Composable
internal fun HomeDashboardContent(
    documents: List<DocumentUiModel>,
    folders: List<FolderItem>,
    counts: HomeViewCounts,
    homeReminders: List<DocumentReminderUiModel>,
    allReminderCount: Int,
    selectedIds: Set<Long>,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onDocumentClick: (DocumentUiModel) -> Unit,
    onDocumentLongClick: (DocumentUiModel) -> Unit,
    onDocumentMenuAction: (DocumentsAction) -> Unit,
    onUnfiledClick: () -> Unit,
    onFolderClick: (FolderItem) -> Unit,
    onFolderOptionsClick: (FolderItem) -> Unit,
    onCreateFolder: (String) -> Unit,
    onQuickFilterSelected: (QuickFilter?) -> Unit,
    onReminderClick: (DocumentReminderUiModel) -> Unit,
    onViewAllRemindersClick: () -> Unit,
    onRequestThumbnail: (Long, String?) -> Unit
) {
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var listVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { listVisible = true }
    val summary = if (counts.all > 0) {
        pluralStringResource(R.plurals.folder_document_count, counts.all, counts.all)
    } else {
        null
    }
    val hasDocuments = documents.isNotEmpty()
    val hasWorkspaceContext = hasDocuments || folders.isNotEmpty() || homeReminders.isNotEmpty()
    val folderDocumentCounts = remember(documents) {
        documents.groupingBy { it.folderId }.eachCount()
    }

    BeamAdaptiveContent { layout ->
        val rootHeaderTopPadding = BeamUi.space16
        val homeBottomContentPadding = BeamUi.listBottomActionPadding +
            layout.adaptivePolicy.bottomBarContentPadding
        if (!hasWorkspaceContext) {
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
                    summary = summary,
                    onSearchClick = onSearchClick
                )
                AnimatedVisibility(
                    visible = listVisible,
                    modifier = Modifier.weight(1f),
                    enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 3 }
                ) {
                    HomeEmptyState()
                }
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxHeight()) {
                val recentHomeDocuments = documents.take(HOME_RECENT_DOCUMENT_LIMIT)
                LazyColumn(
                    modifier = Modifier.fillMaxHeight(),
                    contentPadding = PaddingValues(
                        start = layout.screenPaddingHorizontal,
                        end = layout.screenPaddingHorizontal,
                        top = rootHeaderTopPadding,
                        bottom = homeBottomContentPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
                ) {
                    item {
                        HomeTopBar(
                            summary = summary,
                            onSearchClick = onSearchClick
                        )
                    }

                    item {
                        HomeFolderRail(
                            folders = folders,
                            unfiledCount = counts.unfiled,
                            folderDocumentCounts = folderDocumentCounts,
                            onRecentClick = { onQuickFilterSelected(QuickFilter.Recent) },
                            onUnfiledClick = onUnfiledClick,
                            onFolderClick = onFolderClick
                        )
                    }

                    item {
                        HomeEncryptedTrustCard()
                    }

                    if (counts.toSign > 0 || allReminderCount > 0) {
                        item {
                            HomeActionCenterCard(
                                pendingSignatureCount = counts.toSign,
                                reminderCount = allReminderCount,
                                stackVertically = layout.adaptivePolicy.useLargeTextRows,
                                onReviewClick = {
                                    when {
                                        allReminderCount > 0 -> onViewAllRemindersClick()
                                        counts.toSign > 0 -> onQuickFilterSelected(QuickFilter.ToSign)
                                    }
                                }
                            )
                        }
                    }

                    if (recentHomeDocuments.isNotEmpty()) {
                        item {
                            RecentDocumentsSection(
                                documents = recentHomeDocuments,
                                thumbnailSize = layout.thumbnailSize,
                                cardSpacing = layout.cardSpacing,
                                showViewAll = recentHomeDocuments.size > 3,
                                onViewAllClick = { onQuickFilterSelected(QuickFilter.Recent) },
                                selectedIds = selectedIds,
                                onDocumentClick = onDocumentClick,
                                onDocumentLongClick = onDocumentLongClick,
                                onAction = onDocumentMenuAction,
                                onRequestThumbnail = onRequestThumbnail
                            )
                        }
                    }

                    if (homeReminders.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(BeamUi.space8))
                            HomeUpcomingRemindersSection(
                                reminders = homeReminders,
                                showViewAll = allReminderCount > homeReminders.size,
                                onViewAllClick = onViewAllRemindersClick,
                                onReminderClick = onReminderClick
                            )
                        }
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
private fun HomeFolderRail(
    folders: List<FolderItem>,
    unfiledCount: Int,
    folderDocumentCounts: Map<Long?, Int>,
    onRecentClick: () -> Unit,
    onUnfiledClick: () -> Unit,
    onFolderClick: (FolderItem) -> Unit
) {
    val visibleFolders = folders.take(HOME_FOLDER_RAIL_LIMIT)
    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space12)) {
        BeamSectionHeader(title = stringResource(R.string.folders_quick_access_title))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            HomeFolderRailItem(
                label = stringResource(R.string.quick_filter_recent),
                count = null,
                icon = Icons.Default.History,
                onClick = onRecentClick
            )
            if (unfiledCount > 0) {
                HomeFolderRailItem(
                    label = stringResource(R.string.unfiled_documents),
                    count = unfiledCount,
                    icon = Icons.Default.MoveToInbox,
                    onClick = onUnfiledClick
                )
            }
            visibleFolders.forEach { folder ->
                HomeFolderRailItem(
                    label = folder.name,
                    count = folderDocumentCounts[folder.id] ?: 0,
                    icon = Icons.Default.Folder,
                    onClick = { onFolderClick(folder) }
                )
            }
        }
    }
}

@Composable
private fun HomeFolderRailItem(
    label: String,
    count: Int?,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val palette = BeamColors.current
    Surface(
        modifier = Modifier
            .heightIn(min = BeamUi.minTouchTarget)
            .widthIn(min = 128.dp, max = 196.dp)
            .clickable(onClick = onClick),
        color = palette.surfaceMuted,
        contentColor = palette.text,
        shape = RoundedCornerShape(BeamRadius.pill),
        border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconMd),
                tint = palette.primary
            )
            Text(
                text = label,
                modifier = Modifier.weight(1f, fill = false),
                style = BeamType.buttonLabel,
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            count?.let {
                Text(
                    text = it.toString(),
                    style = BeamType.caption,
                    color = palette.textSub,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun HomeEncryptedTrustCard() {
    val palette = BeamColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.surfaceMuted,
        contentColor = palette.text,
        shape = RoundedCornerShape(BeamRadius.xl),
        border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
    ) {
        Row(
            modifier = Modifier.padding(BeamUi.space16),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(BeamUi.minTouchTarget),
                color = palette.successCont,
                contentColor = palette.success,
                shape = RoundedCornerShape(BeamRadius.lg)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(BeamUi.iconMd)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                Text(
                    text = stringResource(R.string.home_trust_encrypted_title),
                    style = BeamType.cardTitle,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.home_trust_encrypted_body),
                    style = BeamType.cardMeta,
                    color = palette.textSub,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeActionCenterCard(
    pendingSignatureCount: Int,
    reminderCount: Int,
    stackVertically: Boolean,
    onReviewClick: (() -> Unit)?
) {
    val palette = BeamColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.surfaceRaised,
        contentColor = palette.text,
        shape = RoundedCornerShape(BeamRadius.pill),
        border = BorderStroke(
            BeamUi.borderThin,
            palette.borderSoft.copy(alpha = if (palette.isDark) 0.62f else 0.48f)
        )
    ) {
        if (stackVertically) {
            Column(
                modifier = Modifier.padding(BeamUi.space12),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                HomeActionCenterSummary(
                    pendingSignatureCount = pendingSignatureCount,
                    reminderCount = reminderCount
                )
                if (onReviewClick != null) {
                    HomeActionCenterButton(
                        onClick = onReviewClick,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(start = BeamUi.space20, top = BeamUi.space8, end = BeamUi.space8, bottom = BeamUi.space8),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HomeActionCenterSummary(
                    pendingSignatureCount = pendingSignatureCount,
                    reminderCount = reminderCount,
                    modifier = Modifier.weight(1f)
                )
                if (onReviewClick != null) {
                    HomeActionCenterButton(onClick = onReviewClick)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeActionCenterSummary(
    pendingSignatureCount: Int,
    reminderCount: Int,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
    ) {
        if (pendingSignatureCount > 0) {
            HomeActionCenterMetric(
                label = stringResource(R.string.pending_signature_filter),
                count = pendingSignatureCount
            )
        }
        if (pendingSignatureCount > 0 && reminderCount > 0) {
            Text(
                text = "|",
                style = BeamType.caption,
                color = BeamColors.current.textSub,
                maxLines = 1
            )
        }
        if (reminderCount > 0) {
            HomeActionCenterMetric(
                label = stringResource(R.string.reminders_screen_title),
                count = reminderCount
            )
        }
    }
}

@Composable
private fun HomeActionCenterMetric(
    label: String,
    count: Int
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space4),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$label:",
            style = BeamType.cardMeta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = count.toString(),
            style = BeamType.cardMeta,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun HomeActionCenterButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = BeamUi.minTouchTarget),
        shape = RoundedCornerShape(BeamRadius.pill),
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.primaryCont,
            contentColor = palette.onPrimaryCont
        ),
        contentPadding = PaddingValues(horizontal = BeamUi.space16, vertical = BeamUi.space4)
    ) {
        Text(
            text = stringResource(R.string.view_all),
            style = BeamType.buttonLabel,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private const val HOME_RECENT_DOCUMENT_LIMIT = 10
private const val HOME_FOLDER_RAIL_LIMIT = 5
