package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.components.BeamSectionHeader
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.components.CreateFolderDialog
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentsAction
import com.rafaelpaula.beamdocs.documents.ui.list.HomeViewCounts
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter

@Composable
internal fun HomeDashboardContent(
    documents: List<DocumentUiModel>,
    folders: List<FolderItem>,
    counts: HomeViewCounts,
    isPro: Boolean,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onDocumentClick: (DocumentUiModel) -> Unit,
    onDocumentLongClick: (DocumentUiModel) -> Unit,
    onDocumentMenuAction: (DocumentsAction) -> Unit,
    onUnfiledClick: () -> Unit,
    onFolderClick: (FolderItem) -> Unit,
    onFolderOptionsClick: (FolderItem) -> Unit,
    onCreateFolder: (String) -> Unit,
    onSortClick: () -> Unit,
    onQuickFilterSelected: (QuickFilter?) -> Unit,
    onScanClick: () -> Unit,
    onImportClick: () -> Unit
) {
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var listVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { listVisible = true }
    val unfiledCount = documents.count { it.folderId == null }
    val folderDocumentCounts = remember(documents) {
        documents.mapNotNull { it.folderId }.groupingBy { it }.eachCount()
    }
    val summary = if (folders.isNotEmpty() || documents.isNotEmpty()) {
        "${pluralStringResource(R.plurals.folder_count, folders.size, folders.size)} - ${
            pluralStringResource(R.plurals.folder_document_count, documents.size, documents.size)
        }"
    } else {
        null
    }

    BeamAdaptiveContent { layout ->
        LazyColumn(
            modifier = Modifier.fillMaxHeight(),
            contentPadding = PaddingValues(
                start = layout.screenPaddingHorizontal,
                end = layout.screenPaddingHorizontal,
                top = layout.screenPaddingHorizontal,
                bottom = 92.dp
            ),
            verticalArrangement = Arrangement.spacedBy(layout.itemSpacing)
        ) {
            item {
                HomeTopBar(
                    isPro = isPro,
                    summary = summary,
                    onSettingsClick = onSettingsClick
                )
            }
            item {
                HomeSearchRow(
                    onSearchClick = onSearchClick,
                    onSortClick = onSortClick,
                    horizontalPadding = 0.dp // Padding is handled by LazyColumn contentPadding now
                )
            }
            item {
                HomeQuickFilters(
                    counts = counts,
                    activeFilter = null,
                    onFilterSelected = onQuickFilterSelected,
                    contentPadding = PaddingValues()
                )
            }

            if (documents.isEmpty()) {
                item {
                    AnimatedVisibility(
                        visible = listVisible,
                        enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 3 }
                    ) {
                        HomeEmptyState(
                            onScanClick = onScanClick,
                            onImportClick = onImportClick
                        )
                    }
                }
            } else {
                item {
                    RecentDocumentsSection(
                        documents = documents.take(5),
                        thumbnailSize = layout.thumbnailSize,
                        cardSpacing = layout.cardSpacing,
                        onViewAllClick = onSearchClick, // Typically view all opens search or list
                        onDocumentClick = onDocumentClick,
                        onDocumentLongClick = onDocumentLongClick,
                        onAction = onDocumentMenuAction
                    )
                }
            }

            if (folders.isNotEmpty() || documents.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(BeamUi.space8))
                    BeamSectionHeader(
                        title = stringResource(R.string.folders)
                    )
                }
                item {
                    HomeFolderRow(
                        name = stringResource(R.string.unfiled_documents),
                        count = unfiledCount,
                        color = MaterialTheme.colorScheme.primary,
                        onClick = onUnfiledClick,
                        onOptionsClick = null
                    )
                }
                items(folders, key = { it.id }) { folder ->
                    HomeFolderRow(
                        name = folder.name,
                        count = folderDocumentCounts[folder.id] ?: 0,
                        color = folderAccentColor(folder.id, MaterialTheme.colorScheme),
                        onClick = { onFolderClick(folder) },
                        onOptionsClick = { onFolderOptionsClick(folder) },
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(durationMillis = 200),
                            placementSpec = tween(durationMillis = 250)
                        )
                    )
                }
                item {
                    NewFolderButton(onClick = { showCreateFolderDialog = true })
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
