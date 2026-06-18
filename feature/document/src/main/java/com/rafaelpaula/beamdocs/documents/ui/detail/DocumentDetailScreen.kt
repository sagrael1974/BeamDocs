package com.rafaelpaula.beamdocs.documents.ui.detail

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.print.PrintAttributes
import android.print.PrintManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.file.ShareManager
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.toShareableDocument
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailErrorContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailFileNotFoundContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailLoadingContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailMoveToFolderDialog
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailRenameDialog
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerViewModel

@Composable
fun DocumentDetailRoute(
    documentId: Long,
    isReviewMode: Boolean,
    onNavigateBack: () -> Unit,
    onNavigateToPaywall: (String) -> Unit,
    onNavigateToSignDocument: (Long) -> Unit,
    onNavigateToPdfViewer: (Long) -> Unit,
    onNavigateToDocuments: () -> Unit,
    viewModel: DocumentDetailViewModel = hiltViewModel(),
    pdfViewerViewModel: PdfViewerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isPro by viewModel.isPro.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(documentId) {
        viewModel.loadDocument(documentId)
    }

    val previewDocument = (uiState as? DocumentDetailUiState.Success)?.document
    LaunchedEffect(previewDocument?.id, previewDocument?.fileUri) {
        if (previewDocument != null) {
            pdfViewerViewModel.startConditionalPreload(
                documentId = previewDocument.id,
                pdfPath = previewDocument.fileUri
            )
        } else {
            pdfViewerViewModel.cancelConditionalPreload()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                pdfViewerViewModel.onBackgroundedOrLocked()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            pdfViewerViewModel.cancelConditionalPreload()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is DocumentDetailEvent.NavigateBack ->
                    onNavigateBack()

                is DocumentDetailEvent.ShareDocument ->
                    handleShare(context, event.uiModel, viewModel)

                is DocumentDetailEvent.OpenDocument ->
                    handleOpen(context, event.uiModel, viewModel)

                is DocumentDetailEvent.PrintDocument ->
                    handlePrint(context, event.uiModel, viewModel)

                is DocumentDetailEvent.NavigateToSignDocument ->
                    onNavigateToSignDocument(event.documentId)

                is DocumentDetailEvent.NavigateToPaywall ->
                    onNavigateToPaywall(event.source)

                is DocumentDetailEvent.ShowMessage ->
                    snackbarHostState.showSnackbar(context.getString(event.messageRes))

                is DocumentDetailEvent.ShowError ->
                    snackbarHostState.showSnackbar(context.getString(event.messageRes))

                is DocumentDetailEvent.SmartSuggestionApplied ->
                    if (isReviewMode) onNavigateToDocuments()

                is DocumentDetailEvent.PostScanReviewSaved ->
                    onNavigateToDocuments()

                is DocumentDetailEvent.PostScanReviewDiscarded ->
                    onNavigateToDocuments()

                is DocumentDetailEvent.FolderCreated -> Unit
                is DocumentDetailEvent.ReminderSaved -> Unit
            }
        }
    }

    DocumentDetailScreen(
        uiState = uiState,
        isPro = isPro,
        isReviewMode = isReviewMode,
        folders = folders,
        snackbarHostState = snackbarHostState,
        onPreviewClick = onNavigateToPdfViewer,
        onAction = viewModel::onAction
    )
}

private fun handleShare(
    context: Context,
    doc: DocumentDetailUiModel,
    viewModel: DocumentDetailViewModel
) {
    val domainDoc = doc.toDomainForShare()
    val intent = ShareManager(context).buildShareIntent(domainDoc.toShareableDocument())
    if (intent != null) {
        try {
            context.startActivity(Intent.createChooser(intent, null))
            viewModel.onShareCompleted()
        } catch (e: ActivityNotFoundException) {
            viewModel.onShareFailed("no_share_app")
        } catch (e: Exception) {
            viewModel.onShareFailed("start_activity_failed")
        }
    } else {
        viewModel.onShareFailed("no_app_or_file_missing")
    }
}

private fun handleOpen(
    context: Context,
    doc: DocumentDetailUiModel,
    viewModel: DocumentDetailViewModel
) {
    val domainDoc = doc.toDomainForShare()
    val intent = ShareManager(context).buildViewIntent(domainDoc.toShareableDocument())
    if (intent == null) {
        viewModel.onOpenFailed("file_missing_or_uri_failed")
        return
    }
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        viewModel.onOpenFailed("no_pdf_viewer")
    } catch (e: Exception) {
        viewModel.onOpenFailed("start_activity_failed")
    }
}

private fun handlePrint(
    context: Context,
    doc: DocumentDetailUiModel,
    viewModel: DocumentDetailViewModel
) {
    val domainDoc = doc.toDomainForShare()
    val adapter = ShareManager(context).buildPrintAdapter(domainDoc.toShareableDocument(), doc.displayName)
    if (adapter == null) {
        viewModel.onPrintFailed("file_missing_or_uri_failed")
        return
    }
    try {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        printManager.print(
            doc.displayName,
            adapter,
            PrintAttributes.Builder()
                .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                .setColorMode(PrintAttributes.COLOR_MODE_COLOR)
                .build()
        )
    } catch (e: Exception) {
        viewModel.onPrintFailed("print_start_failed")
    }
}

