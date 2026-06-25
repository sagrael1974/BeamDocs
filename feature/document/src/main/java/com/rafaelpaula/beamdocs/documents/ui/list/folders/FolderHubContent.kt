package com.rafaelpaula.beamdocs.documents.ui.list.folders

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MoveToInbox
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.preferences.FolderViewMode
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSemanticColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.components.CreateFolderDialog
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel

@Composable
fun FolderHubContent(
    documents: List<DocumentUiModel>,
    folders: List<FolderItem>,
    reminders: List<DocumentReminderUiModel>,
    viewMode: FolderViewMode,
    viewModeUserChanged: Boolean,
    onViewModeChange: (FolderViewMode) -> Unit,
    onUnfiledClick: () -> Unit,
    onDocumentClick: (DocumentUiModel) -> Unit,
    onFolderClick: (FolderItem) -> Unit,
    onFolderOptionsClick: (FolderItem) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRequestThumbnail: (Long, String?) -> Unit
) {
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var folderSearchQuery by remember { mutableStateOf("") }
    var isFolderSearchExpanded by remember { mutableStateOf(false) }
    val unfiledName = stringResource(R.string.unfiled_documents)
    val hub = remember(documents, folders, reminders, unfiledName) {
        FolderHubUiMapper.map(
            documents = documents,
            folders = folders,
            reminders = reminders,
            unfiledName = unfiledName
        )
    }
    val useSingleColumn = LocalDensity.current.fontScale >= 1.6f
    val effectiveViewMode = if (useSingleColumn) FolderViewMode.LIST else viewMode
    val showViewToggle = viewModeUserChanged ||
        viewMode == FolderViewMode.GRID ||
        hub.summary.customFolderCount >= MIN_FOLDERS_FOR_FIRST_VIEW_TOGGLE
    val filteredItems = remember(hub.items, folderSearchQuery) {
        val query = folderSearchQuery.trim()
        if (query.isEmpty()) {
            hub.items
        } else {
            hub.items.filter { item -> item.name.contains(query, ignoreCase = true) }
        }
    }
    val systemItems = filteredItems.filter { it.kind == FolderHubItemKind.SYSTEM_UNFILED }
    val customItems = filteredItems.filter { it.kind == FolderHubItemKind.CUSTOM_FOLDER }
    val pinnedItems = customItems.filter { it.isPinned }
    val otherItems = customItems.filterNot { it.isPinned }
    val showPinnedSections = pinnedItems.size >= MIN_PINNED_FOLDERS_FOR_SECTIONS ||
        hub.summary.customFolderCount >= MIN_CUSTOM_FOLDERS_FOR_SECTIONS
    val recentScans = remember(documents) {
        documents.sortedByDescending { it.createdAtMillis }.take(MAX_RECENT_SCANS)
    }

    BeamAdaptiveContent { layout ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = layout.screenPaddingHorizontal,
                    top = layout.screenPaddingHorizontal,
                    end = layout.screenPaddingHorizontal
                )
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space12)) {
                FolderHubHeader(
                    summary = hub.summary,
                    viewMode = viewMode,
                    showViewToggle = showViewToggle,
                    onViewModeChange = onViewModeChange,
                    onSearchClick = {
                        isFolderSearchExpanded = true
                    },
                    onCreateFolderClick = { showCreateFolderDialog = true }
                )
                FolderHubSearchBar(
                    visible = isFolderSearchExpanded,
                    query = folderSearchQuery,
                    onQueryChange = { folderSearchQuery = it },
                    onClose = {
                        folderSearchQuery = ""
                        isFolderSearchExpanded = false
                    }
                )
            }
            if (recentScans.isNotEmpty() && folderSearchQuery.isBlank()) {
                Spacer(modifier = Modifier.height(BeamUi.space12))
                FolderHubRecentScans(
                    documents = recentScans,
                    onDocumentClick = onDocumentClick,
                    onRequestThumbnail = onRequestThumbnail
                )
                Spacer(modifier = Modifier.height(BeamUi.space12))
                FolderHubDivider()
            }
            Spacer(modifier = Modifier.height(BeamUi.space12))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = BeamUi.listBottomActionPadding),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                if (folders.isEmpty() && folderSearchQuery.isBlank()) {
                    item {
                        FolderHubEmptyHint(
                            hasDocuments = documents.isNotEmpty(),
                            onCreateFolderClick = { showCreateFolderDialog = true }
                        )
                    }
                }
                if (filteredItems.isEmpty() && folderSearchQuery.isNotBlank()) {
                    item {
                        FolderHubSearchEmpty(query = folderSearchQuery)
                    }
                } else if (effectiveViewMode == FolderViewMode.GRID) {
                    if (showPinnedSections) {
                        folderCardRows(
                            items = systemItems,
                            onUnfiledClick = onUnfiledClick,
                            onFolderClick = onFolderClick,
                            onFolderOptionsClick = onFolderOptionsClick
                        )
                        item {
                            FolderHubSectionHeader(text = stringResource(R.string.folders_section_pinned))
                        }
                        folderCardRows(
                            items = pinnedItems,
                            onUnfiledClick = onUnfiledClick,
                            onFolderClick = onFolderClick,
                            onFolderOptionsClick = onFolderOptionsClick
                        )
                        if (otherItems.isNotEmpty()) {
                            item {
                                FolderHubSectionHeader(text = stringResource(R.string.folders_section_other))
                            }
                            folderCardRows(
                                items = otherItems,
                                onUnfiledClick = onUnfiledClick,
                                onFolderClick = onFolderClick,
                                onFolderOptionsClick = onFolderOptionsClick
                            )
                        }
                    } else {
                        folderCardRows(
                            items = filteredItems,
                            onUnfiledClick = onUnfiledClick,
                            onFolderClick = onFolderClick,
                            onFolderOptionsClick = onFolderOptionsClick
                        )
                    }
                } else {
                    if (showPinnedSections) {
                        folderRows(
                            items = systemItems,
                            onUnfiledClick = onUnfiledClick,
                            onFolderClick = onFolderClick,
                            onFolderOptionsClick = onFolderOptionsClick
                        )
                        item {
                            FolderHubSectionHeader(text = stringResource(R.string.folders_section_pinned))
                        }
                        folderRows(
                            items = pinnedItems,
                            onUnfiledClick = onUnfiledClick,
                            onFolderClick = onFolderClick,
                            onFolderOptionsClick = onFolderOptionsClick
                        )
                        if (otherItems.isNotEmpty()) {
                            item {
                                FolderHubSectionHeader(text = stringResource(R.string.folders_section_other))
                            }
                            folderRows(
                                items = otherItems,
                                onUnfiledClick = onUnfiledClick,
                                onFolderClick = onFolderClick,
                                onFolderOptionsClick = onFolderOptionsClick
                            )
                        }
                    } else {
                        folderRows(
                            items = filteredItems,
                            onUnfiledClick = onUnfiledClick,
                            onFolderClick = onFolderClick,
                            onFolderOptionsClick = onFolderOptionsClick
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

private fun androidx.compose.foundation.lazy.LazyListScope.folderRows(
    items: List<FolderHubItemUiModel>,
    onUnfiledClick: () -> Unit,
    onFolderClick: (FolderItem) -> Unit,
    onFolderOptionsClick: (FolderItem) -> Unit
) {
    items(
        items = items,
        key = { item -> item.kind.name + (item.folder?.id ?: 0L) }
    ) { item ->
        FolderHubRow(
            item = item,
            onClick = {
                if (item.kind == FolderHubItemKind.SYSTEM_UNFILED) {
                    onUnfiledClick()
                } else {
                    item.folder?.let(onFolderClick)
                }
            },
            onOptionsClick = { item.folder?.let(onFolderOptionsClick) }
        )
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.folderCardRows(
    items: List<FolderHubItemUiModel>,
    onUnfiledClick: () -> Unit,
    onFolderClick: (FolderItem) -> Unit,
    onFolderOptionsClick: (FolderItem) -> Unit
) {
    items(
        items = items.chunked(2),
        key = { row -> row.joinToString(":") { item -> item.kind.name + (item.folder?.id ?: 0L) } }
    ) { rowItems ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            rowItems.forEach { item ->
                FolderHubCard(
                    item = item,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        if (item.kind == FolderHubItemKind.SYSTEM_UNFILED) {
                            onUnfiledClick()
                        } else {
                            item.folder?.let(onFolderClick)
                        }
                    },
                    onOptionsClick = { item.folder?.let(onFolderOptionsClick) }
                )
            }
            if (rowItems.size == 1) {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun FolderHubHeader(
    summary: FolderHubSummaryUiModel,
    viewMode: FolderViewMode,
    showViewToggle: Boolean,
    onViewModeChange: (FolderViewMode) -> Unit,
    onSearchClick: () -> Unit,
    onCreateFolderClick: () -> Unit
) {
    val palette = BeamColors.current
    val primaryContent = folderPrimaryContentColor(palette)
    val folderSummary = pluralStringResource(
        R.plurals.folder_count,
        summary.customFolderCount,
        summary.customFolderCount
    )
    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
        val actionTitleAlignmentOffset = (-8).dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = stringResource(R.string.folders),
                style = BeamScreenTitleStyle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onSearchClick,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = palette.primaryCont,
                    contentColor = primaryContent
                ),
                modifier = Modifier
                    .offset(y = actionTitleAlignmentOffset)
                    .size(BeamUi.minTouchTarget)
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = stringResource(R.string.folder_search_placeholder)
                )
            }
            AnimatedVisibility(visible = showViewToggle) {
                IconButton(
                    onClick = {
                        onViewModeChange(
                            if (viewMode == FolderViewMode.LIST) FolderViewMode.GRID else FolderViewMode.LIST
                        )
                    },
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = BeamSurface.surfaceRaised,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier
                        .offset(y = actionTitleAlignmentOffset)
                        .size(BeamUi.minTouchTarget)
                ) {
                    Icon(
                        imageVector = if (viewMode == FolderViewMode.LIST) Icons.Default.GridView else Icons.Default.ViewAgenda,
                        contentDescription = stringResource(folderViewToggleContentDescription(viewMode))
                    )
                }
            }
            IconButton(
                onClick = onCreateFolderClick,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = palette.primaryCont,
                    contentColor = primaryContent
                ),
                modifier = Modifier
                    .offset(y = actionTitleAlignmentOffset)
                    .size(BeamUi.minTouchTarget)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = stringResource(R.string.new_folder_title),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Text(
            text = folderSummary,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FolderHubSectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = BeamUi.space4)
    )
}

@Composable
private fun FolderHubRecentScans(
    documents: List<DocumentUiModel>,
    onDocumentClick: (DocumentUiModel) -> Unit,
    onRequestThumbnail: (Long, String?) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
        Text(
            text = stringResource(R.string.folders_recent_scans),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
            contentPadding = PaddingValues(end = BeamUi.space4)
        ) {
            items(
                items = documents,
                key = { document -> document.id }
            ) { document ->
                FolderHubRecentScanCard(
                    document = document,
                    onClick = { onDocumentClick(document) },
                    onRequestThumbnail = onRequestThumbnail
                )
            }
        }
    }
}

@Composable
private fun FolderHubRecentScanCard(
    document: DocumentUiModel,
    onClick: () -> Unit,
    onRequestThumbnail: (Long, String?) -> Unit
) {
    LaunchedEffect(document.id, document.thumbnailRef, document.thumbnailUri) {
        onRequestThumbnail(document.id, document.thumbnailRef)
    }

    Surface(
        modifier = Modifier
            .width(FolderRecentScanCardWidth)
            .clickable(onClick = onClick),
        color = BeamSurface.surfaceRaised,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderHairline, BeamSurface.borderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(BeamUi.space4),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            FolderHubRecentPdfPreview(
                document = document,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = document.displayName,
                style = BeamType.cardMeta,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = document.formattedDate,
                style = BeamType.cardMeta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FolderHubRecentPdfPreview(
    document: DocumentUiModel,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.aspectRatio(FolderRecentPdfAspectRatio),
        color = BeamSurface.surface,
        shape = RoundedCornerShape(BeamRadius.md),
        border = BorderStroke(BeamUi.borderHairline, BeamSurface.borderSubtle)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (document.thumbnailUri != null) {
                SubcomposeAsyncImage(
                    model = document.thumbnailUri,
                    contentDescription = stringResource(R.string.cd_document_thumbnail),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = {
                        FolderHubRecentPdfPlaceholder()
                    },
                    error = {
                        FolderHubRecentPdfPlaceholder()
                    }
                )
            } else {
                FolderHubRecentPdfPlaceholder()
            }
            FolderHubPdfBadge(modifier = Modifier.align(Alignment.TopEnd))
            if (document.isSignedCopy) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(BeamUi.space4)
                        .size(12.dp)
                        .clip(RoundedCornerShape(BeamRadius.pill))
                        .background(BeamSemanticColors.signature)
                        .border(BeamUi.borderThin, BeamSurface.surface, RoundedCornerShape(BeamRadius.pill))
                )
            }
        }
    }
}

@Composable
private fun FolderHubRecentPdfPlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BeamSurface.surfaceRaised),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Description,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(BeamUi.iconLg)
        )
    }
}

