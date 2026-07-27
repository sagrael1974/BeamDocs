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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelHeader
import com.rafaelpaula.beamdocs.core.ui.components.BeamTopLevelSearchButton
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.components.BeamSectionHeader
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.components.*
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubContent
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubCreatedFolderEvent
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeDashboardContent
import com.rafaelpaula.beamdocs.documents.ui.list.home.selectedViewLabel


// ─────────────────────────────────────────────
// Screen – pure stateless Composable
// ─────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentsScreen(
    topLevelMode: DocumentsTopLevelMode,
    documentListFilter: DocumentListFilter? = null,
    forceDocumentList: Boolean = false,
    uiState: DocumentsUiState,
    isScanning: Boolean,
    isSaving: Boolean,
    importPdfEnabled: Boolean = true,
    sortOrder: SortOrder,
    searchQuery: String,
    folderSearchQuery: String = "",
    folderSearchUiState: FolderHubSearchUiState = FolderHubSearchUiState(rawQuery = folderSearchQuery),
    folderCreatedFromSearch: FolderHubCreatedFolderEvent? = null,
    foldersTabReselectionVersion: Int = 0,
    selectedIds: Set<Long>,
    bulkMoveRequestVersion: Int = 0,
    currentFilter: FolderFilter,
    categoryFilter: String?,
    quickFilter: QuickFilter?,
    folders: List<FolderItem>,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onHomeEmptyChanged: (Boolean) -> Unit = {},
    onFoldersRootWithoutCustomFoldersVisibleChanged: (Boolean) -> Unit = {},
    onRequestThumbnail: (Long, String?) -> Unit = { _, _ -> },
    onDocumentPressStart: (DocumentUiModel) -> Unit = {},
    onDocumentMenuExpandedChange: (Boolean) -> Unit = {},
    onNavigateBackFromDocumentList: (() -> Unit)? = null,
    onFolderSearchQueryChange: (String) -> Unit = {},
    onAction: (DocumentsAction) -> Unit
) {


    var showSortDialog by remember { mutableStateOf(false) }
    var moveRequest by remember { mutableStateOf<MoveRequest?>(null) }
    var isSearchMode by remember { mutableStateOf(searchQuery.isNotEmpty()) }

    LaunchedEffect(bulkMoveRequestVersion) {
        if (bulkMoveRequestVersion > 0) {
            moveRequest = MoveRequest.Bulk
        }
    }

    LaunchedEffect(documentListFilter) {
        if (documentListFilter != null) {
            isSearchMode = false
        }
    }

    val listState = rememberLazyListState()
    val topLevelHeaderScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        }
    }

    val isSelectionMode = selectedIds.isNotEmpty()
    val hasActiveHomeDrillDown =
        currentFilter !is FolderFilter.All || categoryFilter != null || quickFilter != null
    val isAtTopLevelRoot = currentFilter is FolderFilter.All && categoryFilter == null && quickFilter == null
    val showHomeDashboard = topLevelMode == DocumentsTopLevelMode.Home &&
        uiState is DocumentsUiState.Success &&
        !isSearchMode &&
        isAtTopLevelRoot &&
        !forceDocumentList
    val isFoldersRoot = topLevelMode == DocumentsTopLevelMode.Folders &&
        !isSelectionMode &&
        isAtTopLevelRoot
    val isFavoritesRoot = topLevelMode == DocumentsTopLevelMode.Favorites &&
        !isSelectionMode &&
        isAtTopLevelRoot
    val showFoldersRoot = topLevelMode == DocumentsTopLevelMode.Folders &&
        !isSelectionMode &&
        isAtTopLevelRoot &&
        (uiState is DocumentsUiState.Success || uiState is DocumentsUiState.Empty || uiState is DocumentsUiState.Loading)
    val contentState = when (uiState) {
        is DocumentsUiState.Loading ->
            if (topLevelMode == DocumentsTopLevelMode.Folders) DocumentsContentState.Empty
            else DocumentsContentState.Loading
        is DocumentsUiState.Empty -> DocumentsContentState.Empty
        is DocumentsUiState.Success -> DocumentsContentState.Success
        is DocumentsUiState.Error -> DocumentsContentState.Error
    }
    val showHomeEmptyWelcome = topLevelMode == DocumentsTopLevelMode.Home &&
        uiState is DocumentsUiState.Empty &&
        !isSearchMode &&
        !isSelectionMode &&
        !forceDocumentList
    val hasDocumentsForOverflow = (uiState as? DocumentsUiState.Success)
        ?.documents
        .orEmpty()
        .isNotEmpty()

    LaunchedEffect(showHomeEmptyWelcome) {
        onHomeEmptyChanged(showHomeEmptyWelcome)
    }
    LaunchedEffect(topLevelMode, showFoldersRoot) {
        if (topLevelMode != DocumentsTopLevelMode.Folders || !showFoldersRoot) {
            onFoldersRootWithoutCustomFoldersVisibleChanged(false)
        }
    }

    BackHandler(enabled = isSearchMode) {
        isSearchMode = false
        onAction(DocumentsAction.SearchQueryChanged(""))
    }

    BackHandler(enabled = isSelectionMode) {
        moveRequest = null
        onAction(DocumentsAction.ClearSelection)
    }

    BackHandler(
        enabled = !isSearchMode &&
            !isSelectionMode &&
            moveRequest == null &&
            (hasActiveHomeDrillDown || onNavigateBackFromDocumentList != null)
    ) {
        if (onNavigateBackFromDocumentList != null) {
            onNavigateBackFromDocumentList()
        } else {
            onAction(DocumentsAction.SearchQueryChanged(""))
            onAction(DocumentsAction.SetFilter(FolderFilter.All))
            onAction(DocumentsAction.SetCategoryFilter(null))
            onAction(DocumentsAction.SetQuickFilter(null))
        }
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
            if (isFoldersRoot) {
                FoldersRootTopBar()
            } else if (isFavoritesRoot) {
                FavoritesRootTopBar(
                    searchMode = isSearchMode,
                    searchQuery = searchQuery,
                    scrolled = topLevelHeaderScrolled,
                    onSearchClick = { isSearchMode = true },
                    onSearchQueryChange = { onAction(DocumentsAction.SearchQueryChanged(it)) },
                    onSearchClose = {
                        isSearchMode = false
                        onAction(DocumentsAction.SearchQueryChanged(""))
                    }
                )
            } else if (showHomeDashboard || showHomeEmptyWelcome) {
                // Dashboard and first-start states render their own brand/header.
            } else if (isSearchMode) {
                SearchTopAppBar(
                    query = searchQuery,
                    onQueryChange = { onAction(DocumentsAction.SearchQueryChanged(it)) },
                    placeholder = stringResource(R.string.search_documents_pro),
                    onClose = {
                        isSearchMode = false
                        onAction(DocumentsAction.SearchQueryChanged(""))
                    }
                )
            } else {
                DocumentsTopBar(
                    title = documentListFilter?.let { stringResource(it.titleRes()) }
                        ?: if (topLevelMode == DocumentsTopLevelMode.Folders) {
                            selectedViewLabel(currentFilter, quickFilter, folders)
                        } else {
                            stringResource(R.string.documents_header)
                        },
                    selectionCount = selectedIds.size,
                    onNavigateBack = {
                        if (onNavigateBackFromDocumentList != null) {
                            onNavigateBackFromDocumentList()
                        } else {
                            onAction(DocumentsAction.SearchQueryChanged(""))
                            onAction(DocumentsAction.SetFilter(FolderFilter.All))
                            onAction(DocumentsAction.SetCategoryFilter(null))
                            onAction(DocumentsAction.SetQuickFilter(null))
                        }
                    },
                    onSearchClick = { isSearchMode = true },
                    onClearSelection = { onAction(DocumentsAction.ClearSelection) },
                    showOverflowMenu = forceDocumentList && hasDocumentsForOverflow,
                    importPdfEnabled = importPdfEnabled,
                    onImportPdfClick = { onAction(DocumentsAction.ImportPdfClick) },
                    onSortClick = { showSortDialog = true }
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val fontScale = LocalDensity.current.fontScale
            val layoutMetrics = BeamUi.layoutFor(
                width = maxWidth,
                height = maxHeight,
                fontScale = fontScale
            )
            val adaptivePolicy = layoutMetrics.adaptivePolicy
            val topLevelScrollableBottomPadding = BeamUi.topLevelScrollableBottomPadding(adaptivePolicy)
            val documentListHorizontalPadding = layoutMetrics.screenPaddingHorizontal
            val documentListBottomPadding = when {
                topLevelMode == DocumentsTopLevelMode.Folders -> BeamUi.topLevelBottomShellListPadding
                else -> topLevelScrollableBottomPadding
            }
            AnimatedContent(
                targetState = contentState,
                label = "ui_state_content",
                transitionSpec = {
                    fadeIn(
                        animationSpec = tween(
                            durationMillis = BeamMotion.durationScreenTransition,
                            easing = BeamMotion.easingStandard
                        )
                    ) togetherWith fadeOut(
                        animationSpec = tween(durationMillis = BeamMotion.durationFadeOut)
                    )
                }
            ) { targetState ->
                when (targetState) {
                    DocumentsContentState.Loading -> LoadingContent()
                    DocumentsContentState.Empty ->
                        if (topLevelMode == DocumentsTopLevelMode.Folders) {
                            FolderHubContent(
                                documents = emptyList(),
                                folders = folders,
                                reminders = emptyList(),
                                isLoading = uiState is DocumentsUiState.Loading,
                                searchQuery = folderSearchQuery,
                                searchUiState = folderSearchUiState,
                                folderCreatedFromSearch = folderCreatedFromSearch,
                                tabReselectionVersion = foldersTabReselectionVersion,
                                searchActive = false,
                                activeQuickFilter = quickFilter,
                                onSearchQueryChange = onFolderSearchQueryChange,
                                onQuickFilterSelected = { onAction(DocumentsAction.SetQuickFilter(it)) },
                                onDocumentListFilterSelected = {
                                    onAction(DocumentsAction.OpenDocumentListFilter(it))
                                },
                                onViewAllRemindersClick = { onAction(DocumentsAction.ViewAllRemindersClick) },
                                onDocumentPressStart = onDocumentPressStart,
                                onDocumentAction = handleAction,
                                onRequestThumbnail = onRequestThumbnail,
                                onFolderClick = {
                                    onAction(DocumentsAction.SetFilter(FolderFilter.Folder(it.id, it.name)))
                                },
                                onFolderOptionsClick = { onAction(DocumentsAction.RequestDeleteFolder(it)) },
                                onCreateFolder = { onAction(DocumentsAction.CreateFolder(it)) },
                                onCreateFolderFromSearch = { onAction(DocumentsAction.CreateFolderFromSearch(it)) },
                                onRootWithoutCustomFoldersVisibleChanged =
                                    onFoldersRootWithoutCustomFoldersVisibleChanged
                            )
                        } else if (topLevelMode == DocumentsTopLevelMode.Favorites) {
                            FavoritesEmptyState(
                                modifier = Modifier
                                    .fillMaxSize(),
                                horizontalPadding = documentListHorizontalPadding + BeamUi.space12,
                                bottomContentPadding = documentListBottomPadding
                            )
                        } else if (topLevelMode == DocumentsTopLevelMode.Home && isSearchMode) {
                            DocumentsList(
                                documents = emptyList(),
                                selectedIds = selectedIds,
                                searchQuery = searchQuery,
                                documentListFilter = documentListFilter,
                                currentFilter = currentFilter,
                                quickFilter = quickFilter,
                                hasActiveViewFilter = currentFilter !is FolderFilter.All || categoryFilter != null || quickFilter != null,
                                onAction = handleAction,
                                onRequestThumbnail = onRequestThumbnail,
                                showNextStepHint = false,
                                listState = listState,
                                bottomContentPadding = documentListBottomPadding,
                                horizontalContentPadding = documentListHorizontalPadding,
                                onDocumentMenuExpandedChange = onDocumentMenuExpandedChange,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (forceDocumentList) {
                            DocumentsList(
                                documents = emptyList(),
                                selectedIds = selectedIds,
                                searchQuery = searchQuery,
                                documentListFilter = documentListFilter,
                                currentFilter = currentFilter,
                                quickFilter = quickFilter,
                                hasActiveViewFilter = currentFilter !is FolderFilter.All || categoryFilter != null || quickFilter != null,
                                onAction = handleAction,
                                onRequestThumbnail = onRequestThumbnail,
                                showNextStepHint = false,
                                listState = listState,
                                bottomContentPadding = documentListBottomPadding,
                                horizontalContentPadding = documentListHorizontalPadding,
                                onDocumentMenuExpandedChange = onDocumentMenuExpandedChange,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            HomeDashboardContent(
                                documents = emptyList(),
                                folders = folders,
                                counts = HomeViewCounts(), // Empty state
                                remindersByDocumentId = emptyMap(),
                                onSearchClick = { isSearchMode = true },
                                onSettingsClick = { onAction(DocumentsAction.SettingsClick) },
                                onDocumentClick = { },
                                onDocumentLongClick = { },
                                onDocumentMenuAction = handleAction,
                                onClearSelection = { onAction(DocumentsAction.ClearSelection) },
                                selectedIds = selectedIds,
                                onUnfiledClick = { },
                                onFolderClick = { },
                                onFolderOptionsClick = { },
                                onCreateFolder = { onAction(DocumentsAction.CreateFolder(it)) },
                                onScanClick = { onAction(DocumentsAction.ScanClick) },
                                importPdfEnabled = importPdfEnabled,
                                onImportPdfClick = { onAction(DocumentsAction.ImportPdfClick) },
                                onViewAllDocumentsClick = { onAction(DocumentsAction.ViewAllDocumentsClick) },
                                onQuickFilterSelected = { onAction(DocumentsAction.SetQuickFilter(it)) },
                                onRequestThumbnail = onRequestThumbnail,
                                onDocumentMenuExpandedChange = onDocumentMenuExpandedChange
                            )
                        }
                    DocumentsContentState.Success -> {
                        val state = uiState as? DocumentsUiState.Success ?: return@AnimatedContent
                        val remindersByDocumentId = remember(state.allReminders) {
                            state.allReminders.associateBy { it.documentId }
                        }
                        if (showHomeDashboard) {
                            HomeDashboardContent(
                                documents = state.documents,
                                folders = folders,
                                counts = state.homeViewCounts,
                                remindersByDocumentId = remindersByDocumentId,
                                selectedIds = selectedIds,
                                onSearchClick = { isSearchMode = true },
                                onSettingsClick = { onAction(DocumentsAction.SettingsClick) },
                                onDocumentClick = { onAction(DocumentsAction.DocumentClick(it)) },
                                onDocumentPressStart = onDocumentPressStart,
                                onDocumentLongClick = { onAction(DocumentsAction.ToggleSelection(it.id)) },
                                onDocumentMenuAction = handleAction,
                                onClearSelection = { onAction(DocumentsAction.ClearSelection) },
                                onUnfiledClick = { onAction(DocumentsAction.SetFilter(FolderFilter.Unfiled)) },
                                onFolderClick = { onAction(DocumentsAction.SetFilter(FolderFilter.Folder(it.id, it.name))) },
                                onFolderOptionsClick = { onAction(DocumentsAction.RequestDeleteFolder(it)) },
                                onCreateFolder = { onAction(DocumentsAction.CreateFolder(it)) },
                                onScanClick = { onAction(DocumentsAction.ScanClick) },
                                importPdfEnabled = importPdfEnabled,
                                onImportPdfClick = { onAction(DocumentsAction.ImportPdfClick) },
                                onViewAllDocumentsClick = { onAction(DocumentsAction.ViewAllDocumentsClick) },
                                onQuickFilterSelected = { onAction(DocumentsAction.SetQuickFilter(it)) },
                                onRequestThumbnail = onRequestThumbnail,
                                onDocumentMenuExpandedChange = onDocumentMenuExpandedChange
                            )
                        } else if (showFoldersRoot) {
                            FolderHubContent(
                                documents = state.documents,
                                folders = folders,
                                reminders = state.allReminders,
                                isLoading = false,
                                searchQuery = folderSearchQuery,
                                searchUiState = folderSearchUiState,
                                folderCreatedFromSearch = folderCreatedFromSearch,
                                tabReselectionVersion = foldersTabReselectionVersion,
                                searchActive = false,
                                activeQuickFilter = quickFilter,
                                onSearchQueryChange = onFolderSearchQueryChange,
                                onQuickFilterSelected = { onAction(DocumentsAction.SetQuickFilter(it)) },
                                onDocumentListFilterSelected = {
                                    onAction(DocumentsAction.OpenDocumentListFilter(it))
                                },
                                onViewAllRemindersClick = { onAction(DocumentsAction.ViewAllRemindersClick) },
                                onDocumentPressStart = onDocumentPressStart,
                                onDocumentAction = handleAction,
                                onRequestThumbnail = onRequestThumbnail,
                                onFolderClick = {
                                    onAction(DocumentsAction.SetFilter(FolderFilter.Folder(it.id, it.name)))
                                },
                                onFolderOptionsClick = { onAction(DocumentsAction.RequestDeleteFolder(it)) },
                                onCreateFolder = { onAction(DocumentsAction.CreateFolder(it)) },
                                onCreateFolderFromSearch = { onAction(DocumentsAction.CreateFolderFromSearch(it)) },
                                onRootWithoutCustomFoldersVisibleChanged =
                                    onFoldersRootWithoutCustomFoldersVisibleChanged
                            )
                        } else if (
                            topLevelMode == DocumentsTopLevelMode.Favorites &&
                            state.documents.isEmpty() &&
                            searchQuery.isBlank()
                        ) {
                            FavoritesEmptyState(
                                modifier = Modifier
                                    .fillMaxSize(),
                                horizontalPadding = documentListHorizontalPadding + BeamUi.space12,
                                bottomContentPadding = documentListBottomPadding
                            )
                        } else {
                            val hideHeaderToolbarForEmptyFolder = shouldHideHeaderToolbarForEmptyFolder(
                                isSearchMode = isSearchMode,
                                currentFilter = currentFilter,
                                documentCount = state.documents.size
                            )
                            Column(modifier = Modifier.fillMaxSize()) {
                                if (
                                    !isSearchMode &&
                                    topLevelMode != DocumentsTopLevelMode.Favorites &&
                                    !forceDocumentList &&
                                    !hideHeaderToolbarForEmptyFolder
                                ) {
                                    DocumentsHeaderToolbar(
                                        sortOrder = sortOrder,
                                        currentFilter = currentFilter,
                                        activeQuickFilter = quickFilter,
                                        selectedDocumentCount = state.documents.size,
                                        counts = state.homeViewCounts,
                                        folders = folders,
                                        onSortClick = { showSortDialog = true },
                                        showOverflowMenu = state.documents.isNotEmpty(),
                                        importPdfEnabled = importPdfEnabled,
                                        onImportPdfClick = { onAction(DocumentsAction.ImportPdfClick) },
                                        enabled = !isSelectionMode
                                    )
                                }

                                DocumentsList(
                                    documents = state.documents,
                                    selectedIds = selectedIds,
                                    remindersByDocumentId = remindersByDocumentId,
                                    searchQuery = searchQuery,
                                    documentListFilter = documentListFilter,
                                    currentFilter = currentFilter,
                                    quickFilter = quickFilter,
                                    hasActiveViewFilter = currentFilter !is FolderFilter.All || categoryFilter != null || quickFilter != null,
                                    onAction = handleAction,
                                    onDocumentPressStart = onDocumentPressStart,
                                    onRequestThumbnail = onRequestThumbnail,
                                    showNextStepHint = folders.isEmpty() &&
                                        state.documents.isNotEmpty() &&
                                        searchQuery.isEmpty() &&
                                        currentFilter is FolderFilter.All &&
                                        !isSelectionMode,
                                    listState = listState,
                                    bottomContentPadding = documentListBottomPadding,
                                    horizontalContentPadding = documentListHorizontalPadding,
                                    onDocumentMenuExpandedChange = onDocumentMenuExpandedChange,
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

            if (isSaving) SavingOverlay()
            if (isScanning) ScannerLoadingOverlay()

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

internal fun shouldHideHeaderToolbarForEmptyFolder(
    isSearchMode: Boolean,
    currentFilter: FolderFilter,
    documentCount: Int
): Boolean =
    !isSearchMode &&
        currentFilter is FolderFilter.Folder &&
        documentCount == 0

private fun DocumentListFilter.titleRes(): Int =
    when (this) {
        DocumentListFilter.ALL -> R.string.documents_header
        DocumentListFilter.RECENT -> R.string.quick_filter_recent
        DocumentListFilter.UNASSIGNED -> R.string.folders_unfiled_title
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
private fun FavoritesRootTopBar(
    searchMode: Boolean,
    searchQuery: String,
    scrolled: Boolean,
    onSearchClick: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchClose: () -> Unit
) {
    Surface(
        modifier = Modifier
            .statusBarsPadding()
            .padding(top = BeamUi.space8)
            .animateContentSize(
                animationSpec = tween(
                    durationMillis = BeamMotion.durationSheet,
                    easing = BeamMotion.easingStandard
                )
            ),
        color = MaterialTheme.colorScheme.background
    ) {
        AnimatedContent(
            targetState = searchMode,
            label = "favorites_search_top_bar_transition",
            transitionSpec = {
                fadeIn(
                    animationSpec = tween(
                        durationMillis = BeamMotion.durationColor,
                        delayMillis = BeamMotion.delaySearchEnter,
                        easing = BeamMotion.easingStandard
                    )
                ) togetherWith fadeOut(
                    animationSpec = tween(durationMillis = BeamMotion.durationQuickExit)
                ) using
                    SizeTransform(clip = false)
            }
        ) { isSearchActive ->
            if (isSearchActive) {
                SearchTopAppBar(
                    query = searchQuery,
                    onQueryChange = onSearchQueryChange,
                    placeholder = stringResource(R.string.search_documents_pro),
                    onClose = onSearchClose
                )
            } else {
                BeamTopLevelHeader(
                    title = stringResource(R.string.favorites),
                    scrolled = scrolled,
                    modifier = Modifier.padding(
                        start = BeamUi.space16,
                        end = BeamUi.space16
                    ),
                    action = {
                        BeamTopLevelSearchButton(
                            onClick = onSearchClick,
                            alignWithTitle = false
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun FavoritesEmptyState(
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = BeamUi.space32,
    bottomContentPadding: Dp = BeamUi.space24
) {
    Column(
        modifier = modifier.padding(
            start = horizontalPadding,
            top = BeamUi.space48,
            end = horizontalPadding,
            bottom = bottomContentPadding
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(BeamRadius.pill),
            color = BeamColors.current.surfaceMuted,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            border = androidx.compose.foundation.BorderStroke(
                BeamUi.borderHairline,
                BeamColors.current.borderSoft
            )
        ) {
            Icon(
                imageVector = BeamIcons.Favorite,
                contentDescription = null,
                modifier = Modifier
                    .padding(BeamUi.space16)
                    .size(BeamUi.iconLg)
            )
        }
        Spacer(Modifier.height(BeamUi.space16))
        Text(
            text = stringResource(R.string.favorites_empty_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(BeamUi.space8))
        Text(
            text = stringResource(R.string.favorites_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun FoldersRootTopBar() {
    Surface(
        modifier = Modifier
            .statusBarsPadding()
            .padding(top = BeamUi.space8),
        color = MaterialTheme.colorScheme.background
    ) {
        FoldersSummaryTopBarContent()
    }
}

@Composable
private fun FoldersSummaryTopBarContent() {
    BeamTopLevelHeader(
        title = stringResource(R.string.folders_organize_screen_title),
        modifier = Modifier
            .padding(
                start = BeamUi.space16,
                end = BeamUi.space16
            )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchTopAppBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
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
                    imageVector = BeamIcons.Back,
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
                    imageVector = BeamIcons.Search,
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
                                    text = placeholder,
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
                            imageVector = BeamIcons.Close,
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
        CircularProgressIndicator(color = BeamColors.current.primary)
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
        Card(shape = MaterialTheme.shapes.large) {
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
    val palette = BeamColors.current
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(message, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onRetryClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = palette.primary,
                contentColor = palette.onPrimary
            )
        ) {
            Text(stringResource(R.string.retry))
        }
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
