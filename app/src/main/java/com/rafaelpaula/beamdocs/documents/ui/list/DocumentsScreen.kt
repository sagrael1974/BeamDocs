package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.activity.compose.BackHandler
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamSectionHeader
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.components.CreateFolderDialog
import com.rafaelpaula.beamdocs.documents.ui.list.components.*
import com.rafaelpaula.beamdocs.documents.ui.list.home.FoldersSection
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeDashboardContent
import com.rafaelpaula.beamdocs.documents.ui.list.home.selectedViewLabel
import com.rafaelpaula.beamdocs.scanner.ui.ScanUiState


// ─────────────────────────────────────────────
// Screen – pure stateless Composable
// ─────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentsScreen(
    topLevelMode: DocumentsTopLevelMode,
    uiState: DocumentsUiState,
    scanState: ScanUiState,
    isPro: Boolean,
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
    var moveRequest by remember { mutableStateOf<MoveRequest?>(null) }
    var isSearchMode by remember { mutableStateOf(searchQuery.isNotEmpty()) }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    val isSelectionMode = selectedIds.isNotEmpty()
    val hasActiveHomeDrillDown =
        currentFilter !is FolderFilter.All || categoryFilter != null || quickFilter != null
    val isAtTopLevelRoot = currentFilter is FolderFilter.All && categoryFilter == null && quickFilter == null
    val showHomeDashboard = topLevelMode == DocumentsTopLevelMode.Home &&
        uiState is DocumentsUiState.Success &&
        !isSearchMode &&
        !isSelectionMode &&
        isAtTopLevelRoot
    val showFoldersRoot = topLevelMode == DocumentsTopLevelMode.Folders &&
        uiState is DocumentsUiState.Success &&
        !isSearchMode &&
        !isSelectionMode &&
        isAtTopLevelRoot
    val contentState = when (uiState) {
        is DocumentsUiState.Loading -> DocumentsContentState.Loading
        is DocumentsUiState.Empty -> DocumentsContentState.Empty
        is DocumentsUiState.Success -> DocumentsContentState.Success
        is DocumentsUiState.Error -> DocumentsContentState.Error
    }

    BackHandler(enabled = isSearchMode) {
        isSearchMode = false
        onAction(DocumentsAction.SearchQueryChanged(""))
    }

    BackHandler(enabled = isSelectionMode) {
        moveRequest = null
        onAction(DocumentsAction.ClearSelection)
    }

    BackHandler(enabled = !isSearchMode && !isSelectionMode && moveRequest == null && hasActiveHomeDrillDown) {
        onAction(DocumentsAction.SearchQueryChanged(""))
        onAction(DocumentsAction.SetFilter(FolderFilter.All))
        onAction(DocumentsAction.SetCategoryFilter(null))
        onAction(DocumentsAction.SetQuickFilter(null))
    }

    val handleAction: (DocumentsAction) -> Unit = { action ->
        when (action) {
            is DocumentsAction.SingleMoveOpened -> {
                moveRequest = MoveRequest.Single(action.documentId)
                onAction(action)
            }
            else -> onAction(action)
        }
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
            } else if (showFoldersRoot) {
                TopAppBar(
                    title = { Text(stringResource(R.string.folders)) },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            } else {
                TopAppBar(
                    title = {
                        Text(
                            text = if (topLevelMode == DocumentsTopLevelMode.Folders) {
                                selectedViewLabel(currentFilter, quickFilter, folders)
                            } else {
                                stringResource(R.string.documents_header)
                            }
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                onAction(DocumentsAction.SearchQueryChanged(""))
                                onAction(DocumentsAction.SetFilter(FolderFilter.All))
                                onAction(DocumentsAction.SetCategoryFilter(null))
                                onAction(DocumentsAction.SetQuickFilter(null))
                            }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back)
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { isSearchMode = true }) {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = stringResource(R.string.search_documents_pro),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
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
                        if (topLevelMode == DocumentsTopLevelMode.Folders) {
                            FoldersRootContent(
                                documents = emptyList(),
                                folders = folders,
                                onUnfiledClick = { onAction(DocumentsAction.SetFilter(FolderFilter.Unfiled)) },
                                onFolderClick = {
                                    onAction(DocumentsAction.SetFilter(FolderFilter.Folder(it.id, it.name)))
                                },
                                onFolderOptionsClick = { onAction(DocumentsAction.RequestDeleteFolder(it)) },
                                onCreateFolder = { onAction(DocumentsAction.CreateFolder(it)) }
                            )
                        } else {
                            HomeDashboardContent(
                                documents = emptyList(),
                                folders = folders,
                                counts = HomeViewCounts(), // Empty state
                                homeReminders = emptyList(),
                                allReminderCount = 0,
                                onSearchClick = { isSearchMode = true },
                                onSettingsClick = { onAction(DocumentsAction.SettingsClick) },
                                onDocumentClick = { },
                                onDocumentLongClick = { },
                                onDocumentMenuAction = handleAction,
                                selectedIds = selectedIds,
                                onUnfiledClick = { },
                                onFolderClick = { },
                                onFolderOptionsClick = { },
                                onCreateFolder = { onAction(DocumentsAction.CreateFolder(it)) },
                                onSortClick = { },
                                onQuickFilterSelected = { onAction(DocumentsAction.SetQuickFilter(it)) },
                                onReminderClick = { },
                                onViewAllRemindersClick = { onAction(DocumentsAction.ViewAllRemindersClick) },
                                onScanClick = { onAction(DocumentsAction.ScanClick) },
                                onImportClick = { onAction(DocumentsAction.ImportPdfClick) }
                            )
                        }
                    DocumentsContentState.Success -> {
                        val state = uiState as? DocumentsUiState.Success ?: return@AnimatedContent
                        if (showHomeDashboard) {
                            HomeDashboardContent(
                                documents = state.documents,
                                folders = folders,
                                counts = state.homeViewCounts,
                                homeReminders = state.homeReminders,
                                allReminderCount = state.allReminders.size,
                                selectedIds = selectedIds,
                                onSearchClick = { isSearchMode = true },
                                onSettingsClick = { onAction(DocumentsAction.SettingsClick) },
                                onDocumentClick = { onAction(DocumentsAction.DocumentClick(it.id)) },
                                onDocumentLongClick = { onAction(DocumentsAction.ToggleSelection(it.id)) },
                                onDocumentMenuAction = handleAction,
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
                                onReminderClick = { onAction(DocumentsAction.DocumentClick(it.documentId)) },
                                onViewAllRemindersClick = { onAction(DocumentsAction.ViewAllRemindersClick) },
                                onScanClick = { onAction(DocumentsAction.ScanClick) },
                                onImportClick = { onAction(DocumentsAction.ImportPdfClick) }
                            )
                        } else if (showFoldersRoot) {
                            FoldersRootContent(
                                documents = state.documents,
                                folders = folders,
                                onUnfiledClick = { onAction(DocumentsAction.SetFilter(FolderFilter.Unfiled)) },
                                onFolderClick = {
                                    onAction(DocumentsAction.SetFilter(FolderFilter.Folder(it.id, it.name)))
                                },
                                onFolderOptionsClick = { onAction(DocumentsAction.RequestDeleteFolder(it)) },
                                onCreateFolder = { onAction(DocumentsAction.CreateFolder(it)) }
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
                                    onAction = handleAction,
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

            val activeMoveRequest = moveRequest
            if (activeMoveRequest != null) {
                val documents = (uiState as? DocumentsUiState.Success)?.documents.orEmpty()
                val dialogSelection = activeMoveRequest.resolveDialogSelection(
                    documents = documents,
                    selectedIds = selectedIds
                )
                MoveToFolderDialog(
                    folders = folders,
                    selectedFolderId = dialogSelection.folderId,
                    showSelectedFolderCheck = dialogSelection.isKnown,
                    onMove = { folderId ->
                        when (activeMoveRequest) {
                            MoveRequest.Bulk -> onAction(DocumentsAction.MoveToFolder(folderId))
                            is MoveRequest.Single -> onAction(
                                DocumentsAction.MoveDocumentToFolder(activeMoveRequest.documentId, folderId)
                            )
                        }
                        moveRequest = null
                    },
                    onCreateAndMove = { name ->
                        when (activeMoveRequest) {
                            MoveRequest.Bulk -> onAction(DocumentsAction.CreateAndMoveToFolder(name))
                            is MoveRequest.Single -> onAction(
                                DocumentsAction.CreateAndMoveDocumentToFolder(activeMoveRequest.documentId, name)
                            )
                        }
                        moveRequest = null
                    },
                    onDismiss = { moveRequest = null }
                )
            }

            if (isSelectionMode) {
                BulkActionBar(
                    selectedCount = selectedIds.size,
                    onMoveClick = {
                        onAction(DocumentsAction.BulkMoveOpened)
                        moveRequest = MoveRequest.Bulk
                    },
                    onShareClick = {
                        onAction(DocumentsAction.ShareSelected)
                    },
                    onMarkToSignClick = {
                        onAction(DocumentsAction.MarkSelectedToSign)
                    },
                    onDeleteClick = {
                        onAction(DocumentsAction.DeleteSelected)
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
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

private sealed class MoveRequest {
    data object Bulk : MoveRequest()
    data class Single(val documentId: Long) : MoveRequest()
}

private data class MoveDialogSelection(
    val isKnown: Boolean,
    val folderId: Long?
)

private fun MoveRequest.resolveDialogSelection(
    documents: List<DocumentUiModel>,
    selectedIds: Set<Long>
): MoveDialogSelection {
    val moveDocuments = when (this) {
        MoveRequest.Bulk -> documents.filter { it.id in selectedIds }
        is MoveRequest.Single -> documents.filter { it.id == documentId }
    }
    if (moveDocuments.isEmpty()) {
        return MoveDialogSelection(isKnown = false, folderId = null)
    }

    val firstFolderId = moveDocuments.first().folderId
    val hasSingleTarget = moveDocuments.all { it.folderId == firstFolderId }
    return MoveDialogSelection(
        isKnown = hasSingleTarget,
        folderId = firstFolderId.takeIf { hasSingleTarget }
    )
}

@Composable
private fun FoldersRootContent(
    documents: List<DocumentUiModel>,
    folders: List<FolderItem>,
    onUnfiledClick: () -> Unit,
    onFolderClick: (FolderItem) -> Unit,
    onFolderOptionsClick: (FolderItem) -> Unit,
    onCreateFolder: (String) -> Unit
) {
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    val folderDocumentCounts = remember(documents) {
        documents
            .mapNotNull { document -> document.folderId }
            .groupingBy { it }
            .eachCount()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = BeamUi.space16,
            top = BeamUi.space16,
            end = BeamUi.space16,
            bottom = BeamUi.listBottomActionPadding
        ),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
    ) {
        item {
            FoldersSection(
                folders = folders,
                unfiledCount = documents.count { it.folderId == null },
                folderDocumentCounts = folderDocumentCounts,
                onUnfiledClick = onUnfiledClick,
                onFolderClick = onFolderClick,
                onFolderOptionsClick = onFolderOptionsClick,
                onNewFolderClick = { showCreateFolderDialog = true }
            )
        }
        if (folders.isEmpty()) {
            item {
                Surface(
                    color = BeamSurface.surfaceRaised,
                    shape = RoundedCornerShape(BeamRadius.md),
                    border = androidx.compose.foundation.BorderStroke(
                        BeamUi.borderHairline,
                        BeamSurface.borderSubtle
                    )
                ) {
                    Text(
                        text = stringResource(R.string.home_next_step_hint),
                        style = BeamType.cardMeta,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(BeamUi.space16)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchTopAppBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val palette = BeamColors.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Surface(
        modifier = Modifier.statusBarsPadding(),
        color = MaterialTheme.colorScheme.background
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = BeamUi.space8,
                    top = BeamUi.space8,
                    end = BeamUi.space16,
                    bottom = BeamUi.space8
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose, modifier = Modifier.size(BeamUi.minTouchTarget)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
            }
            Spacer(Modifier.width(BeamUi.space8))
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(BeamUi.minTouchTarget)
                    .clip(RoundedCornerShape(BeamRadius.pill))
                    .background(palette.surfaceMuted)
                    .padding(start = BeamUi.space16, end = BeamUi.space4),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
                Spacer(Modifier.width(BeamUi.space12))
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester),
                    singleLine = true,
                    textStyle = BeamType.buttonLabel.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.search_documents_pro),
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
                AnimatedVisibility(
                    visible = query.isNotEmpty(),
                    enter = fadeIn() + scaleIn(),
                    exit = fadeOut() + scaleOut()
                ) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.size(BeamUi.minTouchTarget)
                    ) {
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
    }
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
