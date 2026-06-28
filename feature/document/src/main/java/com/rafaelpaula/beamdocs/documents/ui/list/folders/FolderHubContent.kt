package com.rafaelpaula.beamdocs.documents.ui.list.folders

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MoveToInbox
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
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
    onUnfiledClick: () -> Unit,
    onFolderClick: (FolderItem) -> Unit,
    onFolderOptionsClick: (FolderItem) -> Unit,
    onCreateFolder: (String) -> Unit
) {
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var folderSearchQuery by remember { mutableStateOf("") }
    var isFolderSearchExpanded by remember { mutableStateOf(false) }
    val unfiledName = stringResource(R.string.folders_unfiled_title)
    val hub = remember(documents, folders, reminders, unfiledName) {
        FolderHubUiMapper.map(
            documents = documents,
            folders = folders,
            reminders = reminders,
            unfiledName = unfiledName
        )
    }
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
                    onSearchClick = {
                        isFolderSearchExpanded = true
                    }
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
            Spacer(modifier = Modifier.height(BeamUi.space12))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = BeamUi.listBottomActionPadding),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                if (folderSearchQuery.isBlank()) {
                    item {
                        FolderHubOrganizationCard(
                            onCreateFolderClick = { showCreateFolderDialog = true }
                        )
                    }
                }
                if (filteredItems.isEmpty() && folderSearchQuery.isNotBlank()) {
                    item {
                        FolderHubSearchEmpty(query = folderSearchQuery)
                    }
                } else {
                    folderRows(
                        items = systemItems,
                        onUnfiledClick = onUnfiledClick,
                        onFolderClick = onFolderClick,
                        onFolderOptionsClick = onFolderOptionsClick
                    )
                    if (customItems.isNotEmpty()) {
                        item {
                            FolderHubSectionHeader(text = stringResource(R.string.folders))
                        }
                    }
                    folderRows(
                        items = customItems,
                        onUnfiledClick = onUnfiledClick,
                        onFolderClick = onFolderClick,
                        onFolderOptionsClick = onFolderOptionsClick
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

@Composable
private fun FolderHubHeader(
    onSearchClick: () -> Unit
) {
    val palette = BeamColors.current
    val primaryContent = folderPrimaryContentColor(palette)
    Column {
        val actionTitleAlignmentOffset = -BeamUi.space8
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
        }
    }
}

@Composable
private fun FolderHubSectionHeader(text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = BeamUi.space8, bottom = BeamUi.space4)
    ) {
        Icon(
            imageVector = Icons.Default.Folder,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(BeamUi.iconMd)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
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
        minHeight = if (item.kind == FolderHubItemKind.SYSTEM_UNFILED) {
            BeamUi.documentRowMinHeight + BeamUi.space12
        } else {
            BeamUi.documentRowMinHeight
        },
        modifier = Modifier.fillMaxWidth(),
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
    val folderIconContainer = if (isSystemFolder) palette.premiumCont else palette.primaryCont
    val folderIconContent = if (isSystemFolder) {
        palette.premium
    } else {
        folderAccentContent
    }
    val borderColor = if (isSystemFolder) palette.premium.copy(alpha = 0.45f) else BeamSurface.borderSubtle
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        color = BeamSurface.surfaceRaised,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderHairline, borderColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(BeamUi.folderIconContainer)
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
                        modifier = Modifier.size(BeamUi.iconLg)
                    )
                }
                Spacer(Modifier.width(BeamUi.space12))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                ) {
                    if (isSystemFolder) {
                        Text(
                            text = stringResource(R.string.folders_inbox_label),
                            style = BeamType.caption,
                            fontWeight = FontWeight.Bold,
                            color = palette.premium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.name,
                            style = BeamType.cardTitle,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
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
                                modifier = Modifier.size(BeamUi.iconSm)
                            )
                        }
                    }
                    if (isSystemFolder) {
                        Text(
                            text = stringResource(R.string.folders_unfiled_subtitle),
                            style = BeamType.cardMeta,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = pluralStringResource(
                                R.plurals.folder_document_count,
                                item.documentCount,
                                item.documentCount
                            ),
                            style = BeamType.cardMeta,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(BeamUi.space8))
                FolderHubCountPill(
                    count = item.documentCount,
                    isSystemFolder = isSystemFolder
                )
                if (!isSystemFolder) {
                    Spacer(Modifier.width(BeamUi.space4))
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
private fun FolderHubCountPill(
    count: Int,
    isSystemFolder: Boolean
) {
    val palette = BeamColors.current
    Surface(
        color = if (isSystemFolder) palette.premiumCont else palette.primaryCont,
        contentColor = if (isSystemFolder) palette.premium else folderPrimaryContentColor(palette),
        shape = RoundedCornerShape(BeamRadius.pill)
    ) {
        Box(
            modifier = Modifier
                .widthIn(min = BeamUi.minTouchTarget - BeamUi.space8)
                .height(BeamUi.minTouchTarget - BeamUi.space16)
                .padding(horizontal = BeamUi.space12),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = count.toString(),
                style = BeamType.chipLabel.copy(
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun FolderHubOrganizationCard(
    onCreateFolderClick: () -> Unit
) {
    val palette = BeamColors.current
    Surface(
        color = BeamSurface.surfaceRaised,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderHairline, BeamSurface.borderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.space16, vertical = BeamUi.space20),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                Text(
                    text = stringResource(R.string.folders_organization_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = stringResource(R.string.folders_organization_body),
                    style = BeamType.cardMeta,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                color = palette.primaryPressed,
                contentColor = palette.onPrimary,
                shape = RoundedCornerShape(BeamRadius.lg),
                modifier = Modifier
                    .size(BeamUi.minTouchTarget)
                    .clickable(onClick = onCreateFolderClick)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(R.string.new_folder_title),
                        modifier = Modifier.size(BeamUi.iconMd)
                    )
                }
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

private fun folderPrimaryContentColor(palette: BeamPalette): Color =
    if (palette.isDark) palette.onPrimaryCont else palette.primaryPressed
