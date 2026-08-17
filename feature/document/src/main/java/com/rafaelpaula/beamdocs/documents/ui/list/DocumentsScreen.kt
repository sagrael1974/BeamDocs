package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.components.DocumentsTopBar
import com.rafaelpaula.beamdocs.documents.ui.list.components.FavoritesRootTopBar
import com.rafaelpaula.beamdocs.documents.ui.list.components.FoldersRootTopBar
import com.rafaelpaula.beamdocs.documents.ui.list.components.SavingOverlay
import com.rafaelpaula.beamdocs.documents.ui.list.components.ScannerLoadingOverlay
import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchTopAppBar
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubCreatedFolderEvent
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import com.rafaelpaula.beamdocs.documents.ui.list.folders.isFolderViewAdjusted
import com.rafaelpaula.beamdocs.documents.ui.list.home.selectedViewLabel

// ─────────────────────────────────────────────
// Screen – pure stateless Composable
// ─────────────────────────────────────────────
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
    val state = rememberDocumentsScreenState()
    val modes = documentsScreenModesOf(
        topLevelMode = topLevelMode,
        uiState = uiState,
        forceDocumentList = forceDocumentList,
        searchQuery = searchQuery,
        selectedIds = selectedIds,
        currentFilter = currentFilter,
        categoryFilter = categoryFilter,
        quickFilter = quickFilter
    )
    val handleAction: (DocumentsAction) -> Unit = { action ->
        if (action is DocumentsAction.SingleMoveOpened) {
            state.moveRequest = MoveRequest.Single(action.documentId)
        }
        onAction(action)
    }
    val binding = DocumentsScreenBinding(
        topLevelMode = topLevelMode,
        forceDocumentList = forceDocumentList,
        sortOrder = sortOrder,
        folders = folders,
        filters = DocumentsFilterBinding(
            searchQuery = searchQuery,
            documentListFilter = documentListFilter,
            currentFilter = currentFilter,
            categoryFilter = categoryFilter,
            quickFilter = quickFilter
        ),
        importAction = DocumentsImportAction(
            enabled = importPdfEnabled,
            onClick = { onAction(DocumentsAction.ImportPdfClick) }
        ),
        folderSearch = FolderHubSearchBinding(
            query = folderSearchQuery,
            uiState = folderSearchUiState,
            createdFromSearch = folderCreatedFromSearch,
            tabReselectionVersion = foldersTabReselectionVersion,
            onQueryChange = onFolderSearchQueryChange
        ),
        callbacks = DocumentsListCallbacks(
            onAction = handleAction,
            onDocumentPressStart = onDocumentPressStart,
            onRequestThumbnail = onRequestThumbnail,
            onDocumentMenuExpandedChange = onDocumentMenuExpandedChange
        ),
        canNavigateBackFromDocumentList = onNavigateBackFromDocumentList != null,
        onNavigateBack = {
            if (onNavigateBackFromDocumentList != null) {
                onNavigateBackFromDocumentList()
            } else {
                clearDocumentListFilters(onAction)
            }
        },
        onFoldersRootWithoutCustomFoldersVisibleChanged =
            onFoldersRootWithoutCustomFoldersVisibleChanged
    )

    DocumentsScreenEffects(
        binding = binding,
        modes = modes,
        state = state,
        bulkMoveRequestVersion = bulkMoveRequestVersion,
        onHomeEmptyChanged = onHomeEmptyChanged
    )
    DocumentsScreenBackHandlers(binding = binding, modes = modes, state = state)

    DocumentsScreenScaffold(
        binding = binding,
        modes = modes,
        state = state,
        uiState = uiState,
        selectedIds = selectedIds,
        overlays = DocumentsOverlayState(isScanning = isScanning, isSaving = isSaving)
    )

    DocumentsScreenDialogs(binding = binding, state = state)
}

internal data class DocumentsOverlayState(
    val isScanning: Boolean,
    val isSaving: Boolean
)

