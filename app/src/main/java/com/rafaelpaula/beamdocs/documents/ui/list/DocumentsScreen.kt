package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.components.*
import com.rafaelpaula.beamdocs.scanner.ui.ScanUiState


// ─────────────────────────────────────────────
// Screen – pure stateless Composable
// ─────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentsScreen(
    uiState: DocumentsUiState,
    scanState: ScanUiState,
    isPro: Boolean,
    remainingScanPages: Int,
    scanPageLimit: Int,
    sortOrder: SortOrder,
    searchQuery: String,
    selectedIds: Set<Long>,
    currentFilter: FolderFilter,
    categoryFilter: String?,
    quickFilter: QuickFilter?,
    folders: List<FolderItem>,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onAction: (DocumentsAction) -> Unit
) {


    var showSortDialog by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var showAddSheet by remember { mutableStateOf(false) }
    var showBulkActionSheet by remember { mutableStateOf(false) }
    var isSearchMode by remember { mutableStateOf(searchQuery.isNotEmpty()) }
    
    val isSelectionMode = selectedIds.isNotEmpty()
    val showHomeDashboard = uiState is DocumentsUiState.Success &&
        !isSearchMode &&
        !isSelectionMode &&
        currentFilter is FolderFilter.All &&
        categoryFilter == null &&
        quickFilter == null

    LaunchedEffect(selectedIds.size) {
        showBulkActionSheet = selectedIds.isNotEmpty()
    }

    Scaffold(
        topBar = {
            if (showHomeDashboard || uiState is DocumentsUiState.Empty) {
                // Dashboard and first-start states render their own brand/header.
            } else if (isSelectionMode) {
                SelectionTopAppBar(
                    selectedCount = selectedIds.size,
                    onClearSelection = { onAction(DocumentsAction.ClearSelection) }
                )
            } else if (isSearchMode) {
                SearchTopAppBar(
                    query = searchQuery,
                    onQueryChange = { onAction(DocumentsAction.SearchQueryChanged(it)) },
                    onClose = {
                        isSearchMode = false
                        onAction(DocumentsAction.SearchQueryChanged(""))
                    }
                )
            } else {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (isPro) {
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                                    shape = RoundedCornerShape(4.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                                ) {
                                    Text(
                                        text = "PRO",
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { isSearchMode = true }) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = stringResource(R.string.search_documents_pro),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                        IconButton(onClick = { onAction(DocumentsAction.SettingsClick) }) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = stringResource(R.string.settings),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }
        },
        floatingActionButton = {
            if (uiState !is DocumentsUiState.Empty && !isSelectionMode) {
                FloatingActionButton(
                    onClick = { showAddSheet = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = CircleShape,
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 3.dp,
                        pressedElevation = 5.dp,
                        focusedElevation = 3.dp,
                        hoveredElevation = 4.dp
                    )
                ) {
                        Icon(
                            imageVector = Icons.Default.CameraAlt,
                            contentDescription = stringResource(R.string.cd_add_document),
                            modifier = Modifier.size(28.dp)
                        )
                }
            }
        },
        containerColor = if (uiState is DocumentsUiState.Empty) Color(0xFF050B10) else MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Crossfade(targetState = uiState, label = "ui_state_crossfade") { state ->
                when (state) {
                    is DocumentsUiState.Loading -> LoadingContent()
                    is DocumentsUiState.Empty ->
                        EmptyContent(
                            isPro = isPro,
                            onSearchClick = { isSearchMode = true },
                            onSettingsClick = { onAction(DocumentsAction.SettingsClick) },
                            onScanClick = { onAction(DocumentsAction.ScanClick) },
                            onImportClick = { onAction(DocumentsAction.ImportPdfClick) }
                        )
                    is DocumentsUiState.Success ->
                        if (showHomeDashboard) {
                            HomeDashboardContent(
                                documents = state.documents,
                                folders = folders,
                                isPro = isPro,
                                onSearchClick = { isSearchMode = true },
                                onSettingsClick = { onAction(DocumentsAction.SettingsClick) },
                                onDocumentClick = { onAction(DocumentsAction.DocumentClick(it.id)) },
                                onDocumentLongClick = { onAction(DocumentsAction.ToggleSelection(it.id)) },
                                onDocumentMenuAction = onAction,
                                onUnfiledClick = { onAction(DocumentsAction.SetFilter(FolderFilter.Unfiled)) },
                                onFolderClick = { onAction(DocumentsAction.SetFilter(FolderFilter.Folder(it.id, it.name))) },
                                onFolderOptionsClick = { onAction(DocumentsAction.RequestDeleteFolder(it)) },
                                onCreateFolder = { onAction(DocumentsAction.CreateFolder(it)) },
                                onSortClick = {
                                    if (isPro) {
                                        showSortDialog = true
                                    } else {
                                        onAction(DocumentsAction.SortClick)
                                    }
                                }
                            )
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                if (!isSearchMode) {
                                    DocumentsHeaderToolbar(
                                        sortOrder = sortOrder,
                                        currentFilter = currentFilter,
                                        activeQuickFilter = quickFilter,
                                        selectedDocumentCount = state.documents.size,
                                        counts = state.homeViewCounts,
                                        folders = folders,
                                        isPro = isPro,
                                        onSortClick = {
                                            if (isPro) {
                                                showSortDialog = true
                                            } else {
                                                onAction(DocumentsAction.SortClick)
                                            }
                                        },
                                        onFilterSelected = { onAction(DocumentsAction.SetFilter(it)) },
                                        onQuickFilterSelected = { onAction(DocumentsAction.SetQuickFilter(it)) },
                                        onCreateFolder = { onAction(DocumentsAction.CreateFolder(it)) },
                                        onRequestFolderOptions = { onAction(DocumentsAction.RequestDeleteFolder(it)) },
                                        isSelectionMode = isSelectionMode
                                    )
                                }

                                DocumentsList(
                                    documents = state.documents,
                                    isPro = isPro,
                                    selectedIds = selectedIds,
                                    searchQuery = searchQuery,
                                    currentFilter = currentFilter,
                                    quickFilter = quickFilter,
                                    hasActiveViewFilter = currentFilter !is FolderFilter.All || categoryFilter != null || quickFilter != null,
                                    showProOcrHint = state.showProOcrHint,
                                    onAction = onAction,
                                    onRequestDelete = { onAction(DocumentsAction.DeleteClick(it)) },
                                    showNextStepHint = folders.isEmpty() &&
                                        state.documents.isNotEmpty() &&
                                        searchQuery.isEmpty() &&
                                        currentFilter is FolderFilter.All &&
                                        !isSelectionMode,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    is DocumentsUiState.Error ->
                        ErrorContent(
                            message = stringResource(state.messageRes),
                            onRetryClick = { onAction(DocumentsAction.RetryClick) }
                        )
                }
            }

            if (scanState is ScanUiState.Saving) SavingOverlay()
            if (scanState is ScanUiState.Scanning) ScannerLoadingOverlay()

            if (showAddSheet) {
                AddDocumentSheet(
                    isPro = isPro,
                    remainingScanPages = remainingScanPages,
                    scanPageLimit = scanPageLimit,
                    onScan = {
                        showAddSheet = false
                        onAction(DocumentsAction.ScanClick)
                    },
                    onImportPdf = {
                        showAddSheet = false
                        onAction(DocumentsAction.ImportPdfClick)
                    },
                    onDismiss = { showAddSheet = false }
                )
            }

            if (showMoveDialog) {
                MoveToFolderDialog(
                    folders = folders,
                    onMove = { folderId ->
                        onAction(DocumentsAction.MoveToFolder(folderId))
                        showMoveDialog = false
                    },
                    onCreateAndMove = { name ->
                        onAction(DocumentsAction.CreateAndMoveToFolder(name))
                        showMoveDialog = false
                    },
                    onDismiss = { showMoveDialog = false }
                )
            }

            if (showBulkActionSheet && isSelectionMode) {
                BulkActionSheet(
                    selectedCount = selectedIds.size,
                    onMoveClick = {
                        showBulkActionSheet = false
                        showMoveDialog = true
                    },
                    onShareClick = {
                        showBulkActionSheet = false
                        onAction(DocumentsAction.ShareSelected)
                    },
                    onMarkToSignClick = {
                        showBulkActionSheet = false
                        onAction(DocumentsAction.MarkSelectedToSign)
                    },
                    onDeleteClick = {
                        showBulkActionSheet = false
                        onAction(DocumentsAction.DeleteSelected)
                    },
                    onDismiss = {
                        showBulkActionSheet = false
                        onAction(DocumentsAction.ClearSelection)
                    }
                )
            }
        }
    }





    if (showSortDialog) {
        SortDialog(
            currentOrder = sortOrder,
            onOrderSelected = {
                onAction(DocumentsAction.ChangeSortOrder(it))
                showSortDialog = false
            },
            onDismiss = { showSortDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchTopAppBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    TopAppBar(
        title = {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                placeholder = { Text(stringResource(R.string.search_documents_pro)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    AnimatedVisibility(
                        visible = query.isNotEmpty(),
                        enter = fadeIn() + scaleIn(),
                        exit = fadeOut() + scaleOut()
                    ) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.cd_search_clear),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                singleLine = true
            )
        },
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DocumentsHeaderToolbar(
    sortOrder: SortOrder,
    currentFilter: FolderFilter,
    activeQuickFilter: QuickFilter?,
    selectedDocumentCount: Int,
    counts: HomeViewCounts,
    folders: List<FolderItem>,
    isPro: Boolean,
    onSortClick: () -> Unit,
    onFilterSelected: (FolderFilter) -> Unit,
    onQuickFilterSelected: (QuickFilter?) -> Unit,
    onCreateFolder: (String) -> Unit,
    onRequestFolderOptions: (FolderItem) -> Unit,
    isSelectionMode: Boolean
) {
    var showViewSheet by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.documents_header),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${pluralStringResource(R.plurals.folder_document_count, selectedDocumentCount, selectedDocumentCount)} / ${
                    pluralStringResource(
                        R.plurals.folder_document_count,
                        counts.all,
                        counts.all
                    )
                }",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ViewSelectorPill(
                label = selectedViewLabel(currentFilter, activeQuickFilter, folders),
                enabled = !isSelectionMode,
                onClick = { showViewSheet = true },
                modifier = Modifier.weight(1f)
            )
            AssistChip(
                onClick = onSortClick,
                label = {
                    Text(
                        text = stringResource(sortOrder.labelRes()),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.heightIn(min = 40.dp)
            )
        }
    }
    if (showViewSheet) {
        ViewSelectorSheet(
            folders = folders,
            currentFilter = currentFilter,
            activeQuickFilter = activeQuickFilter,
            counts = counts,
            isPro = isPro,
            onFilterSelected = onFilterSelected,
            onQuickFilterSelected = onQuickFilterSelected,
            onCreateFolder = {
                showViewSheet = false
                showCreateFolderDialog = true
            },
            onFolderLongClick = {
                onRequestFolderOptions(it)
                showViewSheet = false
            },
            onDismiss = { showViewSheet = false }
        )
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
private fun HomeDashboardContent(
    documents: List<DocumentUiModel>,
    folders: List<FolderItem>,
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
    onSortClick: () -> Unit
) {
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    val unfiledCount = documents.count { it.folderId == null }
    val folderDocumentCounts = remember(documents) {
        documents.mapNotNull { it.folderId }.groupingBy { it }.eachCount()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            HomeBrandRow(
                isPro = isPro,
                onSearchClick = onSearchClick,
                onSettingsClick = onSettingsClick
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.documents_header),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${pluralStringResource(R.plurals.folder_count, folders.size, folders.size)} • ${
                        pluralStringResource(R.plurals.folder_document_count, documents.size, documents.size)
                    }",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            HomeSearchCard(
                onSearchClick = onSearchClick,
                onSortClick = onSortClick
            )
        }
        item {
            HomeSectionHeader(
                title = stringResource(R.string.recent_documents),
                action = stringResource(R.string.view_all)
            )
        }
        item {
            RecentDocumentsPanel(
                documents = documents.take(3),
                onDocumentClick = onDocumentClick,
                onDocumentLongClick = onDocumentLongClick,
                onAction = onDocumentMenuAction
            )
        }
        item {
            Text(
                text = stringResource(R.string.folders),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                color = folderAccentColor(folder.id),
                onClick = { onFolderClick(folder) },
                onOptionsClick = { onFolderOptionsClick(folder) },
                modifier = Modifier.animateItem()
            )
        }
        item {
            NewFolderButton(onClick = { showCreateFolderDialog = true })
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
private fun HomeBrandRow(
    isPro: Boolean,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (isPro) {
            Spacer(Modifier.width(10.dp))
            ProBadge()
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onSearchClick) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = stringResource(R.string.search_documents_pro),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onSettingsClick) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = stringResource(R.string.settings),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ProBadge() {
    Text(
        text = "PRO",
        modifier = Modifier
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                shape = RoundedCornerShape(7.dp)
            )
            .background(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                shape = RoundedCornerShape(7.dp)
            )
            .padding(horizontal = 8.dp, vertical = 3.dp),
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun HomeSearchCard(
    onSearchClick: () -> Unit,
    onSortClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f),
                shape = RoundedCornerShape(22.dp)
            )
            .clickable(onClick = onSearchClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.search_documents_text_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onSortClick) {
            Icon(
                imageVector = Icons.Default.FilterList,
                contentDescription = stringResource(R.string.sort_title),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun HomeSectionHeader(
    title: String,
    action: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = action,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.Default.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun RecentDocumentsPanel(
    documents: List<DocumentUiModel>,
    onDocumentClick: (DocumentUiModel) -> Unit,
    onDocumentLongClick: (DocumentUiModel) -> Unit,
    onAction: (DocumentsAction) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
    ) {
        Column {
            documents.forEachIndexed { index, document ->
                HomeDocumentRow(
                    document = document,
                    onClick = { onDocumentClick(document) },
                    onLongClick = { onDocumentLongClick(document) },
                    onAction = onAction
                )
                if (index != documents.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun HomeDocumentRow(
    document: DocumentUiModel,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onAction: (DocumentsAction) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            ThumbnailBox(thumbnailUri = document.thumbnailUri, size = 60.dp)
            if (document.requiresSignature && !document.isSignedCopy) {
                Surface(
                    modifier = Modifier.padding(3.dp).size(18.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = CircleShape,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surface)
                ) {
                    Icon(
                        imageVector = Icons.Default.Draw,
                        contentDescription = null,
                        modifier = Modifier.padding(2.dp),
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PdfBadge()
                Spacer(Modifier.width(8.dp))
                Text(
                    text = document.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = "${document.formattedDate} • ${pluralStringResource(R.plurals.page_count, document.pageCount, document.pageCount)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = document.folderName ?: stringResource(R.string.unfiled_documents),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        HomeDocumentMenu(document = document, onAction = onAction)
    }
}

@Composable
private fun HomeDocumentMenu(
    document: DocumentUiModel,
    onAction: (DocumentsAction) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { showMenu = true }) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            if (!document.isSignedCopy) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_sign_now)) },
                    onClick = {
                        showMenu = false
                        onAction(DocumentsAction.SignNow(document.id))
                    },
                    leadingIcon = { Icon(Icons.Default.Draw, contentDescription = null) }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                if (document.requiresSignature) R.string.action_remove_to_sign
                                else R.string.action_mark_to_sign
                            )
                        )
                    },
                    onClick = {
                        showMenu = false
                        onAction(
                            if (document.requiresSignature) {
                                DocumentsAction.RemoveRequiresSignature(document.id)
                            } else {
                                DocumentsAction.MarkRequiresSignature(document.id)
                            }
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (document.requiresSignature) Icons.Default.EditOff else Icons.Default.Edit,
                            contentDescription = null
                        )
                    }
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), thickness = 0.5.dp)
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_share)) },
                onClick = {
                    showMenu = false
                    onAction(DocumentsAction.ShareClick(document))
                },
                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_delete)) },
                onClick = {
                    showMenu = false
                    onAction(DocumentsAction.DeleteClick(document.id))
                },
                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) }
            )
        }
    }
}

