package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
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
    onSortClick: () -> Unit = {},
    onQuickFilterSelected: (QuickFilter?) -> Unit,
    onReminderClick: (DocumentReminderUiModel) -> Unit,
    onViewAllRemindersClick: () -> Unit,
    onImportClick: () -> Unit = {},
    onRequestThumbnail: (Long, String?) -> Unit
) {
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var listVisible by remember { mutableStateOf(false) }
    var openDocumentMenuId by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(Unit) { listVisible = true }
    val summary = if (counts.all > 0) {
        pluralStringResource(R.plurals.folder_document_count, counts.all, counts.all)
    } else {
        null
    }
    val hasDocuments = documents.isNotEmpty()
    val hasWorkspaceContext = hasDocuments || folders.isNotEmpty()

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
                    onImportClick = onImportClick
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
                val recentListMaxHeight = homeRecentListMaxHeight(
                    maxHeight = maxHeight,
                    adaptivePolicy = layout.adaptivePolicy
                )
                LazyColumn(
                    modifier = Modifier.fillMaxHeight(),
                    userScrollEnabled = false,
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
                            onImportClick = onImportClick
                        )
                    }
                    item {
                        HomeSearchRow(
                            onSearchClick = onSearchClick,
                            onSortClick = onSortClick,
                            horizontalPadding = 0.dp
                        )
                    }

                    item {
                        RecentDocumentsSection(
                            documents = recentHomeDocuments,
                            thumbnailSize = layout.thumbnailSize,
                            cardSpacing = layout.cardSpacing,
                            listMaxHeight = recentListMaxHeight,
                            showViewAll = recentHomeDocuments.size > 3,
                            onViewAllClick = { onQuickFilterSelected(QuickFilter.Recent) },
                            selectedIds = selectedIds,
                            onDocumentClick = onDocumentClick,
                            onDocumentLongClick = onDocumentLongClick,
                            onAction = onDocumentMenuAction,
                            onDocumentMenuExpandedChange = { documentId, expanded ->
                                openDocumentMenuId = if (expanded) {
                                    documentId
                                } else {
                                    openDocumentMenuId.takeUnless { it == documentId }
                                }
                            },
                            onRequestThumbnail = onRequestThumbnail
                        )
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
                DocumentMenuScrim(visible = openDocumentMenuId != null)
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

private fun homeRecentListMaxHeight(
    maxHeight: Dp,
    adaptivePolicy: BeamUi.AdaptivePolicy
): Dp {
    val reservedHeight = if (adaptivePolicy.useLargeTextRows) 456.dp else 332.dp
    val minimumHeight = if (adaptivePolicy.useLargeTextRows) {
        BeamUi.largeTextRowMinHeight * 3f + BeamUi.space8 * 2
    } else {
        (BeamUi.thumbnailCompact + BeamUi.space16 * 2) * 5f + BeamUi.space8 * 4 + 10.dp
    }
    val maximumHeight = if (adaptivePolicy.useLargeTextRows) 420.dp else 560.dp
    return (maxHeight - reservedHeight).coerceIn(minimumHeight, maximumHeight)
}

private const val HOME_RECENT_DOCUMENT_LIMIT = 10
