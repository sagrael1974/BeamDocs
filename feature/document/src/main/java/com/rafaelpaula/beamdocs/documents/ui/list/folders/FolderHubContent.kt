package com.rafaelpaula.beamdocs.documents.ui.list.folders

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MoveToInbox
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.vector.ImageVector
import com.rafaelpaula.beamdocs.core.preferences.FolderViewMode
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
import java.util.Locale

@Composable
fun FolderHubContent(
    documents: List<DocumentUiModel>,
    folders: List<FolderItem>,
    reminders: List<DocumentReminderUiModel>,
    folderViewMode: FolderViewMode,
    onUnfiledClick: () -> Unit,
    onFolderClick: (FolderItem) -> Unit,
    onFolderOptionsClick: (FolderItem) -> Unit,
    onFolderViewModeChange: (FolderViewMode) -> Unit,
    onCreateFolder: (String) -> Unit
) {
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var folderSearchQuery by remember { mutableStateOf("") }
    var folderSort by rememberSaveable { mutableStateOf(FolderUiSort.NEWEST) }
    val unfiledName = stringResource(R.string.folders_unfiled_title)
    val hub = remember(documents, folders, reminders, unfiledName) {
        FolderHubUiMapper.map(
            documents = documents,
            folders = folders,
            reminders = reminders,
            unfiledName = unfiledName
        )
    }
    val systemUnfiled = remember(hub.items) {
        hub.items.firstOrNull { it.kind == FolderHubItemKind.SYSTEM_UNFILED }
    }
    val customItems = remember(hub.items) {
        hub.items.filter { it.kind == FolderHubItemKind.CUSTOM_FOLDER }
    }
    val query = folderSearchQuery.trim()
    val showUnfiled = remember(systemUnfiled, query) {
        systemUnfiled != null && (query.isBlank() || systemUnfiled.name.contains(query, ignoreCase = true))
    }
    val visibleCustomItems = remember(customItems, query, folderSort) {
        val filtered = if (query.isBlank()) {
            customItems
        } else {
            customItems.filter { item -> item.name.contains(query, ignoreCase = true) }
        }
        sortFolderCards(filtered, folderSort)
    }
    val hasSearchResults = showUnfiled || visibleCustomItems.isNotEmpty()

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
                    onCreateFolderClick = { showCreateFolderDialog = true }
                )
                FolderHubSearchBar(
                    query = folderSearchQuery,
                    onQueryChange = { folderSearchQuery = it },
                    onClose = {
                        folderSearchQuery = ""
                    }
                )
            }
            Spacer(modifier = Modifier.height(BeamUi.space12))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(bottom = BeamUi.listBottomActionPadding)
            ) {
                if (!hasSearchResults && query.isNotBlank()) {
                    item {
                        FolderHubSearchEmpty(query = folderSearchQuery)
                    }
                } else {
                    if (showUnfiled && systemUnfiled != null) {
                        item(key = "system_unfiled") {
                            FolderHubRow(
                                item = systemUnfiled,
                                onClick = onUnfiledClick,
                                onOptionsClick = {}
                            )
                        }
                        item { Spacer(modifier = Modifier.height(BeamUi.space32)) }
                    }
                    item {
                        FolderHubSectionHeader(
                            sort = folderSort,
                            viewMode = folderViewMode,
                            onSortChange = { folderSort = it },
                            onViewModeChange = onFolderViewModeChange
                        )
                    }
                    if (visibleCustomItems.isEmpty()) {
                        item {
                            FolderHubSearchEmpty(query = folderSearchQuery)
                        }
                    } else if (folderViewMode == FolderViewMode.GRID) {
                        gridFolderRows(
                            items = visibleCustomItems,
                            onFolderClick = onFolderClick,
                            onFolderOptionsClick = onFolderOptionsClick
                        )
                    } else {
                        folderRows(
                            items = visibleCustomItems,
                            onFolderClick = onFolderClick,
                            onFolderOptionsClick = onFolderOptionsClick
                        )
                    }
                    item(key = "local_trust_hint") {
                        FolderHubTrustHint()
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
                item.folder?.let(onFolderClick)
            },
            onOptionsClick = { item.folder?.let(onFolderOptionsClick) }
        )
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.gridFolderRows(
    items: List<FolderHubItemUiModel>,
    onFolderClick: (FolderItem) -> Unit,
    onFolderOptionsClick: (FolderItem) -> Unit
) {
    items(
        items = items.chunked(2),
        key = { rowItems -> rowItems.joinToString(separator = "_") { (it.folder?.id ?: 0L).toString() } }
    ) { rowItems ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            rowItems.forEach { item ->
                FolderHubGridCard(
                    item = item,
                    onClick = { item.folder?.let(onFolderClick) },
                    onOptionsClick = { item.folder?.let(onFolderOptionsClick) },
                    modifier = Modifier.weight(1f)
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
    onCreateFolderClick: () -> Unit
) {
    val palette = BeamColors.current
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
            Surface(
                onClick = onCreateFolderClick,
                color = Color.Transparent,
                contentColor = palette.primary,
                shape = RoundedCornerShape(BeamRadius.pill),
                modifier = Modifier
                    .offset(y = actionTitleAlignmentOffset)
                    .heightIn(min = BeamUi.minTouchTarget)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = BeamUi.space8),
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space4),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(BeamUi.iconSm)
                    )
                    Text(
                        text = stringResource(R.string.new_folder_title),
                        style = BeamType.buttonLabel,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FolderHubSectionHeader(
    sort: FolderUiSort,
    viewMode: FolderViewMode,
    onSortChange: (FolderUiSort) -> Unit,
    onViewModeChange: (FolderViewMode) -> Unit
) {
    Column {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = BeamUi.space8),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = BeamUi.minTouchTarget)
                    .semantics { heading() },
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FolderHubSortMenu(
                    sort = sort,
                    onSortChange = onSortChange
                )
                Text(
                    text = stringResource(R.string.folders_your_folders_section).uppercase(Locale.getDefault()),
                    style = BeamType.caption,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FolderHubViewModeButton(
                viewMode = viewMode,
                onViewModeChange = onViewModeChange
            )
        }
        HorizontalDivider(color = BeamColors.current.borderSoft)
    }
}

@Composable
private fun FolderHubSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(BeamUi.inputHeight)
            .clip(RoundedCornerShape(BeamRadius.xl))
            .background(BeamSurface.surfaceRaised)
            .padding(start = BeamUi.space12, end = BeamUi.space4),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(BeamUi.iconMd)
        )
        Spacer(modifier = Modifier.width(BeamUi.space8))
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
                            text = stringResource(R.string.search_placeholder),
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
        if (query.isNotEmpty()) {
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
private fun FolderHubViewModeButton(
    viewMode: FolderViewMode,
    onViewModeChange: (FolderViewMode) -> Unit
) {
    val nextMode = if (viewMode == FolderViewMode.LIST) FolderViewMode.GRID else FolderViewMode.LIST
    val contentDescription = stringResource(
        if (nextMode == FolderViewMode.GRID) {
            R.string.cd_folder_view_grid
        } else {
            R.string.cd_folder_view_list
        }
    )
    Surface(
        onClick = { onViewModeChange(nextMode) },
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = RoundedCornerShape(BeamRadius.md),
        modifier = Modifier
            .size(BeamUi.minTouchTarget)
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (nextMode == FolderViewMode.GRID) {
                    Icons.Default.GridView
                } else {
                    Icons.AutoMirrored.Filled.List
                },
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconMd)
            )
        }
    }
}