private fun DocumentDetailUiModel.toDomainForShare() = DocumentItem(
    id = id,
    fileName = fileName,
    fileUri = fileUri,
    thumbnailUri = thumbnailUri,
    createdAt = 0L,
    pageCount = pageCount
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentDetailScreen(
    uiState: DocumentDetailUiState,
    isPro: Boolean,
    isReviewMode: Boolean,
    folders: List<FolderItem>,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onPreviewClick: (Long) -> Unit,
    onAction: (DocumentDetailAction) -> Unit
) {
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }
    val palette = postScanPalette()

    Scaffold(
        containerColor = palette.bg,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { onAction(DocumentDetailAction.BackClick) }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back_button)
                        )
                    }
                },
                actions = {
                    val successState = uiState as? DocumentDetailUiState.Success
                    val doc = successState?.document
                    if (doc != null) {
                        IconButton(onClick = { onAction(DocumentDetailAction.ShareClick) }) {
                            Icon(
                                Icons.Default.Share,
                                contentDescription = stringResource(R.string.share)
                            )
                        }
                        var showMenu by remember { mutableStateOf(false) }
                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = null)
                            }
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.open_pdf)) },
                                    onClick = { showMenu = false; onAction(DocumentDetailAction.OpenPdfClick) },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null) }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.rename)) },
                                    onClick = { showMenu = false; showRenameDialog = true },
                                    leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.detail_action_move_short)) },
                                    onClick = { showMenu = false; showMoveDialog = true },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null) }
                                )
                                if (doc.canCreateA4Copy) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.detail_action_create_a4_copy)) },
                                        onClick = {
                                            showMenu = false
                                            onAction(DocumentDetailAction.CreateA4Copy)
                                        },
                                        enabled = !successState.isCreatingA4Copy,
                                        leadingIcon = { Icon(Icons.Default.PictureAsPdf, contentDescription = null) }
                                    )
                                }
                                if (!doc.isSignedCopy) {
                                    if (doc.requiresSignature) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.action_sign_now)) },
                                            onClick = { showMenu = false; onAction(DocumentDetailAction.SignClick) },
                                            leadingIcon = { Icon(Icons.Default.Draw, contentDescription = null) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.action_remove_to_sign)) },
                                            onClick = { showMenu = false; onAction(DocumentDetailAction.RemoveRequiresSignature) },
                                            leadingIcon = { Icon(Icons.Default.EditOff, contentDescription = null) }
                                        )
                                    } else {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.sign_document_action_short)) },
                                            onClick = { showMenu = false; onAction(DocumentDetailAction.SignClick) },
                                            leadingIcon = { Icon(Icons.Default.Draw, contentDescription = null) }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.action_mark_to_sign)) },
                                            onClick = { showMenu = false; onAction(DocumentDetailAction.MarkRequiresSignature) },
                                            leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.bg,
                    navigationIconContentColor = palette.text,
                    actionIconContentColor = palette.text
                )
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (val state = uiState) {
                is DocumentDetailUiState.Loading -> DetailLoadingContent()
                is DocumentDetailUiState.FileNotFound -> DetailFileNotFoundContent(
                    onDeleteOrphan = { onAction(DocumentDetailAction.DeleteOrphanClick) },
                    onBack = { onAction(DocumentDetailAction.BackClick) }
                )
                is DocumentDetailUiState.Error -> DetailErrorContent(message = state.message)
                is DocumentDetailUiState.Success -> DetailContent(
                    document = state.document,
                    isPro = isPro,
                    folders = folders,
                    onPreviewClick = { onPreviewClick(state.document.id) },
                    onDelete = { showDeleteDialog = true },
                    onRetryOcr = { onAction(DocumentDetailAction.RetryOcr) },
                    onApplySmartSuggestion = { name, category, folderName ->
                        onAction(DocumentDetailAction.ApplySmartSuggestion(name, category, folderName))
                    },
                    onApplySuggestedName = { name ->
                        onAction(DocumentDetailAction.ApplySuggestedName(name))
                    },
                    onIgnoreSmartSuggestion = { onAction(DocumentDetailAction.IgnoreSmartSuggestion) }
                )
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(stringResource(R.string.delete_confirm_message)) },
            confirmButton = {
                TextButton(onClick = {
                    onAction(DocumentDetailAction.DeleteClick)
                    showDeleteDialog = false
                }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showRenameDialog) {
        val currentName = (uiState as? DocumentDetailUiState.Success)
            ?.document?.fileName?.removeSuffix(".pdf") ?: ""
        DetailRenameDialog(
            currentName = currentName,
            onConfirm = { newName ->
                onAction(DocumentDetailAction.RenameConfirm(newName))
                showRenameDialog = false
            },
            onDismiss = { showRenameDialog = false }
        )
    }

    if (showMoveDialog) {
        val doc = (uiState as? DocumentDetailUiState.Success)?.document
        DetailMoveToFolderDialog(
            folders = folders,
            selectedFolderId = doc?.folderId,
            onMove = { folderId ->
                onAction(DocumentDetailAction.MoveToFolder(folderId))
                showMoveDialog = false
            },
            onDismiss = { showMoveDialog = false }
        )
    }
}