@Composable
private fun FolderHubPdfBadge(modifier: Modifier = Modifier) {
    val palette = BeamColors.current
    Surface(
        modifier = modifier.padding(BeamUi.space4),
        color = palette.badgePdfContainer,
        contentColor = palette.badgePdfContent,
        shape = RoundedCornerShape(BeamRadius.xs),
        border = BorderStroke(BeamUi.borderThin, palette.badgePdfContent.copy(alpha = 0.22f))
    ) {
        Text(
            text = "PDF",
            style = BeamType.caption,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(
                horizontal = BeamUi.space4,
                vertical = BeamUi.compactBadgePaddingVertical
            )
        )
    }
}

@Composable
private fun FolderHubDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(BeamUi.borderHairline)
            .background(BeamSurface.borderSubtle)
    )
}

@Composable
private fun FolderHubSearchBar(
    visible: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(visible) {
        if (visible) focusRequester.requestFocus()
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(BeamUi.inputHeight)
                .clip(RoundedCornerShape(BeamRadius.pill))
                .background(BeamSurface.surfaceRaised)
                .padding(start = BeamUi.space16, end = BeamUi.space4),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(BeamUi.iconMd)
            )
            Spacer(modifier = Modifier.width(BeamUi.space12))
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester),
                singleLine = true,
                textStyle = BeamType.buttonLabel.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            Text(
                                text = stringResource(R.string.folder_search_placeholder),
                                style = BeamType.buttonLabel,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                }
            )
            IconButton(onClick = onClose, modifier = Modifier.size(BeamUi.minTouchTarget)) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.cd_search_clear),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
            }
        }
    }
}