@Composable
private fun FolderHubSortMenu(
    sort: FolderUiSort,
    onSortChange: (FolderUiSort) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { expanded = true },
            color = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            shape = RoundedCornerShape(BeamRadius.md),
            modifier = Modifier.size(BeamUi.minTouchTarget)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Sort,
                    contentDescription = stringResource(sort.labelRes()),
                    modifier = Modifier.size(BeamUi.iconMd)
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            FolderUiSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(text = stringResource(option.labelRes())) },
                    onClick = {
                        onSortChange(option)
                        expanded = false
                    }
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
    FolderHubListRow(
        item = item,
        onClick = onClick,
        onOptionsClick = onOptionsClick
    )
}

@Composable
private fun FolderHubGridCard(
    item: FolderHubItemUiModel,
    onClick: () -> Unit,
    onOptionsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FolderHubItemSurface(
        item = item,
        minHeight = BeamUi.documentRowMinHeight + BeamUi.space32,
        modifier = modifier,
        onClick = onClick,
        onOptionsClick = onOptionsClick,
        grid = true
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderHubListRow(
    item: FolderHubItemUiModel,
    onClick: () -> Unit,
    onOptionsClick: () -> Unit
) {
    val documentCountLabel = pluralStringResource(
        R.plurals.folder_document_count,
        item.documentCount,
        item.documentCount
    )
    val pinnedLabel = stringResource(R.string.folder_pinned)
    val folderOptionsLabel = stringResource(R.string.cd_folder_options)
    val isSystemFolder = item.kind == FolderHubItemKind.SYSTEM_UNFILED
    val isPinned = item.isPinned && !isSystemFolder
    val rowDescription = buildString {
        append(item.name)
        if (isSystemFolder || item.documentCount > 0) {
            append(". ")
            append(documentCountLabel)
        }
        if (isPinned) {
            append(". ")
            append(pinnedLabel)
        }
    }
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.documentRowMinHeight + BeamUi.space8)
                .combinedClickable(
                    role = Role.Button,
                    onClick = onClick
                )
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = rowDescription
                }
                .padding(vertical = BeamUi.space8),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val folderVisual = rememberFolderVisual(item)
            FolderHubIconBox(
                item = item,
                containerColor = folderVisual.containerColor,
                contentColor = folderVisual.contentColor,
                icon = folderVisual.icon,
                modifier = Modifier.clearAndSetSemantics {}
            )
            Spacer(Modifier.width(BeamUi.space12))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.name,
                        style = BeamType.cardTitle,
                        fontWeight = FontWeight.Bold,
                        color = if (isSystemFolder) {
                            folderVisual.contentColor
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isPinned) {
                        Spacer(Modifier.width(BeamUi.space6))
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = null,
                            tint = folderVisual.contentColor,
                            modifier = Modifier
                                .size(BeamUi.iconSm)
                                .clearAndSetSemantics {}
                        )
                    }
                }
                if (isSystemFolder || item.documentCount > 0) {
                    Text(
                        text = if (isSystemFolder) {
                            stringResource(R.string.folders_unfiled_subtitle)
                        } else {
                            documentCountLabel
                        },
                        style = BeamType.cardMeta,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (isSystemFolder) {
                Spacer(Modifier.width(BeamUi.space8))
                FolderHubCountPill(
                    count = item.documentCount,
                    isSystemFolder = true,
                    modifier = Modifier.clearAndSetSemantics {}
                )
            } else {
                IconButton(
                    onClick = onOptionsClick,
                    modifier = Modifier
                        .size(BeamUi.minTouchTarget)
                        .semantics {
                            role = Role.Button
                            contentDescription = folderOptionsLabel
                        }
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        HorizontalDivider(color = BeamColors.current.borderSoft)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderHubItemSurface(
    item: FolderHubItemUiModel,
    minHeight: Dp,
    modifier: Modifier,
    onClick: () -> Unit,
    onOptionsClick: () -> Unit,
    grid: Boolean = false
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
    val documentCountLabel = pluralStringResource(
        R.plurals.folder_document_count,
        item.documentCount,
        item.documentCount
    )
    val pinnedLabel = stringResource(R.string.folder_pinned)
    val cardDescription = buildString {
        append(item.name)
        append(". ")
        append(documentCountLabel)
        if (isPinned) {
            append(". ")
            append(pinnedLabel)
        }
    }
    Surface(
        modifier = modifier
            .combinedClickable(
                role = Role.Button,
                onClick = onClick
            )
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = cardDescription
            },
        color = BeamSurface.surfaceRaised,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = BorderStroke(BeamUi.borderHairline, borderColor)
    ) {
        if (grid) {
            FolderHubGridCardContent(
                item = item,
                isPinned = isPinned,
                folderIconContainer = folderIconContainer,
                folderIconContent = folderIconContent,
                folderAccentContent = folderAccentContent,
                documentCountLabel = documentCountLabel,
                minHeight = minHeight,
                onOptionsClick = onOptionsClick
            )
        } else {
            FolderHubRowContent(
                item = item,
                isSystemFolder = isSystemFolder,
                isPinned = isPinned,
                folderIconContainer = folderIconContainer,
                folderIconContent = folderIconContent,
                folderAccentContent = folderAccentContent,
                documentCountLabel = documentCountLabel,
                minHeight = minHeight,
                onOptionsClick = onOptionsClick
            )
        }
    }
}

@Composable
private fun FolderHubRowContent(
    item: FolderHubItemUiModel,
    isSystemFolder: Boolean,
    isPinned: Boolean,
    folderIconContainer: Color,
    folderIconContent: Color,
    folderAccentContent: Color,
    documentCountLabel: String,
    minHeight: Dp,
    onOptionsClick: () -> Unit
) {
    val folderOptionsLabel = stringResource(R.string.cd_folder_options)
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
            FolderHubIconBox(
                item = item,
                containerColor = folderIconContainer,
                contentColor = folderIconContent,
                modifier = Modifier.clearAndSetSemantics {}
            )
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
                        color = BeamColors.current.premium,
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
                            contentDescription = null,
                            tint = folderAccentContent,
                            modifier = Modifier
                                .size(BeamUi.iconSm)
                                .clearAndSetSemantics {}
                        )
                    }
                }
                Text(
                    text = if (isSystemFolder) {
                        stringResource(R.string.folders_unfiled_subtitle)
                    } else {
                        documentCountLabel
                    },
                    style = BeamType.cardMeta,
                    color = if (isSystemFolder) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(BeamUi.space8))
            FolderHubCountPill(
                count = item.documentCount,
                isSystemFolder = isSystemFolder,
                modifier = Modifier.clearAndSetSemantics {}
            )
            if (!isSystemFolder) {
                Spacer(Modifier.width(BeamUi.space4))
                IconButton(
                    onClick = onOptionsClick,
                    modifier = Modifier
                        .size(BeamUi.minTouchTarget)
                        .semantics {
                            role = Role.Button
                            contentDescription = folderOptionsLabel
                        }
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = null
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderHubGridCardContent(
    item: FolderHubItemUiModel,
    isPinned: Boolean,
    folderIconContainer: Color,
    folderIconContent: Color,
    folderAccentContent: Color,
    documentCountLabel: String,
    minHeight: Dp,
    onOptionsClick: () -> Unit
) {
    val folderOptionsLabel = stringResource(R.string.cd_folder_options)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .padding(BeamUi.space12),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            FolderHubIconBox(
                item = item,
                containerColor = folderIconContainer,
                contentColor = folderIconContent,
                modifier = Modifier.clearAndSetSemantics {}
            )
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = onOptionsClick,
                modifier = Modifier
                    .size(BeamUi.minTouchTarget)
                    .semantics {
                        role = Role.Button
                        contentDescription = folderOptionsLabel
                    }
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = null
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.name,
                    style = BeamType.cardTitle,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isPinned) {
                    Spacer(Modifier.width(BeamUi.space4))
                    Icon(
                        imageVector = Icons.Default.PushPin,
                        contentDescription = null,
                        tint = folderAccentContent,
                        modifier = Modifier
                            .size(BeamUi.iconSm)
                            .clearAndSetSemantics {}
                    )
                }
            }
            Text(
                text = documentCountLabel,
                style = BeamType.cardMeta,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FolderHubIconBox(
    item: FolderHubItemUiModel,
    containerColor: Color,
    contentColor: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(BeamUi.folderIconContainer)
            .clip(RoundedCornerShape(BeamRadius.lg))
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon ?: when {
                item.kind == FolderHubItemKind.SYSTEM_UNFILED -> Icons.Default.MoveToInbox
                item.documentCount > 0 -> Icons.Default.FolderOpen
                else -> Icons.Default.Folder
            },
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(BeamUi.iconLg)
        )
    }
}

@Composable
private fun rememberFolderVisual(item: FolderHubItemUiModel): FolderVisual {
    val palette = BeamColors.current
    val normalizedName = remember(item.name) { item.name.lowercase(Locale.getDefault()) }
    val icon = when {
        item.kind == FolderHubItemKind.SYSTEM_UNFILED -> Icons.Default.MoveToInbox
        normalizedName.contains("finans") ||
            normalizedName.contains("finance") ||
            normalizedName.contains("bank") -> Icons.Default.AccountBalance
        normalizedName.contains("dom") ||
            normalizedName.contains("home") -> Icons.Default.HomeWork
        normalizedName.contains("zdrow") ||
            normalizedName.contains("health") ||
            normalizedName.contains("medical") -> Icons.Default.MedicalServices
        normalizedName.contains("ubez") ||
            normalizedName.contains("insur") -> Icons.Default.VerifiedUser
        item.documentCount > 0 -> Icons.Default.FolderOpen
        else -> Icons.Default.Folder
    }
    val isSystemFolder = item.kind == FolderHubItemKind.SYSTEM_UNFILED
    return FolderVisual(
        icon = icon,
        containerColor = if (isSystemFolder) {
            palette.premiumCont.copy(alpha = if (palette.isDark) 0.35f else 1f)
        } else if (palette.isDark) {
            Color(0xFF1E293B)
        } else {
            palette.surfaceMuted
        },
        contentColor = if (isSystemFolder) {
            palette.premium
        } else if (palette.isDark) {
            Color(0xFFF0F6FC)
        } else {
            MaterialTheme.colorScheme.onSurface
        }
    )
}

private data class FolderVisual(
    val icon: ImageVector,
    val containerColor: Color,
    val contentColor: Color
)

@Composable
private fun FolderHubCountPill(
    count: Int,
    isSystemFolder: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    Surface(
        modifier = modifier,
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
private fun FolderHubTrustHint() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = BeamUi.space32, bottom = BeamUi.space20),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(BeamUi.iconMd)
                .clearAndSetSemantics {}
        )
        Text(
            text = stringResource(R.string.folders_local_trust_hint).uppercase(Locale.getDefault()),
            style = BeamType.caption,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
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

private fun FolderUiSort.labelRes(): Int =
    when (this) {
        FolderUiSort.NEWEST -> R.string.folder_sort_newest
        FolderUiSort.OLDEST -> R.string.folder_sort_oldest
        FolderUiSort.NAME_ASC -> R.string.folder_sort_name_asc
    }
