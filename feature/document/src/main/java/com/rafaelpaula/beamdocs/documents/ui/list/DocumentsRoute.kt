package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.runtime.Composable
import androidx.hilt.navigation.compose.hiltViewModel
import com.rafaelpaula.beamdocs.core.ui.BuildConfig
import com.rafaelpaula.beamdocs.documents.ui.contract.rememberShareManager

enum class DocumentsTopLevelMode {
    Home,
    Folders,
    Favorites
}

/**
 * Entry point of every documents surface: home, folders, favorites and the filtered document list.
 *
 * The route owns what only it can own — the ViewModel, the shell contract and the confirmations the
 * ViewModel requests through events — and hands the screen one grouped binding.
 */
@Composable
fun DocumentsRoute(
    entry: DocumentsRouteEntry,
    chrome: DocumentsRouteChrome,
    navigation: DocumentsRouteNavigation,
    viewModel: DocumentsViewModel = hiltViewModel()
) {
    val state = rememberDocumentsRouteState()
    val viewState = rememberDocumentsRouteViewState(entry = entry, viewModel = viewModel)
    val platform = rememberDocumentsRoutePlatform()
    val share = rememberDocumentsRouteShare(
        platform = platform,
        shareManager = rememberShareManager()
    )
    val onAction = rememberDocumentsRouteActionHandler(
        chrome = chrome,
        navigation = navigation,
        state = state,
        viewModel = viewModel
    )
    val folderSearch = rememberFolderHubSearch(
        entry = entry,
        createdFromSearch = state.folderCreatedFromSearch
    )

    DocumentsRouteEffects(
        entry = entry,
        chrome = chrome,
        state = state,
        selectedIds = viewState.selectedIds,
        viewModel = viewModel
    )
    DocumentsRouteEventEffect(
        chrome = chrome,
        navigation = navigation,
        state = state,
        viewModel = viewModel,
        announcerInput = DocumentsRouteAnnouncerInput(platform = platform, share = share)
    )

    val binding = documentsScreenBindingOf(
        entry = entry,
        chrome = chrome,
        viewState = viewState,
        folderSearch = folderSearch,
        callbacks = DocumentsListCallbacks(
            onAction = onAction,
            onDocumentPressStart = { document ->
                navigation.onPrepareDocumentDetail(document.id)
            },
            thumbnails = ThumbnailCallbacks(
                onRequest = viewModel::requestThumbnail,
                onLoadFailed = viewModel::onThumbnailLoadFailed
            ),
            onDocumentMenuExpandedChange = chrome.onDocumentMenuExpandedChange
        ),
        onNavigateBackFromDocumentList = navigation.onNavigateBackFromDocumentList
    )
    val page = rememberDocumentsPresentedPage(
        entry = entry,
        viewState = viewState,
        entryResetPending = viewModel.entryResetGuard.isResetPending(entry.surfaceKey)
    )
    if (BuildConfig.DEBUG) {
        ListMotionTimelineEffect(
            frame = documentsListMotionFrame(
                binding = binding.presenting(page),
                uiState = page.uiState,
                selectedIds = viewState.selectedIds,
                homeStream = shouldUseHomeRecentState(
                    topLevelMode = entry.topLevelMode,
                    documentListFilter = entry.documentListFilter,
                    searchQuery = viewState.filters.searchQuery,
                    currentFilter = viewState.filters.currentFilter,
                    categoryFilter = viewState.filters.categoryFilter,
                    quickFilter = viewState.filters.quickFilter
                )
            ),
            onEvent = viewModel::onListMotionEvent
        )
    }

    DocumentsScreen(
        binding = binding,
        page = page,
        selectedIds = viewState.selectedIds,
        overlays = DocumentsOverlayState(
            isScanning = chrome.isScanning,
            isSaving = chrome.isSaving
        ),
        bulkMoveRequestVersion = state.bulkMoveRequestVersion,
        onHomeEmptyChanged = chrome.onHomeEmptyChanged,
        onSearchOverlayChanged = chrome.onSearchOverlayChanged
    )

    DocumentsRouteDialogs(state = state, onAction = viewModel::onAction)
}