@Composable
private fun DocumentsScreenScaffold(
    binding: DocumentsScreenBinding,
    modes: DocumentsScreenModes,
    state: DocumentsScreenState,
    uiState: DocumentsUiState,
    selectedIds: Set<Long>,
    overlays: DocumentsOverlayState
) {
    val listState = rememberLazyListState()
    val topLevelHeaderScrolled by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        }
    }

    Scaffold(
        topBar = {
            DocumentsScreenTopBar(
                binding = binding,
                modes = modes,
                state = state,
                selectionCount = selectedIds.size,
                scrolled = topLevelHeaderScrolled
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val layoutMetrics = BeamUi.layoutFor(
                width = maxWidth,
                height = maxHeight,
                fontScale = LocalDensity.current.fontScale
            )
            val layout = DocumentsListLayout(
                listState = listState,
                horizontalContentPadding = layoutMetrics.screenPaddingHorizontal,
                bottomContentPadding = when (binding.topLevelMode) {
                    DocumentsTopLevelMode.Folders -> BeamUi.topLevelBottomShellListPadding
                    else -> BeamUi.topLevelScrollableBottomPadding(layoutMetrics.adaptivePolicy)
                }
            )

            DocumentsScreenContent(
                binding = binding,
                modes = modes,
                state = state,
                uiState = uiState,
                selectedIds = selectedIds,
                layout = layout
            )

            if (overlays.isSaving) SavingOverlay()
            if (overlays.isScanning) ScannerLoadingOverlay()

            MoveToFolderHost(
                binding = binding,
                state = state,
                documents = (uiState as? DocumentsUiState.Success)?.documents.orEmpty(),
                selectedIds = selectedIds
            )
        }
    }
}

@Composable
private fun DocumentsScreenTopBar(
    binding: DocumentsScreenBinding,
    modes: DocumentsScreenModes,
    state: DocumentsScreenState,
    selectionCount: Int,
    scrolled: Boolean
) {
    when {
        modes.isFoldersRoot -> FoldersRootTopBar(
            onSearchClick = state::openFolderSearch,
            showFilterAction = state.folderFilterActionAvailable,
            filterAdjusted = isFolderViewAdjusted(state.folderSort, state.folderShowFilters),
            onFilterClick = { state.showFolderFilterSheet = true }
        )
        modes.isFavoritesRoot -> FavoritesRootTopBar(
            scrolled = scrolled,
            onSearchClick = state::openFavoritesSearch
        )
        // Home root states render their own brand/header.
        modes.showHomeDashboard || modes.showHomeEmptyWelcome || modes.isHomeInlineSearchActive -> Unit
        state.isSearchMode -> SearchTopAppBar(
            query = binding.filters.searchQuery,
            onQueryChange = { binding.callbacks.onAction(DocumentsAction.SearchQueryChanged(it)) },
            placeholder = stringResource(R.string.search_documents_pro),
            onClose = {
                state.isSearchMode = false
                binding.callbacks.onAction(DocumentsAction.SearchQueryChanged(""))
            }
        )
        else -> DocumentsTopBar(
            title = binding.documentsTopBarTitle(),
            selectionCount = selectionCount,
            onNavigateBack = binding.onNavigateBack,
            onSearchClick = { state.isSearchMode = true },
            onClearSelection = { binding.callbacks.onAction(DocumentsAction.ClearSelection) },
            showOverflowMenu = binding.forceDocumentList && modes.hasDocumentsForOverflow,
            importPdfEnabled = binding.importAction.enabled,
            onImportPdfClick = binding.importAction.onClick,
            onSortClick = { state.showSortDialog = true }
        )
    }
}

@Composable
private fun DocumentsScreenBinding.documentsTopBarTitle(): String =
    filters.documentListFilter?.let { stringResource(it.titleRes()) }
        ?: if (topLevelMode == DocumentsTopLevelMode.Folders) {
            selectedViewLabel(filters.currentFilter, filters.quickFilter, folders)
        } else {
            stringResource(R.string.documents_header)
        }

private fun DocumentListFilter.titleRes(): Int =
    when (this) {
        DocumentListFilter.ALL -> R.string.documents_header
        DocumentListFilter.RECENT -> R.string.quick_filter_recent
        DocumentListFilter.UNASSIGNED -> R.string.folders_unfiled_title
    }