@Composable
private fun FolderHubRow(
    item: FolderHubItemUiModel,
    onClick: () -> Unit,
    onOptionsClick: () -> Unit
) {
    FolderHubItemSurface(
        item = item,
        minHeight = 68.dp,
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        onOptionsClick = onOptionsClick
    )
}

@Composable
private fun FolderHubCard(
    item: FolderHubItemUiModel,
    modifier: Modifier,
    onClick: () -> Unit,
    onOptionsClick: () -> Unit
) {
    FolderHubItemSurface(
        item = item,
        minHeight = 122.dp,
        modifier = modifier,
        onClick = onClick,
        onOptionsClick = onOptionsClick
    )
}

@Composable
private fun FolderHubItemSurface(
    item: FolderHubItemUiModel,
    minHeight: Dp,
    modifier: Modifier,
    onClick: () -> Unit,
    onOptionsClick: () -> Unit
) {
    val isSystemFolder = item.kind == FolderHubItemKind.SYSTEM_UNFILED
    val isPinned = item.isPinned && !isSystemFolder
    val palette = BeamColors.current
    val folderAccentContent = folderPrimaryContentColor(palette)
    val folderIconContainer = if (isSystemFolder) palette.surfaceMuted else palette.primaryCont
    val folderIconContent = if (isSystemFolder) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        folderAccentContent
    }
    val documentMeta = folderDocumentMetaText(
        item = item,
        isSystemFolder = isSystemFolder,
        isPinned = isPinned
    )
    Surface(
        modifier = modifier
            .heightIn(min = minHeight)
            .clickable(onClick = onClick),
        color = BeamSurface.surfaceRaised,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderHairline, BeamSurface.borderSubtle)
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(BeamRadius.lg))
                        .background(folderIconContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            isSystemFolder -> Icons.Default.MoveToInbox
                            item.documentCount > 0 -> Icons.Default.FolderOpen
                            else -> Icons.Default.Folder
                        },
                        contentDescription = null,
                        tint = folderIconContent,
                        modifier = Modifier.size(BeamUi.iconMd)
                    )
                }
                Spacer(Modifier.width(BeamUi.space12))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.name,
                            style = BeamType.cardTitle,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isPinned) {
                            Spacer(Modifier.width(BeamUi.space8))
                            Icon(
                                imageVector = Icons.Default.PushPin,
                                contentDescription = stringResource(R.string.folder_pinned),
                                tint = folderAccentContent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    FolderHubDocumentMetaText(
                        text = documentMeta,
                        isPinned = isPinned
                    )
                    if (item.pendingSignatureCount > 0) {
                        FolderHubPendingSignatureBadge()
                    }
                }
                if (!isSystemFolder) {
                    IconButton(
                        onClick = onOptionsClick,
                        modifier = Modifier.size(BeamUi.minTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = stringResource(R.string.cd_folder_options)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderHubPendingSignatureBadge() {
    val palette = BeamColors.current
    Surface(
        color = palette.badgePendingContainer,
        contentColor = palette.badgePendingContent,
        shape = RoundedCornerShape(BeamRadius.xs),
        border = BorderStroke(BeamUi.borderHairline, palette.badgePendingContent.copy(alpha = 0.22f))
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = BeamUi.space8,
                vertical = BeamUi.compactBadgePaddingVertical
            ),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space4),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Draw,
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = stringResource(R.string.pending_signature_status),
                style = BeamType.caption,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun folderDocumentMetaText(
    item: FolderHubItemUiModel,
    isSystemFolder: Boolean,
    isPinned: Boolean
): String {
    val countText = if (item.documentCount == 0) {
        stringResource(R.string.empty_folder_short)
    } else {
        pluralStringResource(
            R.plurals.folder_document_count,
            item.documentCount,
            item.documentCount
        )
    }
    return when {
        isSystemFolder -> stringResource(R.string.unfiled_folder_meta)
        isPinned -> stringResource(R.string.folder_pinned_meta, countText)
        else -> countText
    }
}

@Composable
private fun FolderHubDocumentMetaText(
    text: String,
    isPinned: Boolean
) {
    if (isPinned) {
        val pinnedLabel = stringResource(R.string.folder_pinned)
        val styledText = buildAnnotatedString {
            if (text.startsWith(pinnedLabel)) {
                withStyle(SpanStyle(fontWeight = FontWeight.Medium)) {
                    append(pinnedLabel)
                }
                append(text.removePrefix(pinnedLabel))
            } else {
                append(text)
            }
        }
        Text(
            text = styledText,
            style = BeamType.cardMeta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    } else {
        Text(
            text = text,
            style = BeamType.cardMeta,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FolderHubEmptyHint(
    hasDocuments: Boolean,
    onCreateFolderClick: () -> Unit
) {
    Surface(
        color = BeamColors.current.surfaceMuted,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderHairline, BeamSurface.borderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(BeamUi.space16),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            Text(
                text = stringResource(R.string.folders_empty_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(
                    if (hasDocuments) R.string.folders_empty_body_with_documents
                    else R.string.folders_empty_body
                ),
                style = BeamType.cardMeta,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                color = BeamColors.current.primaryPressed,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(BeamRadius.md),
                modifier = Modifier.clickable(onClick = onCreateFolderClick)
            ) {
                Text(
                    text = stringResource(R.string.new_folder_title),
                    style = BeamType.buttonLabel,
                    modifier = Modifier.padding(horizontal = BeamUi.space16, vertical = BeamUi.space8)
                )
            }
        }
    }
}

@Composable
private fun FolderHubSearchEmpty(query: String) {
    Surface(
        color = BeamColors.current.surfaceMuted,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderHairline, BeamSurface.borderSubtle)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(BeamUi.space16),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            Text(
                text = stringResource(R.string.folders_search_empty_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.folders_search_empty_body, query),
                style = BeamType.cardMeta,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun folderViewToggleContentDescription(viewMode: FolderViewMode): Int =
    if (viewMode == FolderViewMode.LIST) R.string.cd_folder_view_grid else R.string.cd_folder_view_list

private fun folderPrimaryContentColor(palette: BeamPalette): Color =
    if (palette.isDark) palette.onPrimaryCont else palette.primaryPressed

private const val MIN_FOLDERS_FOR_FIRST_VIEW_TOGGLE = 2
private const val MIN_PINNED_FOLDERS_FOR_SECTIONS = 3
private const val MIN_CUSTOM_FOLDERS_FOR_SECTIONS = 8
private const val MAX_RECENT_SCANS = 5
private val FolderRecentScanCardWidth = 112.dp
private const val FolderRecentPdfAspectRatio = 0.72f