@Composable
private fun PdfBadge() {
    Text(
        text = "PDF",
        modifier = Modifier
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                shape = RoundedCornerShape(5.dp)
            )
            .padding(horizontal = 6.dp, vertical = 3.dp),
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun HomeFolderRow(
    name: String,
    count: Int,
    color: Color,
    onClick: () -> Unit,
    onOptionsClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Folder,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(26.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = pluralStringResource(R.plurals.folder_document_count, count, count),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(8.dp))
        if (onOptionsClick != null) {
            IconButton(onClick = onOptionsClick) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Spacer(Modifier.size(40.dp))
        }
    }
}

@Composable
private fun NewFolderButton(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .widthIn(min = 210.dp)
            .height(50.dp)
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = stringResource(R.string.new_folder_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun folderAccentColor(folderId: Long): Color {
    val accents = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary
    )
    return accents[(folderId % accents.size).toInt()]
}

@Composable
private fun DocumentsList(
    documents: List<DocumentUiModel>,
    isPro: Boolean,
    selectedIds: Set<Long>,
    searchQuery: String,
    currentFilter: FolderFilter,
    quickFilter: QuickFilter?,
    hasActiveViewFilter: Boolean,
    showProOcrHint: Boolean,
    onAction: (DocumentsAction) -> Unit,
    onRequestDelete: (Long) -> Unit,
    showNextStepHint: Boolean,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 140.dp, top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (documents.isEmpty()) {
            item {
                FilteredEmptyState(
                    query = searchQuery,
                    currentFilter = currentFilter,
                    quickFilter = quickFilter,
                    hasActiveViewFilter = hasActiveViewFilter,
                    showProOcrHint = showProOcrHint,
                    onClearSearch = { onAction(DocumentsAction.SearchQueryChanged("")) },
                    onResetFilters = {
                        onAction(DocumentsAction.SearchQueryChanged(""))
                        onAction(DocumentsAction.SetFilter(FolderFilter.All))
                        onAction(DocumentsAction.SetCategoryFilter(null))
                        onAction(DocumentsAction.SetQuickFilter(null))
                    }
                )
            }
        }

        items(documents, key = { it.id }) { doc ->
            val isSelected = selectedIds.contains(doc.id)
            DocumentCard(
                document = doc,
                isPro = isPro,
                isSelected = isSelected,
                isSelectionMode = selectedIds.isNotEmpty(),
                onClick = { 
                    if (selectedIds.isNotEmpty()) {
                        onAction(DocumentsAction.ToggleSelection(doc.id))
                    } else {
                        onAction(DocumentsAction.DocumentClick(doc.id))
                    }
                },
                onLongClick = { onAction(DocumentsAction.ToggleSelection(doc.id)) },
                onDeleteClick = { onRequestDelete(doc.id) },
                onShareClick = { onAction(DocumentsAction.ShareClick(doc)) },
                onAction = onAction,
                modifier = Modifier.padding(horizontal = 16.dp).animateItem()
            )
        }

        if (documents.isNotEmpty() && showNextStepHint) {
            item {
                OrganizationHint(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                )
            }
        }
        
        // Search Hint (subtle)
        val isProcessingAny = documents.any { it.ocrStatus == OcrStatus.PENDING || it.ocrStatus == OcrStatus.PROCESSING }
        if (isProcessingAny) {
            item {
                Text(
                    text = stringResource(R.string.ocr_search_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun OrganizationHint(
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "folder_hint")
    val iconAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "folder_hint_alpha"
    )

    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.CreateNewFolder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer(alpha = iconAlpha)
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = stringResource(R.string.home_folder_hint_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.home_next_step_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    textAlign = TextAlign.Start
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun DocumentCard(
    document: DocumentUiModel,
    isPro: Boolean,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onShareClick: () -> Unit,
    onAction: (DocumentsAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val backgroundColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else if (isDark) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    
    val borderColor = if (isSelected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
    } else if (isDark) {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        border = BorderStroke(if (isSelected) 1.5.dp else 0.5.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                ThumbnailBox(thumbnailUri = document.thumbnailUri, size = 72.dp)
                if (isSelected) {
                    Surface(
                        modifier = Modifier.padding(4.dp).size(20.dp),
                        color = MaterialTheme.colorScheme.primary,
                        shape = CircleShape,
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.surface)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.padding(2.dp),
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
                if (document.requiresSignature && !document.isSignedCopy && !isSelected) {
                    Surface(
                        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(20.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = CircleShape,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surface)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Draw,
                            contentDescription = null,
                            modifier = Modifier.padding(3.dp),
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = document.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )
                
                Text(
                    text = "${document.formattedDate} • ${pluralStringResource(R.plurals.page_count, document.pageCount, document.pageCount)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                DocumentCardStatusRow(document = document, isPro = isPro)
            }
            
            if (!isSelectionMode) {
                var showMenu by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        if (!document.isSignedCopy) {
                            if (document.requiresSignature) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_sign_now)) },
                                    onClick = { showMenu = false; onAction(DocumentsAction.SignNow(document.id)) },
                                    leadingIcon = { Icon(Icons.Default.Draw, contentDescription = null) }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_remove_to_sign)) },
                                    onClick = { showMenu = false; onAction(DocumentsAction.RemoveRequiresSignature(document.id)) },
                                    leadingIcon = { Icon(Icons.Default.EditOff, contentDescription = null) }
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_sign_now)) },
                                    onClick = { showMenu = false; onAction(DocumentsAction.SignNow(document.id)) },
                                    leadingIcon = { Icon(Icons.Default.Draw, contentDescription = null) }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_mark_to_sign)) },
                                    onClick = { showMenu = false; onAction(DocumentsAction.MarkRequiresSignature(document.id)) },
                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                                )
                            }
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), thickness = 0.5.dp)
                        }

                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_share)) },
                            onClick = { showMenu = false; onShareClick() },
                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_delete)) },
                            onClick = { showMenu = false; onDeleteClick() },
                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DocumentCardStatusRow(
    document: DocumentUiModel,
    isPro: Boolean
) {
    val chips = buildList {
        val organizationLabel = document.folderName
            ?: document.categoryLabel?.takeIf { isPro }?.let { stringResource(it) }
        organizationLabel?.let { add(StatusChipData(it, StatusChipTone.Neutral)) }
        if (document.requiresSignature && !document.isSignedCopy) {
            add(StatusChipData(stringResource(R.string.pending_signature_status), StatusChipTone.Attention))
        } else if (document.isSignedCopy) {
            add(StatusChipData(stringResource(R.string.signed_status), StatusChipTone.Positive))
        }
        when (document.ocrStatus) {
            OcrStatus.PENDING -> add(StatusChipData(stringResource(R.string.ocr_status_pending), StatusChipTone.Primary))
            OcrStatus.PROCESSING -> add(StatusChipData(stringResource(R.string.ocr_status_running), StatusChipTone.Primary))
            OcrStatus.NO_TEXT -> add(StatusChipData(stringResource(R.string.ocr_status_no_text), StatusChipTone.Attention))
            OcrStatus.FAILED -> add(StatusChipData(stringResource(R.string.ocr_status_failed_short), StatusChipTone.Error))
            else -> Unit
        }
    }

    if (chips.isEmpty()) return

    Spacer(Modifier.height(8.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        chips.forEach { chip ->
            DocumentStatusChip(chip)
        }
    }
}

@Composable
private fun DocumentStatusChip(chip: StatusChipData) {
    val color = when (chip.tone) {
        StatusChipTone.Neutral -> MaterialTheme.colorScheme.onSurfaceVariant
        StatusChipTone.Primary -> MaterialTheme.colorScheme.primary
        StatusChipTone.Attention -> MaterialTheme.colorScheme.tertiary
        StatusChipTone.Positive -> MaterialTheme.colorScheme.secondary
        StatusChipTone.Error -> MaterialTheme.colorScheme.error
    }

    Surface(
        color = color.copy(alpha = 0.08f),
        contentColor = color,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(0.5.dp, color.copy(alpha = 0.12f))
    ) {
        Text(
            text = chip.label,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private data class StatusChipData(
    val label: String,
    val tone: StatusChipTone
)

private enum class StatusChipTone {
    Neutral,
    Primary,
    Attention,
    Positive,
    Error
}

@Composable
private fun ThumbnailBox(
    thumbnailUri: String?, 
    size: androidx.compose.ui.unit.Dp = 64.dp,
    width: androidx.compose.ui.unit.Dp? = null,
    height: androidx.compose.ui.unit.Dp? = null
) {
    Box(
        modifier = Modifier
            .then(if (width != null && height != null) Modifier.size(width, height) else Modifier.size(size))
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (thumbnailUri != null) {
            AsyncImage(
                model = thumbnailUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LoadingContent() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddDocumentSheet(
    isPro: Boolean,
    remainingScanPages: Int,
    scanPageLimit: Int,
    onScan: () -> Unit,
    onImportPdf: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.add_document_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            if (!isPro) {
                Text(
                    text = stringResource(R.string.scan_pages_remaining, remainingScanPages, scanPageLimit),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            AddDocumentActionRow(
                icon = Icons.Default.CameraAlt,
                title = stringResource(R.string.scan_paper_document),
                subtitle = stringResource(R.string.scan_paper_document_hint),
                onClick = onScan
            )
            AddDocumentActionRow(
                icon = Icons.Default.Description,
                title = stringResource(R.string.import_pdf),
                subtitle = stringResource(R.string.import_pdf_hint),
                onClick = onImportPdf
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AddDocumentActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.padding(10.dp).size(22.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ScannerLoadingOverlay() {
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.24f)),
        contentAlignment = Alignment.Center
    ) {
        Card(shape = RoundedCornerShape(16.dp)) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.scanner_loading))
            }
        }
    }
}

@Composable
private fun EmptyContent(
    isPro: Boolean,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onScanClick: () -> Unit,
    onImportClick: () -> Unit
) {
    val background = Color(0xFF050B10)
    val surface = Color(0xFF0C141B)
    val border = Color(0xFF1F2A34)
    val primary = Color(0xFF2ED8C3)
    val textPrimary = Color(0xFFF4F7FA)
    val textSecondary = Color(0xFF9AA3AD)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HomeStartTopBar(
            isPro = isPro,
            primary = primary,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            onSearchClick = onSearchClick,
            onSettingsClick = onSettingsClick
        )
        Spacer(Modifier.height(34.dp))
        FirstStartHeroIllustration(primary = primary, surface = surface, border = border)
        Spacer(Modifier.height(26.dp))
        Text(
            text = stringResource(R.string.empty_hero_title_line1),
            color = textPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 28.sp,
            textAlign = TextAlign.Center
        )
        Row(horizontalArrangement = Arrangement.Center) {
            Text(
                text = stringResource(R.string.empty_hero_title_line2_prefix),
                color = textPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 28.sp
            )
            Text(
                text = stringResource(R.string.empty_hero_title_highlight),
                color = primary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 28.sp
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.empty_desk_message),
            color = textSecondary,
            style = MaterialTheme.typography.bodySmall,
            lineHeight = 17.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        FirstStartFeatureRow(primary = primary, textPrimary = textPrimary, textSecondary = textSecondary)
        Spacer(Modifier.height(32.dp))
        FirstStartPrimaryButton(
            primary = primary,
            title = stringResource(R.string.scan_paper_document),
            subtitle = stringResource(R.string.scan_first_document),
            onClick = onScanClick
        )
        Spacer(Modifier.height(12.dp))
        FirstStartSecondaryButton(
            surface = surface,
            border = border,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            title = stringResource(R.string.import_pdf),
            onClick = onImportClick
        )
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun HomeStartTopBar(
    isPro: Boolean,
    primary: Color,
    textPrimary: Color,
    textSecondary: Color,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.app_name),
            color = primary,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold
        )
        if (isPro) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = "PRO",
                modifier = Modifier
                    .border(1.dp, primary.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
                    .background(primary.copy(alpha = 0.12f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp),
                color = primary,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onSearchClick) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = stringResource(R.string.search_documents_pro),
                tint = textSecondary
            )
        }
        IconButton(onClick = onSettingsClick) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = stringResource(R.string.settings),
                tint = textSecondary
            )
        }
    }
}

@Composable
private fun FirstStartHeroIllustration(
    primary: Color,
    surface: Color,
    border: Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.onboarding_scanner),
            contentDescription = null,
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .height(190.dp),
            contentScale = ContentScale.Fit
        )
    }
}

