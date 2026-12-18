package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.layout.LocalShellListEndPadding
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.components.DocumentsTopBar
import com.rafaelpaula.beamdocs.documents.ui.list.components.searchEscapeKey
import com.rafaelpaula.beamdocs.documents.ui.list.content.DocumentsTabReselectEffect
import com.rafaelpaula.beamdocs.documents.ui.list.components.DocumentsTabRootTopBar
import com.rafaelpaula.beamdocs.documents.ui.list.components.SavingOverlay
import com.rafaelpaula.beamdocs.documents.ui.list.components.ScannerLoadingOverlay
import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchTopAppBar
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeContentState
import com.rafaelpaula.beamdocs.documents.ui.list.home.HomeTopBar
import com.rafaelpaula.beamdocs.documents.ui.list.home.homeContentStateFor
import com.rafaelpaula.beamdocs.documents.ui.list.home.selectedViewLabel

// ─────────────────────────────────────────────
// Screen – pure stateless Composable
// ─────────────────────────────────────────────
/**
 * The documents surface. The route owns [binding], the requested view, and [page], what is shown;
 * the screen owns its local UI state and is the only place that turns a single-document move
 * request into a dialog.
 *
 * Top bar, content and search results render [page] ([presenting]). Back and the dialogs act on
 * the requested view, so they never wait for a result.
 */
@Composable
internal fun DocumentsScreen(
    binding: DocumentsScreenBinding,
    page: DocumentsPresentedPage,
    selectedIds: Set<Long>,
    overlays: DocumentsOverlayState,
    bulkMoveRequestVersion: Int = 0,
    onHomeEmptyChanged: (Boolean) -> Unit = {},
    onSearchOverlayChanged: (Boolean) -> Unit = {}
) {
    val state = rememberDocumentsScreenState(binding.folderSearch.tabReselectionVersion)
    val screenBinding = binding.interceptingSingleMove(state)
    val presentedBinding = screenBinding.presenting(page)
    val modes = presentedBinding.modesOf(page.uiState, selectedIds, state.documentsSegment)

    DocumentsScreenEffects(
        binding = presentedBinding,
        modes = modes,
        state = state,
        bulkMoveRequestVersion = bulkMoveRequestVersion,
        onHomeEmptyChanged = onHomeEmptyChanged
    )
    DocumentsScreenBackHandlers(
        binding = screenBinding,
        modes = screenBinding.modesOf(page.uiState, selectedIds, state.documentsSegment),
        state = state
    )
    DocumentsTabReselectEffect(binding = screenBinding, modes = modes, state = state)

    DocumentsScreenScaffold(
        binding = presentedBinding,
        modes = modes,
        state = state,
        uiState = page.uiState,
        selectedIds = selectedIds,
        overlays = overlays,
        onSearchOverlayChanged = onSearchOverlayChanged
    )

    DocumentsScreenDialogs(binding = screenBinding, state = state)
}

internal fun DocumentsScreenBinding.modesOf(
    uiState: DocumentsUiState,
    selectedIds: Set<Long>,
    rootSegment: DocumentsSegment
): DocumentsScreenModes =
    documentsScreenModesOf(
        topLevelMode = topLevelMode,
        uiState = uiState,
        forceDocumentList = forceDocumentList,
        searchQuery = filters.searchQuery,
        selectedIds = selectedIds,
        currentFilter = filters.currentFilter,
        categoryFilter = filters.categoryFilter,
        quickFilter = filters.quickFilter,
        rootSegment = rootSegment
    )

/**
 * A single-document move is requested by a card and answered by the screen's move dialog, so the
 * screen records the request before the action reaches the route.
 */
