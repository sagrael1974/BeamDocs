package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamPrimaryFab
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.components.*
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeDashboardContent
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

    // Scroll-aware FAB collapse
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val fabExpanded by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 80
        }
    }

    val isSelectionMode = selectedIds.isNotEmpty()
    val showHomeDashboard = uiState is DocumentsUiState.Success &&
        !isSearchMode &&
        !isSelectionMode &&
        currentFilter is FolderFilter.All &&
        categoryFilter == null &&
        quickFilter == null
    val contentState = when (uiState) {
        is DocumentsUiState.Loading -> DocumentsContentState.Loading
        is DocumentsUiState.Empty -> DocumentsContentState.Empty
        is DocumentsUiState.Success -> DocumentsContentState.Success
        is DocumentsUiState.Error -> DocumentsContentState.Error
    }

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
            if (uiState !is DocumentsUiState.Empty) {
                BeamPrimaryFab(
                    onClick = { showAddSheet = true },
                    icon = Icons.Default.CameraAlt,
                    text = stringResource(R.string.add_document_title),
                    expanded = fabExpanded && !isSelectionMode,
                    visible = !isSelectionMode
                )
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
            AnimatedContent(
                targetState = contentState,
                label = "ui_state_content",
                transitionSpec = {
                    fadeIn(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(animationSpec = tween(durationMillis = 120))
                }
            ) { targetState ->
                when (targetState) {
                    DocumentsContentState.Loading -> LoadingContent()
                    DocumentsContentState.Empty ->
                        HomeDashboardContent(
                            documents = emptyList(),
                            folders = folders,
                            counts = HomeViewCounts(), // Empty state
                            isPro = isPro,
                            onSearchClick = { isSearchMode = true },
                            onSettingsClick = { onAction(DocumentsAction.SettingsClick) },
                            onDocumentClick = { },
                            onDocumentLongClick = { },
                            onDocumentMenuAction = onAction,
                            onUnfiledClick = { },
                            onFolderClick = { },
                            onFolderOptionsClick = { },
                            onCreateFolder = { onAction(DocumentsAction.CreateFolder(it)) },
                            onSortClick = { },
                            onQuickFilterSelected = { onAction(DocumentsAction.SetQuickFilter(it)) },
                            onScanClick = { onAction(DocumentsAction.ScanClick) },
                            onImportClick = { onAction(DocumentsAction.ImportPdfClick) }
                        )
                    DocumentsContentState.Success -> {
                        val state = uiState as? DocumentsUiState.Success ?: return@AnimatedContent
                        if (showHomeDashboard) {
                            HomeDashboardContent(
                                documents = state.documents,
                                folders = folders,
                                counts = state.homeViewCounts,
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
                                },
                                onQuickFilterSelected = { onAction(DocumentsAction.SetQuickFilter(it)) },
                                onScanClick = { onAction(DocumentsAction.ScanClick) },
                                onImportClick = { onAction(DocumentsAction.ImportPdfClick) }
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
                                    listState = listState,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    DocumentsContentState.Error -> {
                        val state = uiState as? DocumentsUiState.Error ?: return@AnimatedContent
                        ErrorContent(
                            message = stringResource(state.messageRes),
                            onRetryClick = { onAction(DocumentsAction.RetryClick) }
                        )
                    }
                }
            }

            if (scanState is ScanUiState.Saving) SavingOverlay()
            if (scanState is ScanUiState.Scanning) ScannerLoadingOverlay()

            if (showAddSheet) {
                AddSourceSheet(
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
                    onScanToSign = {
                        showAddSheet = false
                        // P3: route this through sign-required reviewMode and paywall-before-sign.
                        onAction(DocumentsAction.ScanClick)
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

private enum class DocumentsContentState {
    Loading,
    Empty,
    Success,
    Error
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
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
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


@Composable
private fun LoadingContent() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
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
