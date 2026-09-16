package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.contract.ChromeOwnerId
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubCreatedFolderEvent
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchStateHolder
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState

/** Which documents surface the shell asked for, and how it was entered. */
data class DocumentsRouteEntry(
    val topLevelMode: DocumentsTopLevelMode,
    val documentListFilter: DocumentListFilter? = null,
    val foldersTabReselectionVersion: Int = 0
)

/**
 * What the route shares with the app shell: the shell's snackbar host and progress overlays, the
 * shell-owned scan and import affordances, and the reports the shell needs to shape its own chrome.
 */
data class DocumentsRouteChrome(
    val snackbarHostState: SnackbarHostState,
    /**
     * Measured height of the floating bottom shell, navigation-bar inset included. The documents
     * surfaces scroll under the shell and end this far plus one gap above the window edge.
     */
    val bottomShellHeight: Dp,
    val selectionChromeOwnerId: ChromeOwnerId,
    val onSelectionChromeChanged: (ChromeOwnerId, DocumentSelectionChrome?) -> Unit,
    val onScanClick: () -> Unit,
    val onImportPdfClick: () -> Unit,
    val isScanning: Boolean = false,
    val isSaving: Boolean = false,
    val importPdfEnabled: Boolean = true,
    val onHomeEmptyChanged: (Boolean) -> Unit = {},
    /** Whether the full-screen search covers the tab; the shell hides its navigation meanwhile. */
    val onSearchOverlayChanged: (Boolean) -> Unit = {},
    val onFoldersRootWithoutCustomFoldersVisibleChanged: (Boolean) -> Unit = {},
    val onFirstFrame: () -> Unit = {},
    val onDocumentMenuExpandedChange: (Boolean) -> Unit = {}
)

/** Everywhere this route can send the user. */
data class DocumentsRouteNavigation(
    val onNavigateToDetail: (Long, String?) -> Unit,
    val onNavigateToDocumentReminder: (Long) -> Unit,
    val onNavigateToReminders: () -> Unit,
    val onNavigateToSettings: () -> Unit,
    val onNavigateToSignDocument: (Long) -> Unit,
    val onPrepareDocumentDetail: (Long) -> Unit = {},
    val onNavigateToDocumentList: (DocumentListFilter) -> Unit = {},
    val onNavigateBackFromDocumentList: (() -> Unit)? = null
)

/** The ViewModel state the route collects, grouped as the screen reads it. */
@Stable
internal data class DocumentsRouteViewState(
    val uiState: DocumentsUiState,
    val sortOrder: SortOrder,
    val folders: List<FolderItem>,
    val selectedIds: Set<Long>,
    val filters: DocumentsFilterBinding
)

@Composable
internal fun rememberDocumentsRouteViewState(
    entry: DocumentsRouteEntry,
    viewModel: DocumentsViewModel
): DocumentsRouteViewState {
    val sortOrder by viewModel.sortOrder.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val currentFilter by viewModel.currentFilter.collectAsStateWithLifecycle()
    val categoryFilter by viewModel.categoryFilter.collectAsStateWithLifecycle()
    val quickFilter by viewModel.quickFilter.collectAsStateWithLifecycle()
    val selectedIds by viewModel.selectedDocumentIds.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val useHomeRecentState = shouldUseHomeRecentState(
        topLevelMode = entry.topLevelMode,
        documentListFilter = entry.documentListFilter,
        searchQuery = searchQuery,
        currentFilter = currentFilter,
        categoryFilter = categoryFilter,
        quickFilter = quickFilter
    )
    val uiStateFlow = remember(viewModel, useHomeRecentState) {
        if (useHomeRecentState) viewModel.homeUiState else viewModel.uiState
    }
    val uiState by uiStateFlow.collectAsStateWithLifecycle()
    return DocumentsRouteViewState(
        uiState = uiState,
        sortOrder = sortOrder,
        folders = folders,
        selectedIds = selectedIds,
        filters = DocumentsFilterBinding(
            searchQuery = searchQuery,
            documentListFilter = entry.documentListFilter,
            currentFilter = currentFilter,
            categoryFilter = categoryFilter,
            quickFilter = quickFilter,
            sortOrder = sortOrder
        )
    )
}

internal fun shouldUseHomeRecentState(
    topLevelMode: DocumentsTopLevelMode,
    documentListFilter: DocumentListFilter?,
    searchQuery: String,
    currentFilter: FolderFilter,
    categoryFilter: String?,
    quickFilter: QuickFilter?,
): Boolean = documentListFilter == null &&
    topLevelMode == DocumentsTopLevelMode.Home &&
    searchQuery.isEmpty() &&
    currentFilter is FolderFilter.All &&
    categoryFilter == null &&
    quickFilter == null

/**
 * Folder Hub search is the only mode with a state holder, and the feature owns it: the shell must
 * not have to know this type exists. `hiltViewModel()` resolves the same NavBackStackEntry the shell
 * used, so scoping and lifetime are unchanged.
 */
@Composable
internal fun rememberFolderHubSearch(
    entry: DocumentsRouteEntry,
    createdFromSearch: FolderHubCreatedFolderEvent?
): FolderHubSearchBinding {
    val stateHolder: FolderHubSearchStateHolder? =
        if (entry.topLevelMode == DocumentsTopLevelMode.Folders) hiltViewModel() else null
    val fallbackQuery = remember { mutableStateOf("") }
    val queryState = stateHolder?.query?.collectAsStateWithLifecycle() ?: fallbackQuery
    val query by queryState
    val uiState by stateHolder?.searchUiState?.collectAsStateWithLifecycle()
        ?: remember(query) { mutableStateOf(FolderHubSearchUiState(rawQuery = query)) }
    val onQueryChange: (String) -> Unit = remember(stateHolder) {
        { newQuery ->
            if (stateHolder != null) {
                stateHolder.setQuery(newQuery)
            } else {
                fallbackQuery.value = newQuery
            }
        }
    }
    return FolderHubSearchBinding(
        query = query,
        uiState = uiState,
        createdFromSearch = createdFromSearch,
        tabReselectionVersion = entry.foldersTabReselectionVersion,
        onQueryChange = onQueryChange
    )
}

/** The screen's grouped input, assembled from the route's parameters and collected state. */
internal fun documentsScreenBindingOf(
    entry: DocumentsRouteEntry,
    chrome: DocumentsRouteChrome,
    viewState: DocumentsRouteViewState,
    folderSearch: FolderHubSearchBinding,
    callbacks: DocumentsListCallbacks,
    onNavigateBackFromDocumentList: (() -> Unit)?
): DocumentsScreenBinding =
    DocumentsScreenBinding(
        topLevelMode = entry.topLevelMode,
        forceDocumentList = entry.documentListFilter != null,
        sortOrder = viewState.sortOrder,
        folders = viewState.folders,
        filters = viewState.filters,
        importAction = DocumentsImportAction(
            enabled = chrome.importPdfEnabled,
            onClick = { callbacks.onAction(DocumentsAction.ImportPdfClick) }
        ),
        folderSearch = folderSearch,
        callbacks = callbacks,
        canNavigateBackFromDocumentList = onNavigateBackFromDocumentList != null,
        onNavigateBack = {
            if (onNavigateBackFromDocumentList != null) {
                onNavigateBackFromDocumentList()
            } else {
                clearDocumentListFilters(callbacks.onAction)
            }
        },
        onFoldersRootWithoutCustomFoldersVisibleChanged =
            chrome.onFoldersRootWithoutCustomFoldersVisibleChanged,
        bottomShellHeight = chrome.bottomShellHeight
    )
