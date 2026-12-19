package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.callback.noOp
import com.rafaelpaula.beamdocs.core.ui.callback.noOp1
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.contract.ChromeOwnerId
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubCreatedFolderEvent
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchStateHolder
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentsStartupReveal
import kotlinx.coroutines.flow.Flow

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
/**
 * Whether a destination's back stack entry is the navigation's committed current entry: not while
 * another entry is on top, again once Back has popped it, after a predictive Back gesture only on
 * commit. [isCurrent] reads the back stack now; [changes] emits when collected and after every change
 * of the current entry, only to say when to read again. A route still composed when it becomes current
 * again claims the shared state. Remembered per entry and read only by that claim, so a change does
 * not recompose the route.
 */
@Stable
class DocumentsCurrentEntry(
    val changes: Flow<Unit>,
    val isCurrent: () -> Boolean
)

data class DocumentsRouteChrome(
    val snackbarHostState: SnackbarHostState,
    val selectionChromeOwnerId: ChromeOwnerId,
    val onSelectionChromeChanged: (ChromeOwnerId, DocumentSelectionChrome?) -> Unit,
    val onScanClick: () -> Unit,
    val onImportPdfClick: () -> Unit,
    /** Whether this destination is the navigation's committed current entry; see [DocumentsCurrentEntry]. */
    val currentEntry: DocumentsCurrentEntry,
    val isScanning: Boolean = false,
    val isSaving: Boolean = false,
    val importPdfEnabled: Boolean = true,
    val onHomeEmptyChanged: (Boolean) -> Unit = noOp1(),
    /**
     * Whether the full-screen search covers the tab; the shell hides its navigation meanwhile. No
     * default: a destination without the overlay passes [NoSearchOverlay].
     */
    val onSearchOverlayChanged: (Boolean) -> Unit,
    val onFirstFrame: () -> Unit = noOp(),
    val onDocumentMenuExpandedChange: (Boolean) -> Unit = noOp1(),
    val startupReveal: DocumentsStartupReveal = DocumentsStartupReveal.None
)

/** The search report of a destination without the full-screen search: the nested document list. */
val NoSearchOverlay: (Boolean) -> Unit = {}

/** Everywhere this route can send the user. */
data class DocumentsRouteNavigation(
    val onNavigateToDetail: (Long, String?) -> Unit,
    val onNavigateToDocumentReminder: (Long, String?) -> Unit,
    val onNavigateToReminders: () -> Unit,
    val onNavigateToSettings: () -> Unit,
    val onNavigateToSignDocument: (Long, String?) -> Unit,
    val onPrepareDocumentDetail: (Long) -> Unit = noOp1(),
    val onNavigateToDocumentList: (DocumentListFilter) -> Unit = noOp1(),
    val onNavigateBackFromDocumentList: (() -> Unit)? = null
)

/** The ViewModel state the route collects, grouped as the screen reads it. */
@Stable
internal data class DocumentsRouteViewState(
    val uiState: DocumentsUiState,
    val sortOrder: SortOrder,
    val folders: List<FolderItem>,
    val selectedIds: Set<Long>,
    val filters: DocumentsFilterBinding,
    /** Start's Search session and query revision; a match is drawn only for the current one. */
    val searchRevision: DocumentSearchRevision = DocumentSearchRevision.Initial
)

/**
 * Whether this composed route instance has taken the shared documents state over: its entry effect
 * has claimed [RouteEntryResetGuard] for its surface. One per instance, not snapshot state: it turns
 * true only once the entry is no longer pending, so no frame reads another stream because of it.
 */
internal class DocumentsRouteTakeover {
    var hasTakenOver: Boolean = false
        private set

    fun onEntryClaimed() {
        hasTakenOver = true
    }
}

@Composable
internal fun rememberDocumentsRouteTakeover(entry: DocumentsRouteEntry): DocumentsRouteTakeover =
    remember(entry.surfaceKey) { DocumentsRouteTakeover() }

/**
 * [entryResetPending] is read once by the route, the same value [rememberDocumentsPresentedPage]
 * gets; the stream collected is [collectsHomePreview]'s choice.
 */
@Composable
internal fun rememberDocumentsRouteViewState(
    entry: DocumentsRouteEntry,
    viewModel: DocumentsViewModel,
    entryResetPending: Boolean,
    takeover: DocumentsRouteTakeover
): DocumentsRouteViewState {
    val sortOrder by viewModel.sortOrder.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchRevision by viewModel.searchRevision.collectAsStateWithLifecycle()
    val currentFilter by viewModel.currentFilter.collectAsStateWithLifecycle()
    val categoryFilter by viewModel.categoryFilter.collectAsStateWithLifecycle()
    val quickFilter by viewModel.quickFilter.collectAsStateWithLifecycle()
    val selectedIds by viewModel.selectedDocumentIds.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val filters = DocumentsFilterBinding(
        searchQuery = searchQuery,
        documentListFilter = entry.documentListFilter,
        currentFilter = currentFilter,
        categoryFilter = categoryFilter,
        quickFilter = quickFilter,
        sortOrder = sortOrder
    )
    val useHomeRecentState = collectsHomePreview(
        entry = entry,
        live = filters,
        entryResetPending = entryResetPending,
        hasTakenOver = takeover.hasTakenOver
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
        filters = filters,
        searchRevision = searchRevision
    )
}

/**
 * Whether [entry] collects Start's preview rather than the library: the route's one stream choice.
 * A route instance that has not taken the shared state over yet chooses for the view it asks for
 * ([requestedFiltersOf]): until its entry effect runs, the [live] filters belong to the surface that
 * owned the state before. Once it has taken over, the live filters choose, also while it leaves and
 * the next surface's entry makes this one pending again.
 */
internal fun collectsHomePreview(
    entry: DocumentsRouteEntry,
    live: DocumentsFilterBinding,
    entryResetPending: Boolean,
    hasTakenOver: Boolean
): Boolean {
    val filters = requestedFiltersOf(entry, live, entryResetPending = entryResetPending && !hasTakenOver)
    return shouldUseHomeRecentState(
        topLevelMode = entry.topLevelMode,
        documentListFilter = entry.documentListFilter,
        searchQuery = filters.searchQuery,
        currentFilter = filters.currentFilter,
        categoryFilter = filters.categoryFilter,
        quickFilter = filters.quickFilter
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
    val searchRevision by stateHolder?.searchRevision?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(DocumentSearchRevision.Initial) }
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
        onQueryChange = onQueryChange,
        searchRevision = searchRevision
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
        startupReveal = chrome.startupReveal,
        onNavigateBack = {
            if (onNavigateBackFromDocumentList != null) {
                onNavigateBackFromDocumentList()
            } else {
                clearDocumentListFilters(callbacks.onAction)
            }
        }
    )