@Composable
private fun FirstStartFeatureRow(
    primary: Color,
    textPrimary: Color,
    textSecondary: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        FirstStartFeatureItem(Icons.Default.Security, stringResource(R.string.empty_feature_private_title), stringResource(R.string.empty_feature_private_body), primary, textPrimary, textSecondary)
        FirstStartFeatureItem(Icons.Default.Search, stringResource(R.string.empty_feature_search_title), stringResource(R.string.empty_feature_search_body), primary, textPrimary, textSecondary)
        FirstStartFeatureItem(Icons.Default.Bolt, stringResource(R.string.empty_feature_fast_title), stringResource(R.string.empty_feature_fast_body), primary, textPrimary, textSecondary)
    }
}

@Composable
private fun FirstStartFeatureItem(
    icon: ImageVector,
    title: String,
    body: String,
    primary: Color,
    textPrimary: Color,
    textSecondary: Color
) {
    Column(
        modifier = Modifier.width(96.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = primary, modifier = Modifier.size(26.dp))
        Spacer(Modifier.height(8.dp))
        Text(title, color = textPrimary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(body, color = textSecondary, fontSize = 10.sp, lineHeight = 13.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun FirstStartPrimaryButton(
    primary: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(primary)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.Black, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Column {
            Text(title, color = Color.Black, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Color.Black.copy(alpha = 0.66f), style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun FirstStartSecondaryButton(
    surface: Color,
    border: Color,
    textPrimary: Color,
    textSecondary: Color,
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(surface.copy(alpha = 0.4f))
            .border(1.dp, border, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Description, contentDescription = null, tint = textSecondary, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            text = title,
            color = textPrimary,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ErrorContent(message: String, onRetryClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onRetryClick) { Text(stringResource(R.string.retry)) }
    }
}

@Composable
private fun SavingOverlay() {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)), contentAlignment = Alignment.Center) {
        Card {
            Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.saving))
            }
        }
    }
}

















@Composable
private fun selectedViewLabel(
    currentFilter: FolderFilter,
    activeQuickFilter: QuickFilter?,
    folders: List<FolderItem>
): String {
    return when {
        activeQuickFilter == QuickFilter.Receipts -> stringResource(R.string.category_folder_receipt)
        currentFilter is FolderFilter.Unfiled -> stringResource(R.string.unsorted)
        currentFilter is FolderFilter.PendingSignature -> stringResource(R.string.pending_signature_filter)
        currentFilter is FolderFilter.Folder -> folders
            .firstOrNull { it.id == currentFilter.id }
            ?.name
            ?: currentFilter.name
        else -> stringResource(R.string.all_documents)
    }
}

@Composable
private fun ViewSelectorPill(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Folder,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ViewSelectorSheet(
    folders: List<FolderItem>,
    currentFilter: FolderFilter,
    activeQuickFilter: QuickFilter?,
    counts: HomeViewCounts,
    isPro: Boolean,
    onFilterSelected: (FolderFilter) -> Unit,
    onQuickFilterSelected: (QuickFilter?) -> Unit,
    onCreateFolder: () -> Unit,
    onFolderLongClick: (FolderItem) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.home_views_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            ViewSelectorRow(
                label = stringResource(R.string.all_documents),
                selected = currentFilter is FolderFilter.All && activeQuickFilter == null,
                count = counts.all,
                onClick = {
                    onFilterSelected(FolderFilter.All)
                    onQuickFilterSelected(null)
                    onDismiss()
                }
            )
            ViewSelectorRow(
                label = stringResource(R.string.unsorted),
                selected = currentFilter is FolderFilter.Unfiled && activeQuickFilter == null,
                count = counts.unfiled,
                onClick = {
                    onFilterSelected(FolderFilter.Unfiled)
                    onQuickFilterSelected(null)
                    onDismiss()
                }
            )
            if (counts.toSign > 0 || currentFilter is FolderFilter.PendingSignature) {
                ViewSelectorRow(
                    label = stringResource(R.string.pending_signature_filter),
                    selected = currentFilter is FolderFilter.PendingSignature && activeQuickFilter == null,
                    count = counts.toSign,
                    onClick = {
                        onFilterSelected(FolderFilter.PendingSignature)
                        onQuickFilterSelected(null)
                        onDismiss()
                    }
                )
            }
            if (counts.receipts > 0 || activeQuickFilter == QuickFilter.Receipts) {
                ViewSelectorRow(
                    label = stringResource(R.string.category_folder_receipt),
                    selected = activeQuickFilter == QuickFilter.Receipts,
                    count = counts.receipts,
                    onClick = {
                        onFilterSelected(FolderFilter.All)
                        onQuickFilterSelected(if (activeQuickFilter == QuickFilter.Receipts) null else QuickFilter.Receipts)
                        onDismiss()
                    }
                )
            }
            if (folders.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.folders),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            folders.forEach { folder ->
                val isSelected = (currentFilter as? FolderFilter.Folder)?.id == folder.id
                ViewSelectorRow(
                    label = folder.name,
                    selected = isSelected,
                    onClick = {
                        onFilterSelected(FolderFilter.Folder(folder.id, folder.name))
                        onQuickFilterSelected(null)
                        onDismiss()
                    },
                    onLongClick = { onFolderLongClick(folder) }
                )
            }
            if (isPro || folders.size < 3) {
                ViewSelectorRow(
                    label = stringResource(R.string.new_folder_option),
                    selected = false,
                    onClick = onCreateFolder,
                    icon = Icons.Default.CreateNewFolder
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ViewSelectorRow(
    label: String,
    selected: Boolean,
    count: Int? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    icon: ImageVector = Icons.Default.Folder
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    if (onLongClick != null) {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                }
            )
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                else Color.Transparent
            )
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (count != null) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(8.dp))
        }
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun CreateFolderDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var folderName by remember { mutableStateOf("") }
    val trimmedName = folderName.trim()
    val isError = folderName.length > 32
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.new_folder_title)) },
        text = {
            OutlinedTextField(
                value = folderName,
                onValueChange = { if (it.length <= 32) folderName = it },
                label = { Text(stringResource(R.string.folder_name_label)) },
                singleLine = true,
                isError = isError,
                supportingText = {
                    Text(
                        text = "${folderName.length}/32",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(trimmedName) },
                enabled = trimmedName.isNotEmpty() && !isError
            ) {
                Text(text = stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.cancel))
            }
        }
    )
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun FolderFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean
) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
    }

    Surface(
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(
                enabled = enabled,
                onClick = onClick,
                onLongClick = {
                    if (onLongClick != null) {
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                        onLongClick()
                    }
                }
            ),
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 120.dp)
            )
        }
    }
}

