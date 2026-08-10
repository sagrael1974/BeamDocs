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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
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
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.components.*
import com.rafaelpaula.beamdocs.documents.ui.list.folders.DefaultFolderUiSort
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubContent
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubCreatedFolderEvent
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubShowFilter
import com.rafaelpaula.beamdocs.documents.ui.list.folders.components.FolderHubFilterSheet
import com.rafaelpaula.beamdocs.documents.ui.list.folders.isFolderViewAdjusted
import com.rafaelpaula.beamdocs.documents.ui.list.folders.nextFolderShowFilters
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeDashboardContent
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeTopBar
import com.rafaelpaula.beamdocs.documents.ui.list.home.selectedViewLabel
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel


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
    var isSearchMode by remember { mutableStateOf(false) }
    var homeSearchOpenRequestVersion by remember { mutableStateOf(0) }
    var homeSearchExpanded by remember { mutableStateOf(false) }
    var homeSearchFocused by remember { mutableStateOf(false) }
    var favoritesSearchOpenRequestVersion by remember { mutableStateOf(0) }
    var favoritesSearchExpanded by remember { mutableStateOf(false) }
    var favoritesSearchFocused by remember { mutableStateOf(false) }
    var folderSearchOpenRequestVersion by remember { mutableStateOf(0) }
    // Folder sort/filter is owned here because the trigger lives in the top bar pill while the
    // state drives FolderHubContent — the two are on opposite sides of the Scaffold.
    var folderSort by rememberSaveable { mutableStateOf(DefaultFolderUiSort) }
    var folderShowFilterKeys by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val folderShowFilters = remember(folderShowFilterKeys) {
        folderShowFilterKeys
            .mapNotNull { key -> runCatching { FolderHubShowFilter.valueOf(key) }.getOrNull() }
            .toSet()
    }
    var showFolderFilterSheet by remember { mutableStateOf(false) }
    var folderFilterActionAvailable by remember { mutableStateOf(false) }
    val folderViewAdjusted = isFolderViewAdjusted(folderSort, folderShowFilters)
    val focusManager = LocalFocusManager.current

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
    val isHomeRoot = topLevelMode == DocumentsTopLevelMode.Home &&
        isAtTopLevelRoot &&
        !forceDocumentList &&
        !isSelectionMode
    val isHomeInlineSearchActive = isHomeRoot && searchQuery.isNotBlank()
    val showHomeDashboard = topLevelMode == DocumentsTopLevelMode.Home &&
        uiState is DocumentsUiState.Success &&
        !isHomeInlineSearchActive &&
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
        !isHomeInlineSearchActive &&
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
            folderFilterActionAvailable = false
        }
    }

    BackHandler(enabled = isHomeRoot && homeSearchFocused) {
        focusManager.clearFocus()
    }

    BackHandler(enabled = isHomeRoot && !homeSearchFocused && (homeSearchExpanded || searchQuery.isNotBlank())) {
        homeSearchExpanded = false
        onAction(DocumentsAction.SearchQueryChanged(""))
    }

    BackHandler(enabled = isFavoritesRoot && favoritesSearchFocused) {
        focusManager.clearFocus()
    }

    BackHandler(enabled = isFavoritesRoot && !favoritesSearchFocused && (favoritesSearchExpanded || searchQuery.isNotBlank())) {
        favoritesSearchExpanded = false
        onAction(DocumentsAction.SearchQueryChanged(""))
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
                FoldersRootTopBar(
                    onSearchClick = { folderSearchOpenRequestVersion += 1 },
                    showFilterAction = folderFilterActionAvailable,
                    filterAdjusted = folderViewAdjusted,
                    onFilterClick = { showFolderFilterSheet = true }
                )
            } else if (isFavoritesRoot) {
                FavoritesRootTopBar(
                    scrolled = topLevelHeaderScrolled,
                    onSearchClick = {
                        favoritesSearchExpanded = true
                        favoritesSearchOpenRequestVersion += 1
                    }
                )
            } else if (showHomeDashboard || showHomeEmptyWelcome || isHomeInlineSearchActive) {
                // Home root states render their own brand/header.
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
                                searchOpenRequestVersion = folderSearchOpenRequestVersion,
                                searchActive = false,
                                activeQuickFilter = quickFilter,
                                folderSort = folderSort,
                                folderShowFilters = folderShowFilters,
                                onResetFolderFilters = { folderShowFilterKeys = emptyList() },
                                onFilterActionAvailableChanged = { folderFilterActionAvailable = it },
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
                            FavoritesRootContent(
                                documents = emptyList(),
                                query = searchQuery,
                                searchExpanded = favoritesSearchExpanded,
                                searchOpenRequestVersion = favoritesSearchOpenRequestVersion,
                                selectedIds = selectedIds,
                                remindersByDocumentId = emptyMap(),
                                documentListFilter = documentListFilter,
                                currentFilter = currentFilter,
                                quickFilter = quickFilter,
                                listState = listState,
                                bottomContentPadding = documentListBottomPadding,
                                horizontalContentPadding = documentListHorizontalPadding,
                                showEmptyState = searchQuery.isBlank(),
                                onSearchQueryChange = { onAction(DocumentsAction.SearchQueryChanged(it)) },
                                onSearchFocusChanged = { favoritesSearchFocused = it },
                                onAction = handleAction,
                                onDocumentPressStart = onDocumentPressStart,
                                onRequestThumbnail = onRequestThumbnail,
                                onDocumentMenuExpandedChange = onDocumentMenuExpandedChange
                            )
                        } else if (topLevelMode == DocumentsTopLevelMode.Home && searchQuery.isNotBlank()) {
                            HomeSearchResultsContent(
                                documents = emptyList(),
                                query = searchQuery,
                                searchExpanded = homeSearchExpanded,
                                searchOpenRequestVersion = homeSearchOpenRequestVersion,
                                selectedIds = selectedIds,
                                documentListFilter = documentListFilter,
                                currentFilter = currentFilter,
                                quickFilter = quickFilter,
                                listState = listState,
                                bottomContentPadding = documentListBottomPadding,
                                horizontalContentPadding = documentListHorizontalPadding,
                                importPdfEnabled = importPdfEnabled,
                                onSearchClick = {
                                    homeSearchExpanded = true
                                    homeSearchOpenRequestVersion += 1
                                },
                                onSearchQueryChange = { onAction(DocumentsAction.SearchQueryChanged(it)) },
                                onSearchFocusChanged = { homeSearchFocused = it },
                                onImportPdfClick = { onAction(DocumentsAction.ImportPdfClick) },
                                onClearSelection = { onAction(DocumentsAction.ClearSelection) },
                                onAction = handleAction,
                                onDocumentPressStart = onDocumentPressStart,
                                onRequestThumbnail = onRequestThumbnail,
                                onDocumentMenuExpandedChange = onDocumentMenuExpandedChange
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
                                onSearchClick = {
                                    homeSearchExpanded = true
                                    homeSearchOpenRequestVersion += 1
                                },
                                searchQuery = searchQuery,
                                searchExpanded = homeSearchExpanded,
                                searchOpenRequestVersion = homeSearchOpenRequestVersion,
                                onSearchQueryChange = { onAction(DocumentsAction.SearchQueryChanged(it)) },
                                onSearchFocusChanged = { homeSearchFocused = it },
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
                                onSearchClick = {
                                    homeSearchExpanded = true
                                    homeSearchOpenRequestVersion += 1
                                },
                                searchQuery = searchQuery,
                                searchExpanded = homeSearchExpanded,
                                searchOpenRequestVersion = homeSearchOpenRequestVersion,
                                onSearchQueryChange = { onAction(DocumentsAction.SearchQueryChanged(it)) },
                                onSearchFocusChanged = { homeSearchFocused = it },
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
                                searchOpenRequestVersion = folderSearchOpenRequestVersion,
                                searchActive = false,
                                activeQuickFilter = quickFilter,
                                folderSort = folderSort,
                                folderShowFilters = folderShowFilters,
                                onResetFolderFilters = { folderShowFilterKeys = emptyList() },
                                onFilterActionAvailableChanged = { folderFilterActionAvailable = it },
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
                        } else if (isHomeInlineSearchActive) {
                            HomeSearchResultsContent(
                                documents = state.documents,
                                query = searchQuery,
                                searchExpanded = homeSearchExpanded,
                                searchOpenRequestVersion = homeSearchOpenRequestVersion,
                                selectedIds = selectedIds,
                                documentListFilter = documentListFilter,
                                currentFilter = currentFilter,
                                quickFilter = quickFilter,
                                listState = listState,
                                bottomContentPadding = documentListBottomPadding,
                                horizontalContentPadding = documentListHorizontalPadding,
                                importPdfEnabled = importPdfEnabled,
                                onSearchClick = {
                                    homeSearchExpanded = true
                                    homeSearchOpenRequestVersion += 1
                                },
                                onSearchQueryChange = { onAction(DocumentsAction.SearchQueryChanged(it)) },
                                onSearchFocusChanged = { homeSearchFocused = it },
                                onImportPdfClick = { onAction(DocumentsAction.ImportPdfClick) },
                                onClearSelection = { onAction(DocumentsAction.ClearSelection) },
                                onAction = handleAction,
                                onDocumentPressStart = onDocumentPressStart,
                                onRequestThumbnail = onRequestThumbnail,
                                onDocumentMenuExpandedChange = onDocumentMenuExpandedChange
                            )
                        } else if (topLevelMode == DocumentsTopLevelMode.Favorites) {
                            FavoritesRootContent(
                                documents = state.documents,
                                query = searchQuery,
                                searchExpanded = favoritesSearchExpanded,
                                searchOpenRequestVersion = favoritesSearchOpenRequestVersion,
                                selectedIds = selectedIds,
                                remindersByDocumentId = remindersByDocumentId,
                                documentListFilter = documentListFilter,
                                currentFilter = currentFilter,
                                quickFilter = quickFilter,
                                listState = listState,
                                bottomContentPadding = documentListBottomPadding,
                                horizontalContentPadding = documentListHorizontalPadding,
                                showEmptyState = state.documents.isEmpty() && searchQuery.isBlank(),
                                onSearchQueryChange = { onAction(DocumentsAction.SearchQueryChanged(it)) },
                                onSearchFocusChanged = { favoritesSearchFocused = it },
                                onAction = handleAction,
                                onDocumentPressStart = onDocumentPressStart,
                                onRequestThumbnail = onRequestThumbnail,
                                onDocumentMenuExpandedChange = onDocumentMenuExpandedChange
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

    if (showFolderFilterSheet) {
        FolderHubFilterSheet(
            sort = folderSort,
            showFilters = folderShowFilters,
            onSortChange = { folderSort = it },
            onShowFilterChange = { selectedFilter ->
                val nextFilters = nextFolderShowFilters(
                    current = folderShowFilters,
                    selected = selectedFilter
                )
                folderShowFilterKeys = FolderHubShowFilter.entries
                    .filter { it in nextFilters }
                    .map { it.name }
            },
            onDismiss = { showFolderFilterSheet = false }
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

@Composable
private fun HomeSearchResultsContent(
    documents: List<DocumentUiModel>,
    query: String,
    searchExpanded: Boolean,
    searchOpenRequestVersion: Int,
    selectedIds: Set<Long>,
    documentListFilter: DocumentListFilter?,
    currentFilter: FolderFilter,
    quickFilter: QuickFilter?,
    listState: LazyListState,
    bottomContentPadding: Dp,
    horizontalContentPadding: Dp,
    importPdfEnabled: Boolean,
    onSearchClick: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSearchFocusChanged: (Boolean) -> Unit,
    onImportPdfClick: () -> Unit,
    onClearSelection: () -> Unit,
    onAction: (DocumentsAction) -> Unit,
    onDocumentPressStart: (DocumentUiModel) -> Unit,
    onRequestThumbnail: (Long, String?) -> Unit,
    onDocumentMenuExpandedChange: (Boolean) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(
                start = horizontalContentPadding,
                end = horizontalContentPadding
            ),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            HomeTopBar(
                onSearchClick = onSearchClick,
                selectionCount = selectedIds.size,
                onClearSelection = onClearSelection,
                showImportAction = selectedIds.isEmpty(),
                importPdfEnabled = importPdfEnabled,
                onImportPdfClick = onImportPdfClick
            )
            InlineDocumentSearchRow(
                query = query,
                expanded = searchExpanded,
                openRequestVersion = searchOpenRequestVersion,
                onQueryChange = onSearchQueryChange,
                onFocusChanged = onSearchFocusChanged
            )
        }
        DocumentsList(
            documents = documents,
            selectedIds = selectedIds,
            searchQuery = query,
            documentListFilter = documentListFilter,
            currentFilter = currentFilter,
            quickFilter = quickFilter,
            hasActiveViewFilter = currentFilter !is FolderFilter.All || quickFilter != null,
            onAction = onAction,
            onDocumentPressStart = onDocumentPressStart,
            onRequestThumbnail = onRequestThumbnail,
            showNextStepHint = false,
            listState = listState,
            bottomContentPadding = bottomContentPadding,
            horizontalContentPadding = horizontalContentPadding,
            onDocumentMenuExpandedChange = onDocumentMenuExpandedChange,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun FavoritesRootContent(
    documents: List<DocumentUiModel>,
    query: String,
    searchExpanded: Boolean,
    searchOpenRequestVersion: Int,
    selectedIds: Set<Long>,
    remindersByDocumentId: Map<Long, DocumentReminderUiModel>,
    documentListFilter: DocumentListFilter?,
    currentFilter: FolderFilter,
    quickFilter: QuickFilter?,
    listState: LazyListState,
    bottomContentPadding: Dp,
    horizontalContentPadding: Dp,
    showEmptyState: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSearchFocusChanged: (Boolean) -> Unit,
    onAction: (DocumentsAction) -> Unit,
    onDocumentPressStart: (DocumentUiModel) -> Unit,
    onRequestThumbnail: (Long, String?) -> Unit,
    onDocumentMenuExpandedChange: (Boolean) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        InlineDocumentSearchArea(
            query = query,
            expanded = searchExpanded,
            openRequestVersion = searchOpenRequestVersion,
            horizontalPadding = horizontalContentPadding,
            onQueryChange = onSearchQueryChange,
            onFocusChanged = onSearchFocusChanged
        )
        if (showEmptyState) {
            FavoritesEmptyState(
                modifier = Modifier.weight(1f),
                horizontalPadding = horizontalContentPadding + BeamUi.space12,
                bottomContentPadding = bottomContentPadding
            )
        } else {
            DocumentsList(
                documents = documents,
                selectedIds = selectedIds,
                remindersByDocumentId = remindersByDocumentId,
                searchQuery = query,
                documentListFilter = documentListFilter,
                currentFilter = currentFilter,
                quickFilter = quickFilter,
                hasActiveViewFilter = currentFilter !is FolderFilter.All || quickFilter != null,
                onAction = onAction,
                onDocumentPressStart = onDocumentPressStart,
                onRequestThumbnail = onRequestThumbnail,
                showNextStepHint = false,
                listState = listState,
                bottomContentPadding = bottomContentPadding,
                horizontalContentPadding = horizontalContentPadding,
                onDocumentMenuExpandedChange = onDocumentMenuExpandedChange,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun InlineDocumentSearchArea(
    query: String,
    expanded: Boolean,
    openRequestVersion: Int,
    horizontalPadding: Dp,
    onQueryChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit
) {
    AnimatedVisibility(
        visible = expanded || query.isNotBlank(),
        modifier = Modifier.padding(
            start = horizontalPadding,
            top = BeamUi.space8,
            end = horizontalPadding,
            bottom = BeamUi.space8
        ),
        enter = fadeIn(animationSpec = BeamMotion.fast()) +
            expandVertically(animationSpec = BeamMotion.fast()),
        exit = fadeOut(animationSpec = BeamMotion.fast()) +
            shrinkVertically(animationSpec = BeamMotion.fast())
    ) {
        TopLevelInlineSearchRow(
            query = query,
            placeholder = stringResource(R.string.search_documents_pro),
            openRequestVersion = openRequestVersion,
            onQueryChange = onQueryChange,
            onFocusChanged = onFocusChanged
        )
    }
}

@Composable
private fun InlineDocumentSearchRow(
    query: String,
    expanded: Boolean,
    openRequestVersion: Int,
    onQueryChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit
) {
    AnimatedVisibility(
        visible = expanded || query.isNotBlank(),
        enter = fadeIn(animationSpec = BeamMotion.fast()) +
            expandVertically(animationSpec = BeamMotion.fast()),
        exit = fadeOut(animationSpec = BeamMotion.fast()) +
            shrinkVertically(animationSpec = BeamMotion.fast())
    ) {
        TopLevelInlineSearchRow(
            query = query,
            placeholder = stringResource(R.string.search_documents_pro),
            openRequestVersion = openRequestVersion,
            onQueryChange = onQueryChange,
            onFocusChanged = onFocusChanged
        )
    }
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
    scrolled: Boolean,
    onSearchClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .statusBarsPadding()
            .padding(top = BeamUi.space8),
        color = MaterialTheme.colorScheme.background
    ) {
        BeamTopLevelHeader(
            title = stringResource(R.string.favorites),
            scrolled = scrolled,
            modifier = Modifier.padding(
                start = BeamUi.space16,
                end = BeamUi.space16
            ),
            action = {
                TopActionPill(
                    actions = listOf(
                        TopActionPillAction(
                            icon = BeamIcons.Search,
                            contentDescription = stringResource(R.string.search_documents_pro),
                            onClick = onSearchClick
                        )
                    )
                )
            }
        )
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
private fun FoldersRootTopBar(
    onSearchClick: () -> Unit,
    showFilterAction: Boolean,
    filterAdjusted: Boolean,
    onFilterClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .statusBarsPadding()
            .padding(top = BeamUi.space8),
        color = MaterialTheme.colorScheme.background
    ) {
        FoldersSummaryTopBarContent(
            onSearchClick = onSearchClick,
            showFilterAction = showFilterAction,
            filterAdjusted = filterAdjusted,
            onFilterClick = onFilterClick
        )
    }
}

@Composable
private fun FoldersSummaryTopBarContent(
    onSearchClick: () -> Unit,
    showFilterAction: Boolean,
    filterAdjusted: Boolean,
    onFilterClick: () -> Unit
) {
    val searchLabel = stringResource(R.string.folder_search_placeholder)
    val filterLabel = stringResource(R.string.folder_filter_sort)
    val filterActiveState = stringResource(R.string.folder_filter_state_active)
    BeamTopLevelHeader(
        title = stringResource(R.string.folders_organize_screen_title),
        modifier = Modifier
            .padding(
                start = BeamUi.space16,
                end = BeamUi.space16
            ),
        action = {
            TopActionPill(
                actions = buildList {
                    add(
                        TopActionPillAction(
                            icon = BeamIcons.Search,
                            contentDescription = searchLabel,
                            onClick = onSearchClick
                        )
                    )
                    if (showFilterAction) {
                        add(
                            TopActionPillAction(
                                icon = BeamIcons.Tune,
                                contentDescription = filterLabel,
                                showActiveDot = filterAdjusted,
                                stateDescription = filterActiveState.takeIf { filterAdjusted },
                                onClick = onFilterClick
                            )
                        )
                    }
                }
            )
        }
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
