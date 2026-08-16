package com.rafaelpaula.beamdocs.documents.ui.list

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.contract.ChromeOwnerId
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome
import com.rafaelpaula.beamdocs.documents.ui.contract.toShareableDocument
import com.rafaelpaula.beamdocs.documents.ui.contract.rememberShareManager
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubCreatedFolderEvent
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchStateHolder
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import com.rafaelpaula.beamdocs.documents.ui.list.components.DeleteConfirmDialog
import com.rafaelpaula.beamdocs.documents.ui.list.components.DeleteFolderConfirmDialog
import com.rafaelpaula.beamdocs.documents.ui.list.components.FolderOptionsBottomSheet
import com.rafaelpaula.beamdocs.documents.ui.list.components.RenameFolderDialog
import kotlinx.coroutines.launch

enum class DocumentsTopLevelMode {
    Home,
    Folders,
    Favorites
}

@Composable
fun DocumentsRoute(
    topLevelMode: DocumentsTopLevelMode,
    documentListFilter: DocumentListFilter? = null,
    isScanning: Boolean,
    isSaving: Boolean,
    importPdfEnabled: Boolean = true,
    snackbarHostState: SnackbarHostState,
    onNavigateToDetail: (Long, String?) -> Unit,
    onPrepareDocumentDetail: (Long) -> Unit = {},
    onNavigateToDocumentReminder: (Long) -> Unit,
    onNavigateToReminders: () -> Unit,
    onNavigateToPostScanReview: (Long) -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToSignDocument: (Long) -> Unit,
    onNavigateToDocumentList: (DocumentListFilter) -> Unit = {},
    onScanClick: () -> Unit,
    onImportPdfClick: () -> Unit,
    onHomeEmptyChanged: (Boolean) -> Unit = {},
    onFoldersRootWithoutCustomFoldersVisibleChanged: (Boolean) -> Unit = {},
    selectionChromeOwnerId: ChromeOwnerId,
    onSelectionChromeChanged: (ChromeOwnerId, DocumentSelectionChrome?) -> Unit,
    onFirstFrame: () -> Unit = {},
    onDocumentMenuExpandedChange: (Boolean) -> Unit = {},
    onNavigateBackFromDocumentList: (() -> Unit)? = null,
    foldersTabReselectionVersion: Int = 0,
    viewModel: DocumentsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val sortOrder by viewModel.sortOrder.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val currentFilter by viewModel.currentFilter.collectAsStateWithLifecycle()
    val categoryFilter by viewModel.categoryFilter.collectAsStateWithLifecycle()
    val quickFilter by viewModel.quickFilter.collectAsStateWithLifecycle()
    val selectedIds by viewModel.selectedDocumentIds.collectAsStateWithLifecycle()
    val isSelectionMode = selectedIds.isNotEmpty()
    val useHomeRecentState = shouldUseHomeRecentState(
        topLevelMode = topLevelMode,
        documentListFilter = documentListFilter,
        searchQuery = searchQuery,
        currentFilter = currentFilter,
        categoryFilter = categoryFilter,
        quickFilter = quickFilter
    )
    val uiStateFlow = remember(viewModel, useHomeRecentState) {
        if (useHomeRecentState) viewModel.homeUiState else viewModel.uiState
    }
    val uiState by uiStateFlow.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    // Folder Hub search is the only mode with a state holder, and the feature owns it:
    // the shell must not have to know this type exists. `hiltViewModel()` resolves the same
    // NavBackStackEntry the shell used, so scoping and lifetime are unchanged.
    val folderHubSearchStateHolder: FolderHubSearchStateHolder? =
        if (topLevelMode == DocumentsTopLevelMode.Folders) hiltViewModel() else null
    val fallbackFolderHubSearchQuery = remember { mutableStateOf("") }
    val folderHubSearchQueryState = folderHubSearchStateHolder
        ?.query
        ?.collectAsStateWithLifecycle()
        ?: fallbackFolderHubSearchQuery
    val folderHubSearchQuery by folderHubSearchQueryState
    val folderHubSearchUiState by folderHubSearchStateHolder
        ?.searchUiState
        ?.collectAsStateWithLifecycle()
        ?: remember(folderHubSearchQuery) {
            mutableStateOf(FolderHubSearchUiState(rawQuery = folderHubSearchQuery))
        }
    val setFolderHubSearchQuery: (String) -> Unit = remember(folderHubSearchStateHolder) {
        { query ->
            if (folderHubSearchStateHolder != null) {
                folderHubSearchStateHolder.setQuery(query)
            } else {
                fallbackFolderHubSearchQuery.value = query
            }
        }
    }
    val routeScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val shareManager = rememberShareManager(context)
    var folderToDelete by remember { mutableStateOf<Pair<FolderItem, Int>?>(null) }
    var optionsFolder by remember { mutableStateOf<Pair<FolderItem, Int>?>(null) }
    var folderToRename by remember { mutableStateOf<FolderItem?>(null) }
    var documentsToDelete by remember { mutableStateOf<List<Long>?>(null) }
    var bulkMoveRequestVersion by remember { mutableStateOf(0) }
    var folderCreatedFromSearchVersion by remember { mutableStateOf(0) }
    var folderCreatedFromSearch by remember { mutableStateOf<FolderHubCreatedFolderEvent?>(null) }
    val clearSelection = remember(viewModel) {
        { viewModel.onAction(DocumentsAction.ClearSelection) }
    }
    val moveSelectedDocuments = remember(viewModel) {
        {
            viewModel.onAction(DocumentsAction.BulkMoveOpened)
            bulkMoveRequestVersion += 1
        }
    }
    val shareSelectedDocuments = remember(viewModel) {
        { viewModel.onAction(DocumentsAction.ShareSelected) }
    }
    val deleteSelectedDocuments = remember(viewModel) {
        { viewModel.onAction(DocumentsAction.DeleteSelected) }
    }
    val selectionChrome = if (selectedIds.isEmpty()) {
        null
    } else {
        remember(selectedIds.size) {
            DocumentSelectionChrome(
                selectedCount = selectedIds.size,
                onClear = clearSelection,
                onMove = moveSelectedDocuments,
                onShare = shareSelectedDocuments,
                onDelete = deleteSelectedDocuments
            )
        }
    }

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) {
                viewModel.invalidateReadableThumbnailCache()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            onDocumentMenuExpandedChange(false)
        }
    }

    SideEffect {
        onSelectionChromeChanged(selectionChromeOwnerId, selectionChrome)
    }

    DisposableEffect(selectionChromeOwnerId) {
        onDispose {
            onSelectionChromeChanged(selectionChromeOwnerId, null)
        }
    }

    LaunchedEffect(topLevelMode, documentListFilter) {
        if (documentListFilter == null) {
            viewModel.setTopLevelMode(topLevelMode)
        }
        viewModel.onRouteEntered(topLevelMode, documentListFilter?.routeKey)
        DebugTimelineLogger.mark(
            "documents.enter",
            "mode" to topLevelMode.name,
            "filter" to (documentListFilter?.routeKey ?: "root"),
            "isScanning" to isScanning,
            "isSaving" to isSaving
        )
        withFrameNanos { }
        DebugTimelineLogger.mark(
            "documents.first_frame",
            "mode" to topLevelMode.name,
            "filter" to (documentListFilter?.routeKey ?: "root"),
            "isScanning" to isScanning,
            "isSaving" to isSaving
        )
        viewModel.onListFirstDraw(topLevelMode, documentListFilter?.routeKey)
        onFirstFrame()
        if (topLevelMode == DocumentsTopLevelMode.Home) {
            viewModel.prewarmFullLibraryState()
        }
    }

    LaunchedEffect(topLevelMode, documentListFilter) {
        if (documentListFilter != null) {
            viewModel.enterDocumentList(documentListFilter)
        } else {
            viewModel.enterTopLevel(topLevelMode)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is DocumentsEvent.RequestDeleteConfirmation -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    documentsToDelete = event.ids
                }
                is DocumentsEvent.DocumentsDeleted -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    snackbarHostState.showSnackbar(
                        context.resources.getQuantityString(
                            R.plurals.documents_deleted,
                            event.count,
                            event.count
                        )
                    )
                }
                is DocumentsEvent.DocumentsMoved -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val result = snackbarHostState.showSnackbar(
                        message = "${event.count} ${context.getString(R.string.documents_moved_to)} ${event.folderName ?: context.getString(R.string.unfiled_documents)}",
                        actionLabel = context.getString(R.string.action_show),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.onAction(
                            DocumentsAction.SetFilter(
                                if (event.folderId == null) FolderFilter.Unfiled
                                else FolderFilter.Folder(event.folderId, event.folderName ?: "")
                            )
                        )
                    }
                }
                is DocumentsEvent.Error -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    snackbarHostState.showSnackbar(context.getString(event.messageRes))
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
                is DocumentsEvent.FolderPinnedChanged -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    snackbarHostState.showSnackbar(
                        context.getString(
                            if (event.pinned) R.string.folder_pinned_to_top
                            else R.string.folder_unpinned_from_top
                        )
                    )
                }
                is DocumentsEvent.FolderCreated -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.onAction(DocumentsAction.SetFilter(FolderFilter.Folder(event.folder.id, event.folder.name)))
                    snackbarHostState.showSnackbar(context.getString(R.string.new_folder_title))
                }
                is DocumentsEvent.FolderCreatedFromSearch -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    folderCreatedFromSearchVersion += 1
                    folderCreatedFromSearch = FolderHubCreatedFolderEvent(
                        folder = event.folder,
                        version = folderCreatedFromSearchVersion
                    )
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.folder_created_announcement, event.folder.name)
                    )
                }
                is DocumentsEvent.FavoriteChanged -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    snackbarHostState.showSnackbar(
                        context.getString(
                            if (event.isFavorite) {
                                R.string.action_add_to_favorites
                            } else {
                                R.string.action_remove_from_favorites
                            }
                        )
                    )
                }
                is DocumentsEvent.NavigateToSignDocument -> onNavigateToSignDocument(event.documentId)
                is DocumentsEvent.ShareSelectedDocuments -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val intent = shareManager.buildBulkShareIntentAsync(
                        event.documents.map { it.toShareableDocument() }
                    )
                    if (intent != null) {
                        try {
                            context.startActivity(Intent.createChooser(intent, null))
                            viewModel.onAction(DocumentsAction.ClearSelection)
                        } catch (e: ActivityNotFoundException) {
                            snackbarHostState.showSnackbar(context.getString(R.string.error_share_no_app))
                        } catch (e: Exception) {
                            snackbarHostState.showSnackbar(context.getString(R.string.error_share_no_app))
                        }
                    } else {
                        snackbarHostState.showSnackbar(context.getString(R.string.error_share_no_app))
                    }
                }
                else -> Unit
            }
        }
    }
    DocumentsScreen(
        topLevelMode = topLevelMode,
        documentListFilter = documentListFilter,
        forceDocumentList = documentListFilter != null,
        uiState = uiState,
        isScanning = isScanning,
        isSaving = isSaving,
        importPdfEnabled = importPdfEnabled,
        sortOrder = sortOrder,
        searchQuery = searchQuery,
        folderSearchQuery = folderHubSearchQuery,
        folderSearchUiState = folderHubSearchUiState,
        folderCreatedFromSearch = folderCreatedFromSearch,
        foldersTabReselectionVersion = foldersTabReselectionVersion,
        selectedIds = selectedIds,
        bulkMoveRequestVersion = bulkMoveRequestVersion,
        currentFilter = currentFilter,
        categoryFilter = categoryFilter,
        quickFilter = quickFilter,
        folders = folders,
        snackbarHostState = snackbarHostState,
        onHomeEmptyChanged = onHomeEmptyChanged,
        onFoldersRootWithoutCustomFoldersVisibleChanged =
            onFoldersRootWithoutCustomFoldersVisibleChanged,
        onRequestThumbnail = viewModel::requestThumbnail,
        onDocumentPressStart = { document ->
            onPrepareDocumentDetail(document.id)
        },
        onDocumentMenuExpandedChange = onDocumentMenuExpandedChange,
        onNavigateBackFromDocumentList = onNavigateBackFromDocumentList,
        onFolderSearchQueryChange = setFolderHubSearchQuery,
        onAction = { action ->
            when (action) {
                is DocumentsAction.SortClick -> Unit
                is DocumentsAction.ToggleSelection -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.onAction(action)
                }
                is DocumentsAction.ChangeSortOrder -> {
                    viewModel.setSortOrder(action.order)
                }
                is DocumentsAction.ScanClick -> {
                    onScanClick()
                }
                is DocumentsAction.ImportPdfClick -> {
                    onImportPdfClick()
                }
                is DocumentsAction.DocumentClick -> {
                    DebugTimelineLogger.mark(
                        "home.document_open",
                        "documentId" to action.document.id
                    )
                    onNavigateToDetail(
                        action.document.id,
                        action.document.thumbnailUri
                    )
                }
                is DocumentsAction.AddReminderClick -> onNavigateToDocumentReminder(action.id)
                is DocumentsAction.ViewAllRemindersClick -> onNavigateToReminders()
                is DocumentsAction.SettingsClick -> onNavigateToSettings()
                is DocumentsAction.ViewAllDocumentsClick -> onNavigateToDocumentList(DocumentListFilter.ALL)
                is DocumentsAction.OpenDocumentListFilter -> onNavigateToDocumentList(action.filter)
                is DocumentsAction.DeleteClick -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.onAction(action)
                }
                is DocumentsAction.ShareClick -> {
                    val document = DocumentItem(
                        id = action.document.id,
                        fileName = action.document.fileName,
                        fileUri = action.document.fileUri,
                        thumbnailUri = action.document.thumbnailUri,
                        thumbnailRef = action.document.thumbnailRef,
                        createdAt = 0L,
                        pageCount = action.document.pageCount
                    )
                    routeScope.launch {
                        val intent = shareManager.buildShareIntent(document.toShareableDocument(), awaitPrepared = false)
                        if (intent != null) {
                            try {
                                context.startActivity(Intent.createChooser(intent, null))
                            } catch (e: ActivityNotFoundException) {
                                snackbarHostState.showSnackbar(context.getString(R.string.error_share_no_app))
                            } catch (e: Exception) {
                                snackbarHostState.showSnackbar(context.getString(R.string.error_share_no_app))
                            }
                        } else {
                            snackbarHostState.showSnackbar(context.getString(R.string.error_share_no_app))
                        }
                    }
                }
                is DocumentsAction.SearchQueryChanged -> {
                    viewModel.setSearchQuery(action.query)
                }
                else -> viewModel.onAction(action)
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
    documentsToDelete?.let { ids ->
        DeleteConfirmDialog(
            onConfirm = {
                viewModel.onAction(DocumentsAction.ConfirmDelete(ids))
                documentsToDelete = null
            },
            onDismiss = { documentsToDelete = null }
        )
    }
    optionsFolder?.let { (folder, count) ->
        FolderOptionsBottomSheet(
            folderName = folder.name,
            documentCount = count,
            isPinned = folder.isPinned,
            onTogglePinned = {
                viewModel.onAction(DocumentsAction.SetFolderPinned(folder.id, !folder.isPinned))
                optionsFolder = null
            },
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