private fun DocumentsScreenBinding.interceptingSingleMove(
    state: DocumentsScreenState
): DocumentsScreenBinding {
    val routeAction = callbacks.onAction
    return copy(
        callbacks = callbacks.copy(
            onAction = { action ->
                if (action is DocumentsAction.SingleMoveOpened) {
                    state.moveRequest = MoveRequest.Single(action.documentId)
                }
                routeAction(action)
            }
        )
    )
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
    overlays: DocumentsOverlayState,
    onSearchOverlayChanged: (Boolean) -> Unit
) {
    // One scroll state per presented page. The list's item animator lives in its state, so a page
    // reusing the previous page's state would slide its rows in from where that page had them.
    // Back from Detail returns to the same page and restores its position.
    val listState = rememberSaveable(binding.pageKey, saver = LazyListState.Saver) { LazyListState() }
    // Start's covered query result and a folder's inline Search never move the saved position.
    val contentList = rememberContentListState(saved = listState, binding = binding, uiState = uiState, state = state)
    var searchOverlayVisible by remember { mutableStateOf(false) }
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val topLevelHeaderScrolled by remember(listState) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .searchEscapeKey(
                isSearchOpen = { searchOverlayVisible || state.isSearchMode },
                onEscape = { backDispatcher?.onBackPressed() }
            )
    ) {
        val overlayLayout = DocumentsListLayout(
            listState = listState,
            isSearchMode = state.isSearchMode,
            horizontalContentPadding = BeamUi.layoutFor(
                width = maxWidth,
                height = maxHeight,
                fontScale = LocalDensity.current.fontScale
            ).screenPaddingHorizontal,
            bottomContentPadding = LocalShellListEndPadding.current
        )
        Scaffold(
            // The covered tab stays composed under the overlay but leaves the accessibility tree.
            modifier = if (searchOverlayVisible) Modifier.clearAndSetSemantics {} else Modifier,
            topBar = {
                DocumentsScreenTopBarHost(
                    binding = binding,
                    modes = modes,
                    state = state,
                    uiState = uiState,
                    selectionCount = selectedIds.size,
                    scrolled = topLevelHeaderScrolled,
                    horizontalPadding = overlayLayout.horizontalContentPadding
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
                val layout = contentList.layout(
                    horizontalContentPadding = layoutMetrics.screenPaddingHorizontal,
                    bottomContentPadding = LocalShellListEndPadding.current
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
        DocumentsSearchOverlayHost(
            binding = binding,
            state = state,
            uiState = uiState,
            selectedIds = selectedIds,
            layout = overlayLayout,
            onVisibleChanged = { visible ->
                searchOverlayVisible = visible
                onSearchOverlayChanged(visible)
            }
        )
    }
}

/**
 * The top bar is part of the page: it changes with the content's crossfade. Its search field is
 * typed into, so a new frame of it is never held.
 */
@Composable
private fun DocumentsScreenTopBarHost(
    binding: DocumentsScreenBinding,
    modes: DocumentsScreenModes,
    state: DocumentsScreenState,
    uiState: DocumentsUiState,
    selectionCount: Int,
    scrolled: Boolean,
    horizontalPadding: Dp
) {
    val startHasDocuments = rememberStartLibraryHasDocuments(binding = binding, modes = modes, uiState = uiState)
    DocumentsPageCrossfade(
        frame = DocumentsTopBarFrame(
            binding = binding,
            modes = modes,
            selectionCount = selectionCount,
            scrolled = scrolled,
            homeDocumentCount = (uiState as? DocumentsUiState.Success)?.homeViewCounts?.all ?: 0,
            startHasDocuments = startHasDocuments
        ),
        keyOf = DocumentsTopBarFrame::pageKey,
        label = "documents_top_bar",
        holdIncoming = false,
        instant = { it.binding.startupReveal.pendingNow }
    ) { frame ->
        DocumentsScreenTopBar(frame = frame, state = state, horizontalPadding = horizontalPadding)
    }
}

/** What the top bar draws; an outgoing top bar keeps its own while it fades. [toString] is redacted. */
private data class DocumentsTopBarFrame(
    val binding: DocumentsScreenBinding,
    val modes: DocumentsScreenModes,
    val selectionCount: Int,
    val scrolled: Boolean,
    val homeDocumentCount: Int,
    /** [rememberStartLibraryHasDocuments]: the loading Start keeps its search field. */
    val startHasDocuments: Boolean
) {
    val pageKey: DocumentsPageKey
        get() = binding.pageKey

    override fun toString(): String = "[documents-top-bar-frame]"
}

@Composable
private fun DocumentsScreenTopBar(
    frame: DocumentsTopBarFrame,
    state: DocumentsScreenState,
    horizontalPadding: Dp
) {
    val binding = frame.binding
    val modes = frame.modes
    val selectionCount = frame.selectionCount
    when {
        modes.isFoldersRoot -> DocumentsTabRootTopBar(state)
        // Until the first read the actions are unknown: the empty Start drops them, so none show.
        // A reload after a result with documents keeps the field in place, so the list does not
        // grow under it; `Dodaj plik` stays absent, the title row has one height either way.
        modes.showsStartLoadingHeader(frame.startHasDocuments) -> HomeTopBar(
            horizontalPadding = horizontalPadding,
            selectionCount = selectionCount,
            onClearSelection = { binding.callbacks.onAction(DocumentsAction.ClearSelection) },
            onSearchClick = state::openHomeSearch.takeIf { frame.startHasDocuments },
            importAction = null,
            focusReturn = state.searchFocusReturn
        )
        modes.showHomeDashboard || modes.showHomeEmptyWelcome || modes.isHomeInlineSearchActive -> {
            // The empty Start has nothing to search, and its welcome hero offers import itself. A
            // query loading under the search overlay keeps the field as the loading Start does, so
            // the outgoing list is not measured taller.
            val loading = modes.contentState == DocumentsContentState.Loading
            val libraryEmpty = if (loading) {
                !frame.startHasDocuments
            } else {
                homeContentStateFor(frame.homeDocumentCount) == HomeContentState.Empty
            }
            HomeTopBar(
                horizontalPadding = horizontalPadding,
                selectionCount = selectionCount,
                onClearSelection = { binding.callbacks.onAction(DocumentsAction.ClearSelection) },
                onSearchClick = state::openHomeSearch.takeUnless { libraryEmpty },
                importAction = binding.importAction.takeUnless { libraryEmpty || loading },
                focusReturn = state.searchFocusReturn
            )
        }
        state.isSearchMode -> SearchTopAppBar(
            query = binding.filters.searchQuery,
            onQueryChange = { binding.callbacks.onAction(DocumentsAction.SearchQueryChanged(it)) },
            placeholder = stringResource(R.string.search_documents_pro),
            openRequestVersion = state.listSearchOpenRequestVersion,
            onFocusChanged = state::setListSearchFocused,
            onClose = { binding.closeListSearch(state) }
        )
        // A list scoped to one folder has its own bar (S3-B3c); nested Wszystkie / Ostatnie keep theirs.
        binding.isFolderInterior -> FolderInteriorTopBarHost(binding, modes, state, selectionCount)
        else -> DocumentsTopBar(
            title = binding.documentsTopBarTitle(),
            selectionCount = selectionCount,
            actions = binding.listActions(
                state = state,
                overflowVisible = binding.forceDocumentList && modes.hasDocumentsForOverflow
            ),
            onNavigateBack = binding.onNavigateBack,
            onSearchClick = state::openListSearch,
            onClearSelection = { binding.callbacks.onAction(DocumentsAction.ClearSelection) },
            searchFocusReturn = state.searchFocusReturn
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
