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
    viewModel: DocumentsViewModel = hiltViewModel(),
    scanViewModel: ScanViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scanState by scanViewModel.uiState.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val sortOrder by viewModel.sortOrder.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val currentFilter by viewModel.currentFilter.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptic = LocalHapticFeedback.current

    val scanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        scanViewModel.handleScanResult(result.resultCode, result.data)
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
            is ScanUiState.Error -> {
                val errorMessage = when (s.message) {
                    "ERROR_NO_STORAGE" -> context.getString(R.string.error_no_storage)
                    "ERROR_PRO_LIMIT" -> context.getString(R.string.error_pro_limit_reached)
                    "ERROR_SAVE_FAILED" -> context.getString(R.string.error_save_failed)
                    else -> context.getString(R.string.error_scan_failed)
                }
                snackbarHostState.showSnackbar(errorMessage)
                scanViewModel.resetState()
            }
            else -> Unit
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is DocumentsEvent.DocumentDeleted -> {
                    snackbarHostState.showSnackbar(context.getString(R.string.document_deleted))
                }
                is DocumentsEvent.DocumentsMoved -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val result = snackbarHostState.showSnackbar(
                        message = "${event.count} ${context.getString(R.string.documents_moved_to)} ${event.folderName}",
                        actionLabel = context.getString(R.string.action_show),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.onAction(DocumentsAction.SetFilter(
                            if (event.folderId == null) FolderFilter.Unfiled 
                            else FolderFilter.Folder(event.folderId, event.folderName)
                        ))
                    }
                }
                is DocumentsEvent.Error -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    snackbarHostState.showSnackbar(event.message)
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
                else -> Unit
            }
        }
    }

    val selectedIds by viewModel.selectedIds.collectAsStateWithLifecycle()

    DocumentsScreen(
        uiState = uiState,
        scanState = scanState,
        isPro = isPro,
        sortOrder = sortOrder,
        searchQuery = searchQuery,
        selectedIds = selectedIds,
        currentFilter = currentFilter,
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
                    scanViewModel.startScan(context as Activity, scanLauncher)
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
                is DocumentsAction.ConfirmRename -> {
                    scanViewModel.confirmSave(action.name, action.uri, action.pageCount)
                }
                is DocumentsAction.CancelScan -> {
                    scanViewModel.resetState()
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
    sortOrder: SortOrder,
    searchQuery: String,
    selectedIds: Set<Long>,
    currentFilter: FolderFilter,
    folders: List<FolderItem>,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onAction: (DocumentsAction) -> Unit
) {
    var deleteTargetId by remember { mutableStateOf<Long?>(null) }
    var showSortDialog by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }
    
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
                FloatingActionButton(
                    onClick = { onAction(DocumentsAction.ScanClick) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(18.dp),
                    elevation = FloatingActionButtonDefaults.elevation(
                        defaultElevation = 3.dp,
                        pressedElevation = 5.dp,
                        focusedElevation = 3.dp,
                        hoveredElevation = 4.dp
                    ),
                    modifier = Modifier.size(64.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = stringResource(R.string.cd_scan_fab),
                        modifier = Modifier.size(28.dp)
                    )
                }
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
                        EmptyContent(onScanClick = { onAction(DocumentsAction.ScanClick) })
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
                                onAction = onAction,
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
                            message = state.message,
                            onRetryClick = { onAction(DocumentsAction.RetryClick) }
                        )
                }
            }

            if (scanState is ScanUiState.Saving) SavingOverlay()

            if (scanState is ScanUiState.RenameRequest) {
                RenameDialog(
                    defaultName = scanState.defaultName,
                    onConfirm = { name ->
                        onAction(DocumentsAction.ConfirmRename(name, scanState.pdfUri, scanState.pageCount))
                    },
                    onDismiss = { onAction(DocumentsAction.CancelScan) }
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

    deleteTargetId?.let { id ->
        DeleteConfirmDialog(
            onConfirm = {
                onAction(DocumentsAction.DeleteClick(id))
                deleteTargetId = null
            },
            onDismiss = { deleteTargetId = null }
        )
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

@Composable
private fun DocumentsList(
    documents: List<DocumentUiModel>,
    isPro: Boolean,
    selectedIds: Set<Long>,
    onAction: (DocumentsAction) -> Unit,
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
                FilteredEmptyState()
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
                onDeleteClick = { onAction(DocumentsAction.DeleteClick(doc.id)) },
                onShareClick = { onAction(DocumentsAction.ShareClick(doc)) },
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
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val backgroundColor = if (isSelected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    } else if (isDark) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f)
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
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
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        border = BorderStroke(if (isSelected) 1.5.dp else 0.5.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                ThumbnailBox(thumbnailUri = document.thumbnailUri, size = 64.dp)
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

                // Defensive Folder Chip
                document.folderName?.let { folder ->
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = folder,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // Category Badge
                if (isPro) {
                    document.categoryLabel?.let { labelRes ->
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = stringResource(labelRes),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // OCR Status Badge
                val (badgeColor, badgeText, badgeIcon, isAnimated) = when (document.ocrStatus) {
                    OcrStatus.PENDING, OcrStatus.PROCESSING -> {
                        val text = if (document.ocrStatus == OcrStatus.PENDING) 
                            stringResource(R.string.ocr_status_pending) 
                        else 
                            stringResource(R.string.ocr_status_running)
                        
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            text,
                            Icons.Default.Sync,
                            true
                        )
                    }
                    OcrStatus.FAILED -> listOf(
                        MaterialTheme.colorScheme.error,
                        stringResource(R.string.ocr_status_failed_short),
                        Icons.Default.Error,
                        false
                    )
                    else -> listOf(null, null, null, false)
                }

                if (badgeColor != null && badgeText != null && badgeIcon != null) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        color = (badgeColor as Color).copy(alpha = 0.08f),
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(0.5.dp, (badgeColor as Color).copy(alpha = 0.1f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            if (isAnimated as Boolean) {
                                val infiniteTransition = rememberInfiniteTransition(label = "ocr_sync")
                                val rotation by infiniteTransition.animateFloat(
                                    initialValue = 0f,
                                    targetValue = 360f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(1500, easing = LinearEasing),
                                        repeatMode = RepeatMode.Restart
                                    ),
                                    label = "ocr_rotation"
                                )
                                Icon(
                                    imageVector = badgeIcon as androidx.compose.ui.graphics.vector.ImageVector,
                                    contentDescription = null,
                                    modifier = Modifier.size(10.dp).graphicsLayer { rotationZ = rotation },
                                    tint = badgeColor as Color
                                )
                            } else {
                                Icon(
                                    imageVector = badgeIcon as androidx.compose.ui.graphics.vector.ImageVector,
                                    contentDescription = null,
                                    modifier = Modifier.size(10.dp),
                                    tint = badgeColor as Color
                                )
                            }
                            
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = badgeText as String,
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 9.sp,
                                color = badgeColor as Color,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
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
private fun DeleteConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_confirm_title)) },
        text = { Text(stringResource(R.string.delete_confirm_message)) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolderOptionsBottomSheet(
    folderName: String,
    documentCount: Int,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
                    contentColor = MaterialTheme.colorScheme.primary,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Folder,
                        contentDescription = null,
                        modifier = Modifier.padding(12.dp)
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = folderName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = pluralStringResource(
                            R.plurals.folder_document_count,
                            documentCount,
                            documentCount
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    FolderSheetAction(
                        icon = Icons.Default.Edit,
                        title = stringResource(R.string.rename),
                        onClick = onRename
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 56.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)
                    )
                    FolderSheetAction(
                        icon = Icons.Default.Delete,
                        title = stringResource(R.string.delete),
                        onClick = onDelete,
                        destructive = true
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderSheetAction(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    destructive: Boolean = false
) {
    val contentColor = if (destructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val iconContainerColor = if (destructive) {
        MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.08f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = iconContainerColor,
            contentColor = contentColor,
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier
                    .size(36.dp)
                    .padding(9.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        if (!destructive) {
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        } else {
            Icon(
                imageVector = Icons.Default.WarningAmber,
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun RenameFolderDialog(
    currentName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    val isError = name.trim().isEmpty() || name.length > 32

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_folder_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 32) name = it },
                    label = { Text(stringResource(R.string.folder_name_label)) },
                    singleLine = true,
                    isError = isError,
                    supportingText = {
                        if (name.length > 32) {
                            Text(stringResource(R.string.error_folder_name_too_long))
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(name) },
                enabled = !isError
            ) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun DeleteFolderConfirmDialog(
    folderName: String,
    documentCount: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_folder_title)) },
        text = {
            Column {
                Text(
                    text = "${stringResource(R.string.delete_folder_confirm_prefix)} '$folderName' ${stringResource(R.string.delete_folder_confirm_suffix)}",
                    fontWeight = FontWeight.Medium
                )
                if (documentCount > 0) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "$documentCount ${stringResource(R.string.documents_kept_explanation)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.delete_folder_action), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun SortDialog(currentOrder: SortOrder, onOrderSelected: (SortOrder) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sort_title)) },
        text = {
            Column {
                SortOption(SortOrder.DATE_DESC, currentOrder, onOrderSelected)
                SortOption(SortOrder.DATE_ASC, currentOrder, onOrderSelected)
                SortOption(SortOrder.NAME_ASC, currentOrder, onOrderSelected)
                SortOption(SortOrder.NAME_DESC, currentOrder, onOrderSelected)
            }
        },
        confirmButton = {}
    )
}

@Composable
private fun SortOption(order: SortOrder, current: SortOrder, onSelected: (SortOrder) -> Unit) {
    val label = when (order) {
        SortOrder.DATE_DESC -> stringResource(R.string.sort_date_desc)
        SortOrder.DATE_ASC -> stringResource(R.string.sort_date_asc)
        SortOrder.NAME_ASC -> stringResource(R.string.sort_name_asc)
        SortOrder.NAME_DESC -> stringResource(R.string.sort_name_desc)
        SortOrder.SIZE_DESC -> stringResource(R.string.sort_page_count)
        SortOrder.PAGE_COUNT_DESC -> stringResource(R.plurals.page_count, 99) // Placeholder logic
    }
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onSelected(order) }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = order == current, onClick = null)
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

@Composable
private fun RenameDialog(defaultName: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(defaultName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_dialog_title)) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text(stringResource(R.string.rename_hint)) }, singleLine = true) },
        confirmButton = { TextButton(onClick = { if (text.isNotBlank()) onConfirm(text) }) { Text(stringResource(R.string.confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionTopAppBar(
    selectedCount: Int,
    onClearSelection: () -> Unit,
    onMoveClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    TopAppBar(
        title = {
            Text(
                text = stringResource(R.string.selection_count, selectedCount),
                style = MaterialTheme.typography.titleMedium
            )
        },
        navigationIcon = {
            IconButton(onClick = onClearSelection) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.cd_clear_selection)
                )
            }
        },
        actions = {
            IconButton(onClick = onMoveClick) {
                Icon(
                    imageVector = Icons.Default.CreateNewFolder,
                    contentDescription = stringResource(R.string.cd_move_to_folder)
                )
            }
            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = stringResource(R.string.cd_delete_selected)
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface
        )
    )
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
            text = stringResource(R.string.folders),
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
private fun MoveToFolderDialog(
    folders: List<FolderItem>,
    onMove: (Long?) -> Unit,
    onCreateAndMove: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("In Ordner verschieben") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // New Folder Option
                ListItem(
                    headlineContent = { Text("Neuer Ordner...", color = MaterialTheme.colorScheme.primary) },
                    leadingContent = { Icon(Icons.Default.CreateNewFolder, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.clickable { showCreateDialog = true }
                )
                
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), thickness = 0.5.dp)
                
                // Existing Folders
                LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                    item {
                        ListItem(
                            headlineContent = { Text("Hauptverzeichnis (Kein Ordner)") },
                            leadingContent = { Icon(Icons.Default.FolderOpen, contentDescription = null) },
                            modifier = Modifier.clickable { onMove(null) }
                        )
                    }
                    items(folders) { folder ->
                        ListItem(
                            headlineContent = { Text(folder.name) },
                            leadingContent = { Icon(Icons.Default.Folder, contentDescription = null) },
                            modifier = Modifier.clickable { onMove(folder.id) }
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Neuer Ordner") },
            text = {
                Column {
                    OutlinedTextField(
                        value = newFolderName,
                        onValueChange = { if (it.length <= 32) newFolderName = it },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        supportingText = {
                            Text(
                                text = "${newFolderName.length}/32",
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.End
                            )
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newFolderName.isNotBlank()) {
                            onCreateAndMove(newFolderName)
                            showCreateDialog = false
                        }
                    },
                    enabled = newFolderName.isNotBlank()
                ) { Text("Erstellen & Verschieben") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun FilteredEmptyState() {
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
        Text(
            text = stringResource(R.string.filtered_empty_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            textAlign = TextAlign.Center
        )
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