@Composable
private fun FilteredEmptyState(
    query: String,
    currentFilter: FolderFilter,
    quickFilter: QuickFilter?,
    hasActiveViewFilter: Boolean,
    showProOcrHint: Boolean,
    onClearSearch: () -> Unit,
    onResetFilters: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 64.dp, horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.SearchOff,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)
        )
        Spacer(Modifier.height(16.dp))

        val emptyText = when {
            query.isNotBlank() -> stringResource(R.string.search_empty_for_query, query)
            quickFilter == QuickFilter.Receipts -> stringResource(R.string.empty_receipts_documents)
            currentFilter is FolderFilter.Unfiled -> stringResource(R.string.empty_unsorted_documents)
            currentFilter is FolderFilter.PendingSignature -> stringResource(R.string.empty_to_sign_documents)
            currentFilter is FolderFilter.Folder -> stringResource(R.string.empty_folder_documents)
            else -> stringResource(R.string.filtered_empty_message)
        }

        Text(
            text = emptyText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            textAlign = TextAlign.Center
        )

        if (query.isNotBlank()) {
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = onClearSearch) {
                Text(stringResource(R.string.clear_search))
            }
        } else if (hasActiveViewFilter) {
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = onResetFilters) {
                Text(stringResource(R.string.view_all))
            }
        }

        if (showProOcrHint) {
            Spacer(Modifier.height(16.dp))
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.ocr_search_pro_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryChipsRow(
    currentCategory: String?,
    onCategorySelected: (String?) -> Unit,
    isSelectionMode: Boolean
) {
    val categories = listOf(
        null to R.string.all_documents,
        "invoice" to R.string.category_invoice,
        "contract" to R.string.category_contract,
        "receipt" to R.string.category_receipt,
        "tax" to R.string.category_tax,
        "note" to R.string.category_note,
        "other" to R.string.category_other
    )

    LazyRow(
        modifier = Modifier.padding(bottom = 8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(categories) { (key, labelRes) ->
            CategoryFilterChip(
                label = stringResource(labelRes),
                selected = currentCategory == key,
                onClick = { onCategorySelected(key) },
                enabled = !isSelectionMode
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        enabled = enabled,
        shape = RoundedCornerShape(12.dp)
    )
}

private fun SortOrder.labelRes(): Int = when (this) {
    SortOrder.DATE_DESC -> R.string.sort_date_desc
    SortOrder.DATE_ASC -> R.string.sort_date_asc
    SortOrder.NAME_ASC -> R.string.sort_name_asc
    SortOrder.NAME_DESC -> R.string.sort_name_desc
    SortOrder.PAGE_COUNT_DESC -> R.string.sort_page_count
}
