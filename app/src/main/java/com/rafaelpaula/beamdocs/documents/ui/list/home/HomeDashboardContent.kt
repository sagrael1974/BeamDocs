package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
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
    val recentHomeDocuments = documents.filter { it.folderId == null }.take(5)
    val summary = if (documents.isNotEmpty()) {
        pluralStringResource(R.plurals.folder_document_count, documents.size, documents.size)
    } else {
        null
    }
    val hasDocuments = documents.isNotEmpty()

    BeamAdaptiveContent { layout ->
        if (!hasDocuments) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(
                        start = layout.screenPaddingHorizontal,
                        end = layout.screenPaddingHorizontal,
                        top = layout.screenPaddingHorizontal,
                        bottom = BeamUi.space24
                    ),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
            ) {
                HomeTopBar(
                    isPro = isPro,
                    summary = summary,
                    onImportClick = onImportClick,
                    onSettingsClick = onSettingsClick
                )
                AnimatedVisibility(
                    visible = listVisible,
                    modifier = Modifier.weight(1f),
                    enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 3 }
                ) {
                    HomeEmptyState(
                        onScanClick = onScanClick,
                        onImportClick = onImportClick
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxHeight(),
                contentPadding = PaddingValues(
                    start = layout.screenPaddingHorizontal,
                    end = layout.screenPaddingHorizontal,
                    top = layout.screenPaddingHorizontal,
                    bottom = 92.dp
                ),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
            ) {
                item {
                    HomeTopBar(
                        isPro = isPro,
                        summary = summary,
                        onImportClick = onImportClick,
                        onSettingsClick = onSettingsClick
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space12)) {
                        HomeSearchRow(
                            onSearchClick = onSearchClick,
                            onSortClick = onSortClick,
                            horizontalPadding = 0.dp // Padding is handled by LazyColumn contentPadding now
                        )
                        HomeQuickFilters(
                            counts = counts,
                            activeFilter = null,
                            onFilterSelected = onQuickFilterSelected,
                            folders = folders,
                            unfiledCount = unfiledCount,
                            onUnfiledClick = onUnfiledClick,
                            onFolderClick = onFolderClick,
                            onNewFolderClick = { showCreateFolderDialog = true },
                            contentPadding = PaddingValues()
                        )
                    }
                }

                item {
                    Spacer(Modifier.height(BeamUi.space8))
                    RecentDocumentsSection(
                        documents = recentHomeDocuments,
                        thumbnailSize = layout.thumbnailSize,
                        cardSpacing = layout.cardSpacing,
                        showViewAll = recentHomeDocuments.size > 3,
                        onViewAllClick = onSearchClick, // Typically view all opens search or list
                        onDocumentClick = onDocumentClick,
                        onDocumentLongClick = onDocumentLongClick,
                        onAction = onDocumentMenuAction
                    )
                }
                item {
                    Spacer(Modifier.height(BeamUi.space4))
                    HomeQuickActionsSection(
                        onImportClick = onImportClick,
                        onNewFolderClick = { showCreateFolderDialog = true },
                        onSignClick = {
                            recentHomeDocuments.firstOrNull()?.let { document ->
                                onDocumentMenuAction(DocumentsAction.SignNow(document.id))
                            }
                        }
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
