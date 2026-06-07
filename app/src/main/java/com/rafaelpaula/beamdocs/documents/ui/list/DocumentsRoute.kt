package com.rafaelpaula.beamdocs.documents.ui.list

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.file.ShareManager
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.components.DeleteFolderConfirmDialog
import com.rafaelpaula.beamdocs.documents.ui.list.components.FolderOptionsBottomSheet
import com.rafaelpaula.beamdocs.documents.ui.list.components.RenameFolderDialog
import com.rafaelpaula.beamdocs.paywall.PaywallSource
import com.rafaelpaula.beamdocs.scanner.ui.ScanUiState
import com.rafaelpaula.beamdocs.scanner.ui.ScanViewModel
import com.rafaelpaula.beamdocs.scanner.ui.toActionRes
import com.rafaelpaula.beamdocs.scanner.ui.toMessageRes
import com.rafaelpaula.beamdocs.scanner.ui.toPaywallSource
import kotlinx.coroutines.launch

@Composable
fun DocumentsRoute(
    onNavigateToDetail: (Long) -> Unit,
    onNavigateToReminders: () -> Unit,
    onNavigateToPostScanReview: (Long) -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToPaywall: (String) -> Unit,
    onNavigateToSignDocument: (Long) -> Unit,
    viewModel: DocumentsViewModel = hiltViewModel(),
    scanViewModel: ScanViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scanState by scanViewModel.uiState.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val sortOrder by viewModel.sortOrder.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val currentFilter by viewModel.currentFilter.collectAsStateWithLifecycle()
    val categoryFilter by viewModel.categoryFilter.collectAsStateWithLifecycle()
    val quickFilter by viewModel.quickFilter.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val routeScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val scanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        scanViewModel.handleScanResult(result.resultCode, result.data)
    }
    val importPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { scanViewModel.importPdf(it) }
    }
    var folderToDelete by remember { mutableStateOf<Pair<FolderItem, Int>?>(null) }
    var optionsFolder by remember { mutableStateOf<Pair<FolderItem, Int>?>(null) }
    var folderToRename by remember { mutableStateOf<FolderItem?>(null) }
    LaunchedEffect(scanState) {
        when (val state = scanState) {
            is ScanUiState.Success -> {
                scanViewModel.resetState()
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onNavigateToPostScanReview(state.documentId)
                snackbarHostState.showSnackbar(context.getString(R.string.scan_ready_to_review))
            }
            is ScanUiState.ImportSuccess -> {
                scanViewModel.resetState()
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onNavigateToPostScanReview(state.documentId)
                snackbarHostState.showSnackbar(context.getString(R.string.import_ready_to_review))
            }
            is ScanUiState.Error -> {
                val result = snackbarHostState.showSnackbar(
                    message = context.getString(state.error.toMessageRes()),
                    actionLabel = state.error.toActionRes()?.let(context::getString)
                )
                val paywallSource = state.error.toPaywallSource()
                if (result == SnackbarResult.ActionPerformed && paywallSource != null) {
                    onNavigateToPaywall(paywallSource)
                }
                scanViewModel.resetState()
            }
            else -> Unit
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is DocumentsEvent.DocumentsPendingDeletion -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val message = context.resources.getQuantityString(
                        R.plurals.documents_deleted,
                        event.ids.size,
                        event.ids.size
                    )
                    val result = snackbarHostState.showSnackbar(
                        message = message,
                        actionLabel = context.getString(R.string.undo),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.onAction(DocumentsAction.UndoDelete(event.ids))
                    } else if (result == SnackbarResult.Dismissed) {
                        viewModel.onAction(DocumentsAction.ConfirmDelete(event.ids))
                    }
                }
                is DocumentsEvent.DocumentDeleted -> Unit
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
                is DocumentsEvent.FolderLimitReached -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(R.string.free_folder_limit_reached, event.limit),
                        actionLabel = context.getString(R.string.upsell_snackbar_action),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        onNavigateToPaywall(PaywallSource.FOLDER_LIMIT)
                    }
                }
                is DocumentsEvent.FolderCreated -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.onAction(DocumentsAction.SetFilter(FolderFilter.Folder(event.folder.id, event.folder.name)))
                    snackbarHostState.showSnackbar(context.getString(R.string.new_folder_title))
                }
                is DocumentsEvent.NavigateToSignDocument -> onNavigateToSignDocument(event.documentId)
                is DocumentsEvent.NavigateToPaywall -> onNavigateToPaywall(event.source)
                is DocumentsEvent.ShareSelectedDocuments -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val intent = ShareManager(context).buildBulkShareIntent(event.documents)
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
                is DocumentsEvent.DocumentsMarkedToSign -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val message = context.resources.getQuantityString(
                        R.plurals.documents_marked_to_sign,
                        event.count,
                        event.count
                    )
                    snackbarHostState.showSnackbar(message)
                }
                else -> Unit
            }
        }
    }
    val selectedIds by viewModel.selectedIds.collectAsStateWithLifecycle()
    DocumentsScreen(
        uiState = uiState,
        scanState = scanState,
        isPro = isPro,
        sortOrder = sortOrder,
        searchQuery = searchQuery,
        selectedIds = selectedIds,
        currentFilter = currentFilter,
        categoryFilter = categoryFilter,
        quickFilter = quickFilter,
        folders = folders,
        snackbarHostState = snackbarHostState,
        onAction = { action ->
            when (action) {
                is DocumentsAction.SortClick -> {
                    if (!viewModel.canUseAdvancedSort()) onNavigateToPaywall(PaywallSource.ADVANCED_SORTING)
                }
                is DocumentsAction.ToggleSelection -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.onAction(action)
                }
                is DocumentsAction.ChangeSortOrder -> {
                    viewModel.setSortOrder(action.order)
                }
                is DocumentsAction.ScanClick -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    scanViewModel.startScan(context as Activity, scanLauncher, requiresSignature = false)
                }
                is DocumentsAction.ImportPdfClick -> {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    importPdfLauncher.launch("application/pdf")
                }
                is DocumentsAction.DocumentClick -> onNavigateToDetail(action.id)
                is DocumentsAction.ViewAllRemindersClick -> onNavigateToReminders()
                is DocumentsAction.SettingsClick -> onNavigateToSettings()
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
                        createdAt = 0L,
                        pageCount = action.document.pageCount
                    )
                    val intent = ShareManager(context).buildShareIntent(document)
                    if (intent != null) {
                        try {
                            context.startActivity(Intent.createChooser(intent, null))
                        } catch (e: ActivityNotFoundException) {
                            routeScope.launch {
                                snackbarHostState.showSnackbar(context.getString(R.string.error_share_no_app))
                            }
                        } catch (e: Exception) {
                            routeScope.launch {
                                snackbarHostState.showSnackbar(context.getString(R.string.error_share_no_app))
                            }
                        }
                    } else {
                        routeScope.launch {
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
    optionsFolder?.let { (folder, count) ->
        FolderOptionsBottomSheet(
            folderName = folder.name,
            documentCount = count,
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
