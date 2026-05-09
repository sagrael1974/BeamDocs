package com.rafaelpaula.beamdocs.documents.ui.list

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.components.*
import com.rafaelpaula.beamdocs.scanner.ui.ScanUiState
import com.rafaelpaula.beamdocs.scanner.ui.ScanViewModel

// ─────────────────────────────────────────────
// Route – owns ViewModels, wires state & actions
// ─────────────────────────────────────────────
@Composable
fun DocumentsRoute(
    onNavigateToDetail: (Long) -> Unit,
    onNavigateToPostScanReview: (Long) -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToPaywall: (String) -> Unit,
    onNavigateToSignDocument: (Long) -> Unit,
    viewModel: DocumentsViewModel = hiltViewModel(),
    scanViewModel: ScanViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scanState by scanViewModel.uiState.collectAsStateWithLifecycle()
    val scanPageQuota by scanViewModel.scanPageQuota.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val sortOrder by viewModel.sortOrder.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val currentFilter by viewModel.currentFilter.collectAsStateWithLifecycle()
    val categoryFilter by viewModel.categoryFilter.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current

    val scanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        scanViewModel.handleScanResult(result.resultCode, result.data)
    }

    val importPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { scanViewModel.importPdf(it) }
    }

    var folderToDelete by remember { mutableStateOf<Pair<com.rafaelpaula.beamdocs.documents.domain.model.FolderItem, Int>?>(null) }
    var optionsFolder by remember { mutableStateOf<Pair<com.rafaelpaula.beamdocs.documents.domain.model.FolderItem, Int>?>(null) }
    var folderToRename by remember { mutableStateOf<com.rafaelpaula.beamdocs.documents.domain.model.FolderItem?>(null) }

    LaunchedEffect(scanState) {
        when (val s = scanState) {
            is ScanUiState.Success -> {
                scanViewModel.resetState()
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                
                onNavigateToPostScanReview(s.documentId)
                
                snackbarHostState.showSnackbar(context.getString(R.string.document_saved))
            }
            is ScanUiState.ImportSuccess -> {
                scanViewModel.resetState()
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onNavigateToPostScanReview(s.documentId)
                snackbarHostState.showSnackbar(context.getString(R.string.document_imported))
            }
            is ScanUiState.Error -> {
                val errorMessage = when (s.message) {
                    "ERROR_NO_STORAGE" -> context.getString(R.string.error_no_storage)
                    "ERROR_PRO_LIMIT" -> context.getString(R.string.error_pro_limit_reached)
                    "ERROR_FREE_PAGE_LIMIT" -> context.getString(R.string.error_free_page_limit_reached)
                    "ERROR_SCANNER_UNAVAILABLE" -> context.getString(R.string.error_scanner_unavailable)
                    "ERROR_SAVE_FAILED" -> context.getString(R.string.error_save_failed)
                    else -> context.getString(R.string.error_scan_failed)
                }
                val result = snackbarHostState.showSnackbar(
                    message = errorMessage,
                    actionLabel = if (s.message == "ERROR_FREE_PAGE_LIMIT") context.getString(R.string.upsell_snackbar_action) else null
                )
                if (result == SnackbarResult.ActionPerformed && s.message == "ERROR_FREE_PAGE_LIMIT") {
                    onNavigateToPaywall("scan_page_limit")
                }
                scanViewModel.resetState()
            }
            else -> Unit
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is DocumentsEvent.DocumentsPendingDeletion -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val message = context.resources.getQuantityString(
                        R.plurals.documents_deleted,
                        event.ids.size,
                        event.ids.size
                    )
                    val result = snackbarHostState.showSnackbar(
                        message = message,
                        actionLabel = context.getString(R.string.undo),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.onAction(DocumentsAction.UndoDelete(event.ids))
                    } else if (result == SnackbarResult.Dismissed) {
                        viewModel.onAction(DocumentsAction.ConfirmDelete(event.ids))
                    }
                }
                is DocumentsEvent.DocumentDeleted -> {
                    // Kept for older events; the undo flow handles current deletions.
                }
                is DocumentsEvent.DocumentsMoved -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val result = snackbarHostState.showSnackbar(
                        message = "${event.count} ${context.getString(R.string.documents_moved_to)} ${event.folderName ?: context.getString(R.string.unfiled_documents)}",
                        actionLabel = context.getString(R.string.action_show),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.onAction(DocumentsAction.SetFilter(
                            if (event.folderId == null) FolderFilter.Unfiled 
                            else FolderFilter.Folder(event.folderId, event.folderName ?: "")
                        ))
                    }
                }
                is DocumentsEvent.Error -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    snackbarHostState.showSnackbar(context.getString(event.messageRes))
                }
                is DocumentsEvent.FolderDeleted -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val message = if (event.documentCount > 0) {
                        "${context.getString(R.string.folder_deleted)}. ${event.documentCount} ${context.getString(R.string.documents_kept)}."
                    } else {
                        context.getString(R.string.folder_deleted)
                    }
                    snackbarHostState.showSnackbar(message)
                }
                is DocumentsEvent.ShowFolderOptions -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    optionsFolder = event.folder to event.count
                }
                is DocumentsEvent.FolderRenamed -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    snackbarHostState.showSnackbar(context.getString(R.string.folder_renamed))
                }
                is DocumentsEvent.FolderLimitReached -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(R.string.free_folder_limit_reached, event.limit),
                        actionLabel = context.getString(R.string.upsell_snackbar_action),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        onNavigateToPaywall("folder_limit")
                    }
                }
                is DocumentsEvent.NavigateToSignDocument -> {
                    onNavigateToSignDocument(event.documentId)
                }
                is DocumentsEvent.NavigateToPaywall -> {
                    onNavigateToPaywall(event.source)
                }
                else -> Unit
            }
        }
    }

    val selectedIds by viewModel.selectedIds.collectAsStateWithLifecycle()

    DocumentsScreen(
        uiState = uiState,
        scanState = scanState,
        isPro = isPro,
        remainingScanPages = scanPageQuota.remainingPages,
        scanPageLimit = scanPageQuota.limitPages,
        sortOrder = sortOrder,
        searchQuery = searchQuery,
        selectedIds = selectedIds,
        currentFilter = currentFilter,
        categoryFilter = categoryFilter,
        folders = folders,
        snackbarHostState = snackbarHostState,
        onAction = { action ->
            when (action) {
                is DocumentsAction.SortClick -> {
                    if (!isPro) onNavigateToPaywall("advanced_sorting")
                }
                is DocumentsAction.ToggleSelection -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.onAction(action)
                }
                is DocumentsAction.ChangeSortOrder -> {
                    viewModel.setSortOrder(action.order)
                }
                is DocumentsAction.ScanClick -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    scanViewModel.startScan(context as Activity, scanLauncher, requiresSignature = false)
                }
                is DocumentsAction.ScanToSignClick -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (isPro) {
                        scanViewModel.startScan(context as Activity, scanLauncher, requiresSignature = true)
                    } else {
                        onNavigateToPaywall("pdf_signature")
                    }
                }
                is DocumentsAction.ImportPdfClick -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    importPdfLauncher.launch("application/pdf")
                }
                is DocumentsAction.DocumentClick ->
                    onNavigateToDetail(action.id)
                is DocumentsAction.SettingsClick ->
                    onNavigateToSettings()
                is DocumentsAction.DeleteClick -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.onAction(action)
                }
                is DocumentsAction.ShareClick -> {
                    val domainDoc = com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem(
                        id = action.document.id,
                        fileName = action.document.fileName,
                        fileUri = action.document.fileUri,
                        thumbnailUri = action.document.thumbnailUri,
                        createdAt = 0L,
                        pageCount = action.document.pageCount
                    )
                    val intent = com.rafaelpaula.beamdocs.core.file.ShareManager(context).buildShareIntent(domainDoc)
                    if (intent != null) {
                        context.startActivity(android.content.Intent.createChooser(intent, null))
                    }
                }
                is DocumentsAction.SearchQueryChanged -> {
                    viewModel.setSearchQuery(action.query)
                }
                else ->
                    viewModel.onAction(action)
            }
        }
    )

    folderToDelete?.let { (folder, count) ->
        DeleteFolderConfirmDialog(
            folderName = folder.name,
            documentCount = count,
            onConfirm = {
                viewModel.onAction(DocumentsAction.ConfirmDeleteFolder(folder.id))
                folderToDelete = null
            },
            onDismiss = { folderToDelete = null }
        )
    }

    optionsFolder?.let { (folder, count) ->
        FolderOptionsBottomSheet(
            folderName = folder.name,
            documentCount = count,
            onRename = {
                folderToRename = folder
                optionsFolder = null
            },
            onDelete = {
                folderToDelete = folder to count
                optionsFolder = null
            },
            onDismiss = { optionsFolder = null }
        )
    }

    folderToRename?.let { folder ->
        RenameFolderDialog(
            currentName = folder.name,
            onConfirm = { newName ->
                viewModel.onAction(DocumentsAction.RenameFolder(folder.id, newName))
                folderToRename = null
            },
            onDismiss = { folderToRename = null }
        )
    }
}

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
    folders: List<FolderItem>,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onAction: (DocumentsAction) -> Unit
) {


    var showSortDialog by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var showAddSheet by remember { mutableStateOf(false) }
    
    val isSelectionMode = selectedIds.isNotEmpty()

    Scaffold(
        topBar = {
            if (isSelectionMode) {
                SelectionTopAppBar(
                    selectedCount = selectedIds.size,
                    onClearSelection = { onAction(DocumentsAction.ClearSelection) },
                    onMoveClick = { showMoveDialog = true },
                    onDeleteClick = { onAction(DocumentsAction.DeleteSelected) }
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
                ExtendedFloatingActionButton(
                    onClick = { showAddSheet = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(18.dp),
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 3.dp,
                        pressedElevation = 5.dp,
                        focusedElevation = 3.dp,
                        hoveredElevation = 4.dp
                    ),
                    icon = {
                        Icon(
                            imageVector = Icons.Default.DocumentScanner,
                            contentDescription = stringResource(R.string.cd_add_document),
                            modifier = Modifier.size(22.dp)
                        )
                    },
                    text = { Text(stringResource(R.string.scan_paper_document)) }
                )
            }
        },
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
                        EmptyContent(onScanClick = { showAddSheet = true })
                    is DocumentsUiState.Success ->
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Integrated Search Bar
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { onAction(DocumentsAction.SearchQueryChanged(it)) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                placeholder = { Text(stringResource(R.string.search_documents_pro)) },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                                shape = RoundedCornerShape(16.dp),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                ),
                                singleLine = true,
                                enabled = !isSelectionMode
                            )

                            // Folders Section (Dynamic)
                            FolderChipsRow(
                                folders = folders,
                                currentFilter = currentFilter,
                                onFilterSelected = { onAction(DocumentsAction.SetFilter(it)) },
                                isSelectionMode = isSelectionMode,
                                onAction = onAction
                            )

                            DocumentsListHeader(
                                sortOrder = sortOrder,
                                onSortClick = {
                                    if (isPro) {
                                        showSortDialog = true
                                    } else {
                                        onAction(DocumentsAction.SortClick)
                                    }
                                }
                            )
                            
                            DocumentsList(
                                documents = state.documents,
                                isPro = isPro,
                                selectedIds = selectedIds,
                                searchQuery = searchQuery,
                                hasActiveViewFilter = currentFilter !is FolderFilter.All || categoryFilter != null,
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
                    onScanToSign = {
                        showAddSheet = false
                        onAction(DocumentsAction.ScanToSignClick)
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

@Composable
private fun DocumentsListHeader(
    sortOrder: SortOrder,
    onSortClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.documents_header),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AssistChip(
                onClick = onSortClick,
                label = {
                    Text(
                        text = stringResource(sortOrder.labelRes()),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 132.dp)
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                shape = RoundedCornerShape(10.dp)
            )
            IconButton(
                onClick = onSortClick,
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(10.dp)
                    )
            ) {
                Icon(
                    imageVector = Icons.Default.FilterList,
                    contentDescription = stringResource(R.string.sort_title),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun DocumentsList(
    documents: List<DocumentUiModel>,
    isPro: Boolean,
    selectedIds: Set<Long>,
    searchQuery: String,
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
                    hasActiveViewFilter = hasActiveViewFilter,
                    showProOcrHint = showProOcrHint,
                    onClearSearch = { onAction(DocumentsAction.SearchQueryChanged("")) },
                    onResetFilters = {
                        onAction(DocumentsAction.SearchQueryChanged(""))
                        onAction(DocumentsAction.SetFilter(FolderFilter.All))
                        onAction(DocumentsAction.SetCategoryFilter(null))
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
                            Divider(modifier = Modifier.padding(vertical = 4.dp), thickness = 0.5.dp)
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
    onScanToSign: () -> Unit,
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
                icon = Icons.Default.Draw,
                title = stringResource(R.string.action_sign_now),
                subtitle = stringResource(R.string.scan_to_sign_hint),
                onClick = onScanToSign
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyContent(onScanClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.ImageSearch, contentDescription = null, modifier = Modifier.size(100.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
        Spacer(Modifier.height(24.dp))
        Text(text = stringResource(R.string.empty_desk_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(text = stringResource(R.string.empty_desk_message), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EmptyValueChip(text = stringResource(R.string.empty_value_local))
            EmptyValueChip(text = stringResource(R.string.empty_value_pdf))
            EmptyValueChip(text = stringResource(R.string.empty_value_ocr))
        }
        Spacer(Modifier.height(32.dp))
        Button(onClick = onScanClick) {
            Icon(Icons.Default.CameraAlt, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.scan_first_document))
        }
    }
}

@Composable
private fun EmptyValueChip(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
        contentColor = MaterialTheme.colorScheme.primary,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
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
private fun FolderChipsRow(
    folders: List<FolderItem>,
    currentFilter: FolderFilter,
    onFilterSelected: (FolderFilter) -> Unit,
    isSelectionMode: Boolean,
    onAction: (DocumentsAction) -> Unit
) {
    Column(
        modifier = Modifier.padding(top = 8.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(R.string.home_views_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FolderFilterChip(
                    label = stringResource(R.string.all_documents),
                    selected = currentFilter is FolderFilter.All,
                    onClick = { onFilterSelected(FolderFilter.All) },
                    onLongClick = null,
                    enabled = !isSelectionMode
                )
            }
            
            item {
                FolderFilterChip(
                    label = stringResource(R.string.unsorted),
                    selected = currentFilter is FolderFilter.Unfiled,
                    onClick = { onFilterSelected(FolderFilter.Unfiled) },
                    onLongClick = null,
                    enabled = !isSelectionMode
                )
            }

            item {
                FolderFilterChip(
                    label = stringResource(R.string.pending_signature_filter),
                    selected = currentFilter is FolderFilter.PendingSignature,
                    onClick = { onFilterSelected(FolderFilter.PendingSignature) },
                    onLongClick = null,
                    enabled = !isSelectionMode
                )
            }
            
            items(folders) { folder ->
                FolderFilterChip(
                    label = folder.name,
                    selected = (currentFilter as? FolderFilter.Folder)?.id == folder.id,
                    onClick = { onFilterSelected(FolderFilter.Folder(folder.id, folder.name)) },
                    onLongClick = { onAction(DocumentsAction.RequestDeleteFolder(folder)) },
                    enabled = !isSelectionMode
                )
            }
        }
    }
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

        val emptyText = if (query.isNotBlank()) {
            stringResource(R.string.search_empty_for_query, query)
        } else {
            stringResource(R.string.filtered_empty_message)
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
