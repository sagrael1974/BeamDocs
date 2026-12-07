package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.rafaelpaula.beamdocs.documents.ui.contract.rememberShareManager

enum class DocumentsTopLevelMode {
    Home,

    /** Dokumenty tab (historical name): its root offers "Wszystkie" and the folder hub "Foldery". */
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
    val takeover = rememberDocumentsRouteTakeover(entry)
    val entryResetPending = viewModel.entryResetGuard.isResetPending(entry.surfaceKey)
    val viewState = rememberDocumentsRouteViewState(
        entry = entry,
        viewModel = viewModel,
        entryResetPending = entryResetPending,
        takeover = takeover
    )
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
        viewModel = viewModel,
        takeover = takeover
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
        entryResetPending = entryResetPending
    )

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
