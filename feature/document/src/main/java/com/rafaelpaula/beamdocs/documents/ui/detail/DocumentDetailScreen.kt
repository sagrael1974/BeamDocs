package com.rafaelpaula.beamdocs.documents.ui.detail

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.print.PrintAttributes
import android.print.PrintManager
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TextSnippet
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditOff
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rafaelpaula.beamdocs.core.file.DisplayNameFormatter
import com.rafaelpaula.beamdocs.core.file.ShareManager
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamDetentBottomSheet
import com.rafaelpaula.beamdocs.core.ui.components.BeamSheetDetent
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.toShareableDocument
import com.rafaelpaula.beamdocs.documents.ui.rememberShareManager
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailErrorContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailFileNotFoundContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailLoadingContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailMoveToFolderDialog
import com.rafaelpaula.beamdocs.documents.ui.detail.components.OcrTextViewerSheetContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailRenameDialog
import com.rafaelpaula.beamdocs.documents.ui.intelligence.AnalysisSummaryUi
import com.rafaelpaula.beamdocs.documents.ui.needsRecovery
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfWorkspacePageLayout
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerUiState
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfWorkspaceContent
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerViewModel
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfWorkspacePageSizing
import kotlinx.coroutines.launch

@Composable
fun DocumentDetailRoute(
    documentId: Long,
    isReviewMode: Boolean,
    onNavigateBack: () -> Unit,
    onNavigateToPaywall: (String) -> Unit,
    onNavigateToSignDocument: (Long) -> Unit,
    onNavigateToDocuments: () -> Unit,
    viewModel: DocumentDetailViewModel = hiltViewModel(),
    pdfViewerViewModel: PdfViewerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val pdfViewerState by pdfViewerViewModel.uiState.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val routeScope = androidx.compose.runtime.rememberCoroutineScope()
    val shareManager = rememberShareManager(context)
    var isPreparingShare by remember { mutableStateOf(false) }

    LaunchedEffect(documentId) {
        viewModel.loadDocument(documentId)
    }

    val previewDocument = (uiState as? DocumentDetailUiState.Success)?.document
    LaunchedEffect(previewDocument?.id) {
        if (previewDocument != null) {
            pdfViewerViewModel.loadDocument(documentId = previewDocument.id)
        } else {
            pdfViewerViewModel.onBackgroundedOrLocked()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> pdfViewerViewModel.restoreAfterBackgroundIfNeeded()
                Lifecycle.Event.ON_STOP -> {
                    pdfViewerViewModel.onBackgroundedOrLocked()
                    shareManager.clearPreparedShare()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            pdfViewerViewModel.onBackgroundedOrLocked()
            shareManager.clearPreparedShare()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is DocumentDetailEvent.NavigateBack ->
                    onNavigateBack()

                is DocumentDetailEvent.ShareDocument ->
                    try {
                        isPreparingShare = true
                        handleShare(context, event.uiModel, viewModel, shareManager)
                    } finally {
                        isPreparingShare = false
                    }

                is DocumentDetailEvent.OpenDocument ->
                    handleOpen(context, event.uiModel, viewModel, shareManager)

                is DocumentDetailEvent.PrintDocument ->
                    handlePrint(context, event.uiModel, viewModel, shareManager)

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
        folders = folders,
        pdfViewerState = pdfViewerState,
        isPreparingShare = isPreparingShare,
        snackbarHostState = snackbarHostState,
        onVisiblePageChanged = pdfViewerViewModel::onVisiblePageChanged,
        onRetryPage = pdfViewerViewModel::retryPage,
        onSharePress = {
            val document = (uiState as? DocumentDetailUiState.Success)?.document ?: return@DocumentDetailScreen
            routeScope.launch {
                shareManager.prepareShare(document.toDomainForShare().toShareableDocument())
            }
        },
        onAction = viewModel::onAction
    )
}

private suspend fun handleShare(
    context: Context,
    doc: DocumentDetailUiModel,
    viewModel: DocumentDetailViewModel,
    shareManager: ShareManager
) {
    val domainDoc = doc.toDomainForShare()
    val intent = shareManager.buildShareIntent(domainDoc.toShareableDocument(), awaitPrepared = true)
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

private suspend fun handleOpen(
    context: Context,
    doc: DocumentDetailUiModel,
    viewModel: DocumentDetailViewModel,
    shareManager: ShareManager
) {
    val domainDoc = doc.toDomainForShare()
    val intent = shareManager.buildViewIntentAsync(domainDoc.toShareableDocument())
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

private suspend fun handlePrint(
    context: Context,
    doc: DocumentDetailUiModel,
    viewModel: DocumentDetailViewModel,
    shareManager: ShareManager
) {
    val domainDoc = doc.toDomainForShare()
    val adapter = shareManager.buildPrintAdapterAsync(domainDoc.toShareableDocument(), doc.displayName)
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
    folders: List<FolderItem>,
    pdfViewerState: PdfViewerUiState,
    isPreparingShare: Boolean,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onVisiblePageChanged: (Int, Int) -> Unit,
    onRetryPage: (Int, Int) -> Unit,
    onSharePress: () -> Unit,
    onAction: (DocumentDetailAction) -> Unit
) {
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var showOverflowSheet by remember { mutableStateOf(false) }
    var metadataSheetDetent by remember { mutableStateOf(BeamSheetDetent.Collapsed) }
    var showOcrTextViewer by remember { mutableStateOf(false) }
    val successState = uiState as? DocumentDetailUiState.Success
    val doc = successState?.document
    val ocrText = doc?.extractedText?.takeIf { it.isNotBlank() }
    val overflowSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ocrSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val textCopiedMessage = stringResource(R.string.ocr_text_copied)
    val palette = postScanPalette()
    val analysisSummary = doc?.let { AnalysisSummaryUi.rememberSummary(it) }
    val analysisSummaryText = analysisSummary?.let { summary ->
        "${stringResource(summary.prefixRes)}: ${summary.parts.joinToString(", ")}"
    }
    val privacyNote = doc
        ?.takeIf { it.namingSuppressedFieldCount > 0 }
        ?.let { stringResource(R.string.smart_name_privacy_note) }
    val previewPdfState = doc?.let { document ->
        pdfViewerState.withDetailMetadataFallback(document)
    } ?: pdfViewerState

    Scaffold(
        containerColor = palette.bg,
        topBar = {
            CenterAlignedTopAppBar(
                modifier = Modifier.semantics {
                    isTraversalGroup = true
                    traversalIndex = DetailTopBarTraversalIndex
                },
                title = {
                    Text(
                        text = stringResource(R.string.detail_title),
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
                    if (doc != null) {
                        IconButton(onClick = { showOverflowSheet = true }) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.post_scan_more_actions)
                            )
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
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (doc != null) {
                DetailBottomRail(
                    canSign = !doc.isSignedCopy,
                    requiresSignature = doc.requiresSignature,
                    isPreparingShare = isPreparingShare,
                    onSharePress = onSharePress,
                    onShare = { onAction(DocumentDetailAction.ShareClick) },
                    onText = { showOcrTextViewer = true },
                    onFolder = { showMoveDialog = true },
                    onSign = { onAction(DocumentDetailAction.SignClick) }
                )
            }
        }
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
                is DocumentDetailUiState.Success -> PdfWorkspaceContent(
                    uiState = previewPdfState,
                    onVisiblePageChanged = onVisiblePageChanged,
                    pageLayout = PdfWorkspacePageLayout.Horizontal,
                    pageSizing = PdfWorkspacePageSizing.FillFrame,
                    backgroundColor = palette.bg,
                    horizontalContentPadding = PaddingValues(horizontal = BeamUi.space8),
                    pageContentPadding = PaddingValues(
                        horizontal = BeamUi.space8,
                        vertical = BeamUi.space8
                    ),
                    pageContentAlignment = Alignment.Center,
                    pageSpacing = BeamUi.space4,
                    pageInnerPadding = BeamUi.space16,
                    onRetryPage = onRetryPage,
                    showLoadingIndicator = false,
                    modifier = Modifier.fillMaxSize()
                )
            }
            DetailPageIndicator(
                visiblePage = previewPdfState.visiblePage,
                pageCount = previewPdfState.pageCount,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = DetailMetadataCollapsedHeight + BeamUi.space8)
            )
            if (successState != null) {
                val sheetDocument = successState.document
                DetailMetadataDetentSheet(
                    document = sheetDocument,
                    detent = metadataSheetDetent,
                    onDetentChange = { metadataSheetDetent = it },
                    onDelete = {
                        metadataSheetDetent = BeamSheetDetent.Collapsed
                        showDeleteDialog = true
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }

    if (showOverflowSheet && successState != null) {
        val sheetDocument = successState.document
        ModalBottomSheet(
            onDismissRequest = { showOverflowSheet = false },
            sheetState = overflowSheetState
        ) {
            DetailOverflowSheetContent(
                document = sheetDocument,
                isCreatingA4Copy = successState.isCreatingA4Copy,
                onOpenExternally = {
                    showOverflowSheet = false
                    onAction(DocumentDetailAction.OpenPdfClick)
                },
                onPrint = {
                    showOverflowSheet = false
                    onAction(DocumentDetailAction.PrintClick)
                },
                onRename = {
                    showOverflowSheet = false
                    showRenameDialog = true
                },
                onSign = {
                    showOverflowSheet = false
                    onAction(DocumentDetailAction.SignClick)
                },
                onToggleFavorite = {
                    showOverflowSheet = false
                    onAction(DocumentDetailAction.ToggleFavorite(!sheetDocument.isFavorite))
                },
                onCreateA4Copy = {
                    showOverflowSheet = false
                    onAction(DocumentDetailAction.CreateA4Copy)
                },
                onMarkRequiresSignature = {
                    showOverflowSheet = false
                    onAction(DocumentDetailAction.MarkRequiresSignature)
                },
                onRemoveRequiresSignature = {
                    showOverflowSheet = false
                    onAction(DocumentDetailAction.RemoveRequiresSignature)
                }
            )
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

    if (showOcrTextViewer && doc != null) {
        ModalBottomSheet(
            onDismissRequest = { showOcrTextViewer = false },
            sheetState = ocrSheetState
        ) {
            OcrTextViewerSheetContent(
                title = stringResource(R.string.ocr_text_title),
                text = ocrText,
                ocrStatus = doc.ocrStatus,
                layoutJson = doc.ocrLayoutJson,
                smartSummary = analysisSummaryText,
                suggestedName = doc.suggestedName,
                folderName = doc.preferredFolderName ?: doc.folderName,
                privacyNote = privacyNote,
                canRetryOcr = doc.ocrStatus.needsRecovery,
                onCopyAll = { text ->
                    clipboardManager.setText(AnnotatedString(text))
                    Toast.makeText(context, textCopiedMessage, Toast.LENGTH_SHORT).show()
                },
                onShareText = { text -> sharePlainText(context, text) },
                onRetryOcr = {
                    showOcrTextViewer = false
                    onAction(DocumentDetailAction.RetryOcr)
                }
            )
        }
    }

    if (showRenameDialog) {
        val currentName = (uiState as? DocumentDetailUiState.Success)?.document
            ?.let { document ->
                document.displayName.ifBlank {
                    DisplayNameFormatter.fromPdfFileName(document.fileName)
                }
            }
            .orEmpty()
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

private fun PdfViewerUiState.withDetailMetadataFallback(
    document: DocumentDetailUiModel
): PdfViewerUiState =
    copy(
        documentTitle = documentTitle ?: document.displayName,
        thumbnailUri = thumbnailUri ?: document.thumbnailUri,
        pageCount = pageCount.takeIf { it > 0 } ?: document.pageCount.coerceAtLeast(1),
        visiblePage = visiblePage.coerceAtLeast(0)
    )

@Composable
private fun DetailMetadataDetentSheet(
    document: DocumentDetailUiModel,
    detent: BeamSheetDetent,
    onDetentChange: (BeamSheetDetent) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    BeamDetentBottomSheet(
        detent = detent,
        onDetentChange = onDetentChange,
        collapsedHeight = DetailMetadataCollapsedHeight,
        expandedHeight = DetailMetadataExpandedHeight,
        modifier = modifier,
        containerColor = if (palette.isDark) palette.surfaceRaised else palette.surface,
        contentColor = palette.text,
        border = BorderStroke(BeamUi.borderHairline, palette.borderSoft),
        collapsedContent = {
            DetailMetadataCollapsedContent(
                document = document,
                onExpand = { onDetentChange(BeamSheetDetent.Expanded) }
            )
        },
        expandedContent = {
            DetailMetadataSheetContent(
                document = document,
                onDelete = onDelete
            )
        }
    )
}

@Composable
private fun DetailMetadataCollapsedContent(
    document: DocumentDetailUiModel,
    onExpand: () -> Unit
) {
    val palette = BeamColors.current
    val sheetContentDescription = stringResource(R.string.cd_detail_metadata_sheet)
    val handleContentDescription = stringResource(R.string.cd_detail_metadata_sheet_handle)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = DetailMetadataCollapsedHeight)
            .clickable(onClick = onExpand)
            .semantics(mergeDescendants = true) {
                contentDescription = sheetContentDescription
                role = Role.Button
            }
            .padding(
                start = BeamUi.space16,
                top = BeamUi.space8,
                end = BeamUi.space16,
                bottom = BeamUi.space12
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        Surface(
            modifier = Modifier
                .size(width = DetailSheetHandleWidth, height = DetailSheetHandleHeight)
                .clearAndSetSemantics {
                    contentDescription = handleContentDescription
                },
            shape = RoundedCornerShape(BeamRadius.pill),
            color = palette.textMuted.copy(alpha = DetailSheetHandleAlpha),
            content = {}
        )
        Text(
            text = document.displayName,
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.titleSmall,
            color = palette.text,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DetailMetadataSheetContent(
    document: DocumentDetailUiModel,
    onDelete: () -> Unit
) {
    val palette = BeamColors.current
    val fileInfo = stringResource(
        R.string.detail_file_info_value,
        pluralStringResource(R.plurals.page_count, document.pageCount, document.pageCount)
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space20)
            .padding(bottom = BeamUi.space24),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
    ) {
        Text(
            text = stringResource(R.string.detail_metadata_title),
            style = MaterialTheme.typography.titleLarge,
            color = palette.text,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        DetailMetadataRow(
            label = stringResource(R.string.review_document_name_label),
            value = document.displayName
        )
        DetailMetadataRow(
            label = stringResource(R.string.review_folder_label),
            value = document.folderName ?: stringResource(R.string.no_folder),
            mutedValue = document.folderName == null
        )
        DetailMetadataRow(
            label = stringResource(R.string.detail_created_at),
            value = document.formattedDate
        )
        DetailMetadataRow(
            label = stringResource(R.string.detail_file_info),
            value = fileInfo
        )
        HorizontalDivider(
            modifier = Modifier.padding(top = BeamUi.space4),
            color = palette.borderSoft
        )
        Surface(
            onClick = onDelete,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.minTouchTarget),
            shape = RoundedCornerShape(BeamRadius.md),
            color = palette.dangerCont,
            contentColor = palette.danger
        ) {
            Row(
                modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space12),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
                Text(
                    text = stringResource(R.string.delete),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DetailMetadataRow(
    label: String,
    value: String,
    mutedValue: Boolean = false
) {
    val palette = BeamColors.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = if (mutedValue) palette.textMuted else palette.text,
            fontWeight = FontWeight.SemiBold,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DetailBottomRail(
    canSign: Boolean,
    requiresSignature: Boolean,
    isPreparingShare: Boolean,
    onSharePress: () -> Unit,
    onShare: () -> Unit,
    onText: () -> Unit,
    onFolder: () -> Unit,
    onSign: () -> Unit
) {
    val palette = BeamColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start = BeamUi.space16,
                top = BeamUi.space8,
                end = BeamUi.space16,
                bottom = BeamUi.space12
            )
            .semantics {
                isTraversalGroup = true
                traversalIndex = DetailBottomRailTraversalIndex
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = DetailBottomRailMaxWidth)
                .height(DetailBottomRailHeight),
            shape = RoundedCornerShape(BeamRadius.sheet),
            color = if (palette.isDark) palette.surfaceRaised else BeamSurface.bottomNavigationContainer,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            tonalElevation = BeamElevation.raised,
            shadowElevation = BeamElevation.floating,
            border = BorderStroke(BeamUi.borderHairline, BeamSurface.borderSubtle)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .padding(horizontal = BeamUi.space4),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val showSignAction = canSign && requiresSignature
                if (showSignAction) {
                    DetailRailAction(
                        icon = Icons.Default.Draw,
                        label = stringResource(R.string.sign_document_action_short),
                        onClick = onSign,
                        emphasized = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                DetailRailAction(
                    icon = Icons.Default.Share,
                    label = stringResource(R.string.share),
                    onClick = onShare,
                    onPress = onSharePress,
                    isLoading = isPreparingShare,
                    emphasized = !showSignAction,
                    modifier = Modifier.weight(1f)
                )
                DetailRailAction(
                    icon = Icons.AutoMirrored.Filled.TextSnippet,
                    label = stringResource(R.string.detail_rail_text),
                    onClick = onText,
                    modifier = Modifier.weight(1f)
                )
                DetailRailAction(
                    icon = Icons.Default.Folder,
                    label = stringResource(R.string.smart_folder),
                    onClick = onFolder,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DetailRailAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    isLoading: Boolean = false,
    onPress: (() -> Unit)? = null
) {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    val actionEnabled = !isLoading
    val containerColor = if (emphasized) {
        stateLayer.selectedContainer
    } else {
        Color.Transparent
    }
    val contentColor = when {
        !actionEnabled -> stateLayer.disabledContent
        emphasized -> palette.primary
        else -> palette.text
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxHeight()
            .padding(horizontal = BeamUi.space4, vertical = BeamUi.space6)
            .then(
                if (onPress != null && actionEnabled) {
                    Modifier.pointerInput(onPress) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            onPress()
                        }
                    }
                } else {
                    Modifier
                }
            )
            .semantics(mergeDescendants = true) {
                contentDescription = label
                role = Role.Button
                if (!actionEnabled) {
                    disabled()
                }
            },
        enabled = actionEnabled,
        shape = RoundedCornerShape(BeamRadius.md),
        color = containerColor,
        contentColor = contentColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = BeamUi.space4, vertical = BeamUi.space8),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(DetailRailIconSize),
                    strokeWidth = BeamUi.borderThin * 2,
                    color = contentColor
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(DetailRailIconSize)
                )
            }
            Spacer(Modifier.size(BeamUi.space4))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun DetailOverflowSheetContent(
    document: DocumentDetailUiModel,
    isCreatingA4Copy: Boolean,
    onOpenExternally: () -> Unit,
    onPrint: () -> Unit,
    onRename: () -> Unit,
    onSign: () -> Unit,
    onToggleFavorite: () -> Unit,
    onCreateA4Copy: () -> Unit,
    onMarkRequiresSignature: () -> Unit,
    onRemoveRequiresSignature: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space16)
            .padding(bottom = BeamUi.space20)
    ) {
        DetailOverflowAction(
            icon = Icons.AutoMirrored.Filled.OpenInNew,
            label = stringResource(R.string.detail_action_open_externally),
            onClick = onOpenExternally
        )
        DetailOverflowAction(
            icon = Icons.Default.Print,
            label = stringResource(R.string.post_scan_action_print),
            onClick = onPrint
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = BeamUi.space8),
            color = MaterialTheme.colorScheme.outlineVariant
        )
        DetailOverflowAction(
            icon = Icons.Default.Edit,
            label = stringResource(R.string.rename),
            onClick = onRename
        )
        DetailOverflowAction(
            icon = if (document.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
            label = stringResource(
                if (document.isFavorite) {
                    R.string.action_remove_from_favorites
                } else {
                    R.string.action_add_to_favorites
                }
            ),
            onClick = onToggleFavorite
        )
        if (!document.isSignedCopy && !document.requiresSignature) {
            DetailOverflowAction(
                icon = Icons.Default.Draw,
                label = stringResource(R.string.sign_document_action_short),
                onClick = onSign
            )
        }
        if (document.canCreateA4Copy) {
            DetailOverflowAction(
                icon = Icons.Default.PictureAsPdf,
                label = stringResource(R.string.detail_action_create_a4_copy),
                onClick = onCreateA4Copy,
                enabled = !isCreatingA4Copy
            )
        }
        if (!document.isSignedCopy) {
            if (document.requiresSignature) {
                DetailOverflowAction(
                    icon = Icons.Default.EditOff,
                    label = stringResource(R.string.action_remove_to_sign),
                    onClick = onRemoveRequiresSignature
                )
            } else {
                DetailOverflowAction(
                    icon = Icons.Default.Edit,
                    label = stringResource(R.string.action_mark_to_sign),
                    onClick = onMarkRequiresSignature
                )
            }
        }
    }
}

@Composable
private fun DetailOverflowAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    destructive: Boolean = false
) {
    val contentColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = DisabledActionAlpha)
        destructive -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget),
        enabled = enabled,
        shape = RoundedCornerShape(BeamRadius.md),
        color = Color.Transparent,
        contentColor = contentColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space8, vertical = BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(DetailOverflowIconSize)
            )
            Spacer(Modifier.size(BeamUi.space12))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DetailPageIndicator(
    visiblePage: Int,
    pageCount: Int,
    modifier: Modifier = Modifier
) {
    if (pageCount <= 1) return
    val palette = BeamColors.current
    val displayPage = visiblePage.coerceIn(0, pageCount - 1) + 1
    val accessibilityLabel = stringResource(
        R.string.pdf_viewer_page_indicator,
        displayPage,
        pageCount
    )

    Surface(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = BeamUi.space16)
            .widthIn(max = DetailPageIndicatorMaxWidth)
            .clearAndSetSemantics {
                contentDescription = accessibilityLabel
                traversalIndex = DetailPageIndicatorTraversalIndex
            },
        shape = androidx.compose.foundation.shape.RoundedCornerShape(BeamRadius.pill),
        color = if (palette.isDark) palette.surfaceVar else MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        contentColor = palette.text,
        tonalElevation = BeamUi.space4
    ) {
        Text(
            text = "$displayPage / $pageCount",
            modifier = Modifier.padding(
                horizontal = BeamUi.space12,
                vertical = BeamUi.space8
            ),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun sharePlainText(context: Context, text: String) {
    if (text.isBlank()) return
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    try {
        context.startActivity(Intent.createChooser(intent, null))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, context.getString(R.string.error_share_no_app), Toast.LENGTH_SHORT).show()
    }
}

private val DetailBottomRailHeight = 68.dp
private val DetailBottomRailMaxWidth = 520.dp
private val DetailPageIndicatorMaxWidth = 132.dp
private val DetailMetadataCollapsedHeight = 72.dp
private val DetailMetadataExpandedHeight = 360.dp
private val DetailSheetHandleWidth = 42.dp
private val DetailSheetHandleHeight = 4.dp
private val DetailRailIconSize = BeamUi.iconMd
private val DetailOverflowIconSize = 24.dp

private const val DetailTopBarTraversalIndex = 0f
private const val DetailPageIndicatorTraversalIndex = 1.5f
private const val DetailBottomRailTraversalIndex = 2f
private const val DisabledActionAlpha = 0.38f
private const val DetailSheetHandleAlpha = 0.38f
