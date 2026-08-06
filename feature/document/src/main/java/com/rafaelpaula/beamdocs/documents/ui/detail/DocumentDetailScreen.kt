package com.rafaelpaula.beamdocs.documents.ui.detail

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.paywall.PaywallSource
import com.rafaelpaula.beamdocs.signing.ui.InPlaceSigningSession
import com.rafaelpaula.beamdocs.signing.ui.LocalInPlaceSigningUi
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rafaelpaula.beamdocs.core.file.DisplayNameFormatter
import com.rafaelpaula.beamdocs.core.file.ShareManager
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheetDragHandle
import com.rafaelpaula.beamdocs.core.ui.components.BeamDestructiveConfirmDialog
import com.rafaelpaula.beamdocs.core.ui.components.BeamPageOverlaySurface
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.toShareableDocument
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionConfidence
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionPolicy
import com.rafaelpaula.beamdocs.documents.ui.rememberShareManager
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DocumentTypePickerDialog
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailCollapsedOcrDock
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailDocumentControlPanel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailDocumentInfoSheet
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailErrorContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailFileNotFoundContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailGoToLastPageHint
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOcrBottomPanel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOpeningContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOverflowSheetContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailPreviewPanel
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailRenameDialog
import com.rafaelpaula.beamdocs.documents.ui.detail.components.FIRST_PAGE_INDEX
import com.rafaelpaula.beamdocs.documents.ui.detail.components.SmartSuggestionEditSheet
import com.rafaelpaula.beamdocs.documents.ui.detail.components.detailSigningBottomChromeHeight
import com.rafaelpaula.beamdocs.documents.ui.detail.components.documentWorkspaceTelemetry
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.components.MoveToFolderDialog
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.smart.folderSuggestionName
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfPreviewRenderWidthPolicy
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerUiState
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerPageSlot
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerViewModel
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentThumbnailHandoff
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewer
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewerBackResult
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewerEvent
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewerState
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewerUiState
import com.rafaelpaula.beamdocs.documents.ui.viewer.OcrPanelPosition
import com.rafaelpaula.beamdocs.documents.ui.viewer.rememberDocumentViewerState
import com.rafaelpaula.beamdocs.documents.ui.viewer.traceViewerSection
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

@Composable
fun DocumentDetailRoute(
    documentId: Long,
    openReminderSheet: Boolean,
    startSigning: Boolean = false,
    thumbnailHandoff: DocumentThumbnailHandoff? = null,
    detailChromeVisible: Boolean,
    routeTelemetryKey: String = "document-$documentId",
    routeEnteredAtMillis: Long = System.currentTimeMillis(),
    onNavigateBack: () -> Unit,
    onNavigateToPaywall: (String) -> Unit,
    onNavigateToSignDocument: (Long) -> Unit,
    onSignedCopySaved: (newDocumentId: Long, cameFromPostScan: Boolean) -> Unit = { _, _ -> },
    onNavigateToDocuments: () -> Unit,
    onPdfFirstPageRendered: (Long) -> Unit = {},
    onOpenReminderSheetConsumed: (Long) -> Unit = {},
    onStartSigningConsumed: (Long) -> Unit = {},
    viewModel: DocumentDetailViewModel = hiltViewModel(),
    pdfViewerViewModel: PdfViewerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var hasStableShellDrawn by remember(documentId) { mutableStateOf(false) }
    var isRouteForeground by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }

    viewModel.onRouteEntered(
        id = documentId,
        routeTelemetryKey = routeTelemetryKey,
        enteredAtMillis = routeEnteredAtMillis
    )
    viewModel.onShellComposed(documentId, routeTelemetryKey)

    LaunchedEffect(documentId) {
        DebugTimelineLogger.mark("detail.enter", "documentId" to documentId)
        viewModel.loadDocumentForPreview(documentId)
    }

    val previewDocument = (uiState as? DocumentDetailUiState.Success)?.document
    val canAttachPdfWorkspace = previewDocument != null && hasStableShellDrawn && isRouteForeground
    // Predict the width PdfWorkspaceContent will measure so the first render and
    // the measurement-driven render target the same value and the second
    // deduplicates (F4). The measured width stays authoritative (§6.2/§6.4).
    val predictedPreviewWidthPx = remember {
        val metrics = context.resources.displayMetrics
        PdfPreviewRenderWidthPolicy.predictedDetailPreviewWidthPx(
            screenWidthPx = metrics.widthPixels,
            screenHeightPx = metrics.heightPixels,
            density = metrics.density
        )
    }
    // Open the workspace once per document entry. Returning from background must NOT
    // re-open here: canAttachPdfWorkspace flips false→true on resume, so a re-open would
    // race restoreAfterBackgroundIfNeeded (the resume owner, which restores the saved
    // page). Since Slice 2 made openResolvedDocument synchronous, that re-open wins the
    // race and resets the viewer to page 0, dropping the saved page. Resume is handled
    // solely by restoreAfterBackgroundIfNeeded below.
    var hasOpenedPdfWorkspace by remember(documentId) { mutableStateOf(false) }
    LaunchedEffect(previewDocument?.id, canAttachPdfWorkspace) {
        if (previewDocument != null && canAttachPdfWorkspace && !hasOpenedPdfWorkspace) {
            hasOpenedPdfWorkspace = true
            // Detail already resolved the row (loadDocumentForPreview), so hand the
            // resolved fields straight to the viewer instead of re-reading the row
            // through documentResolver (F3, plan §5).
            pdfViewerViewModel.openResolvedDocument(
                documentId = previewDocument.id,
                pdfPath = previewDocument.fileUri,
                displayName = previewDocument.displayName,
                fileName = previewDocument.fileName,
                thumbnailUri = previewDocument.thumbnailUri,
                pageCount = previewDocument.pageCount,
                targetWidthPx = predictedPreviewWidthPx
            )
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isRouteForeground = when (event) {
                Lifecycle.Event.ON_START -> true
                Lifecycle.Event.ON_STOP -> false
                else -> isRouteForeground
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            isRouteForeground = false
        }
    }

    if (uiState is DocumentDetailUiState.Loading) {
        DocumentDetailOpeningShell(
            thumbnailHandoff = thumbnailHandoff,
            detailChromeVisible = detailChromeVisible,
            onShellPlaced = { viewModel.onShellPlaced(documentId) },
            onShellFirstDraw = {
                hasStableShellDrawn = true
                viewModel.onShellFirstDraw(documentId)
            },
            onPreviewArtifactShown = { artifact -> viewModel.onPreviewArtifactShown(documentId, artifact) },
            onOpeningControlPanelFirstDraw = { viewModel.onOpeningControlPanelFirstDraw(documentId) },
            onNavigateBack = {
                viewModel.onDetailBackTap(documentId)
                onNavigateBack()
            }
        )
        return
    }

    val pdfViewerState by pdfViewerViewModel.uiState.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val routeScope = androidx.compose.runtime.rememberCoroutineScope()
    val shareManager = rememberShareManager(context)
    var isPreparingShare by remember { mutableStateOf(false) }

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
                    traceViewerSection("DocumentDetail.Exit") {
                        viewModel.onDetailBackTap(documentId)
                        // Release the PDF page bitmap cache before the pop
                        // animation runs, not after: otherwise it competes
                        // with Coil for memory during the exact window the
                        // list needs to redecode its row thumbnails, which
                        // shows up as a blank thumbnail flash on return.
                        pdfViewerViewModel.onBackgroundedOrLocked()
                        onNavigateBack()
                    }

                is DocumentDetailEvent.ShareDocument ->
                    try {
                        isPreparingShare = true
                        handleShare(context, event.uiModel, viewModel, shareManager, awaitPrepared = true)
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
                    Unit

                is DocumentDetailEvent.PostScanReviewSaved ->
                    onNavigateToDocuments()

                is DocumentDetailEvent.PostScanReviewDiscarded ->
                    onNavigateToDocuments()

                is DocumentDetailEvent.FolderCreated -> Unit
                is DocumentDetailEvent.ReminderSaved -> snackbarHostState.showSnackbar(
                    context.getString(
                        if (event.notificationsEnabled) {
                            R.string.reminder_saved
                        } else {
                            R.string.reminder_saved_notifications_off
                        }
                    )
                )
            }
        }
    }

    DocumentDetailScreen(
        documentId = documentId,
        uiState = uiState,
        pdfViewerState = pdfViewerState,
        thumbnailHandoff = thumbnailHandoff,
        folders = folders,
        isPreparingShare = isPreparingShare,
        snackbarHostState = snackbarHostState,
        openReminderSheet = openReminderSheet,
        onOpenReminderSheetConsumed = { onOpenReminderSheetConsumed(documentId) },
        startSigning = startSigning,
        onStartSigningConsumed = { onStartSigningConsumed(documentId) },
        detailChromeVisible = detailChromeVisible,
        onVisiblePageChanged = pdfViewerViewModel::onVisiblePageChanged,
        onRequestPageScroll = pdfViewerViewModel::requestPageScroll,
        onPageNeedsRender = pdfViewerViewModel::onPageNeedsRender,
        onRetryPage = pdfViewerViewModel::retryPage,
        onPdfFirstPageRendered = {
            DebugTimelineLogger.mark("detail.pdf_first_page_rendered", "documentId" to documentId)
            viewModel.onPdfPageZeroShown(documentId)
            onPdfFirstPageRendered(documentId)
        },
        onPdfFirstPageStateReady = { viewModel.onPdfPageZeroStateReady(documentId) },
        onDetailSuccessComposed = { viewModel.onDetailSuccessComposed(documentId) },
        onPreviewPanelFirstDraw = { artifact -> viewModel.onPreviewPanelFirstDraw(documentId, artifact) },
        onOpeningControlPanelFirstDraw = { viewModel.onOpeningControlPanelFirstDraw(documentId) },
        onControlPanelFirstDraw = { viewModel.onControlPanelFirstDraw(documentId) },
        onNavigateBack = onNavigateBack,
        onShellPlaced = { viewModel.onShellPlaced(documentId) },
        onShellFirstDraw = {
            hasStableShellDrawn = true
            viewModel.onShellFirstDraw(documentId)
        },
        onPreviewArtifactShown = { artifact ->
            viewModel.onPreviewArtifactShown(
                documentId,
                artifact
            )
        },
        onSharePress = {
            val document = (uiState as? DocumentDetailUiState.Success)?.document ?: return@DocumentDetailScreen
            routeScope.launch {
                shareManager.prepareShare(document.toDomainForShare().toShareableDocument())
            }
        },
        onSignedCopySaved = onSignedCopySaved,
        onNavigateToSigningCapacityPaywall = { onNavigateToPaywall(PaywallSource.DOCUMENT_LIMIT) },
        onAction = viewModel::onAction
    )
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun DocumentDetailOpeningShell(
    thumbnailHandoff: DocumentThumbnailHandoff?,
    detailChromeVisible: Boolean,
    onShellPlaced: () -> Unit,
    onShellFirstDraw: () -> Unit,
    onPreviewArtifactShown: (String) -> Unit,
    onOpeningControlPanelFirstDraw: () -> Unit,
    onNavigateBack: () -> Unit
) {
    val palette = postScanPalette()
    val openingThumbnailUri = thumbnailHandoff?.thumbnailUri
    val detailChromeAlpha by animateFloatAsState(
        targetValue = if (detailChromeVisible) 1f else 0f,
        animationSpec = tween(DetailChromeFadeMillis),
        label = "detailOpeningChromeVisibility"
    )
    Scaffold(
        modifier = Modifier.documentWorkspaceTelemetry(
            onPlaced = onShellPlaced,
            onFirstDraw = {
                onShellFirstDraw()
                onPreviewArtifactShown(
                    if (openingThumbnailUri != null) "thumbnail" else "placeholder"
                )
            }
        ),
        containerColor = palette.bg,
        topBar = {
            CenterAlignedTopAppBar(
                modifier = Modifier.alpha(detailChromeAlpha),
                title = {
                    Text(
                        text = stringResource(R.string.detail_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleSmall
                    )
                },
                navigationIcon = {
                    IconButton(
                        enabled = detailChromeVisible,
                        onClick = onNavigateBack
                    ) {
                        Icon(
                            BeamIcons.Back,
                            contentDescription = stringResource(R.string.cd_back_button)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.bg,
                    navigationIconContentColor = palette.text,
                    actionIconContentColor = palette.text
                )
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        DetailOpeningContent(
            thumbnailUri = openingThumbnailUri,
            detailChromeAlpha = detailChromeAlpha,
            onOpeningControlPanelFirstDraw = onOpeningControlPanelFirstDraw,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        )
    }
}

private fun previewArtifactName(state: PdfViewerUiState): String =
    when {
        state.slots[FIRST_PAGE_INDEX] is PdfViewerPageSlot.Ready -> "pdf_page"
        state.thumbnailUri != null -> "thumbnail"
        state.viewerError != null -> "error"
        else -> "placeholder"
    }

/**
 * One always-composed Back owner for Detail. It deliberately keeps the
 * draggable offset untouched: predictive progress is only a render-layer
 * translation owned by [DocumentViewerState].
 */
@Composable
private fun DocumentDetailPredictiveBackHandler(
    enabled: Boolean,
    viewerState: DocumentViewerState,
    onNavigateBack: () -> Unit
) {
    PredictiveBackHandler(enabled = enabled) { progressEvents ->
        val startedPosition = viewerState.panelPosition
        var completed = false
        viewerState.beginPredictiveBack()
        try {
            progressEvents.collect { event ->
                viewerState.updatePredictiveBack(event.progress)
            }
            completed = true
            if (startedPosition == OcrPanelPosition.Collapsed) {
                viewerState.cancelPredictiveBack()
                traceViewerSection("DocumentDetail.Exit") {
                    onNavigateBack()
                }
            } else {
                viewerState.commitPredictiveBackPanelDismissal()
            }
        } finally {
            if (!completed) {
                viewerState.cancelPredictiveBack()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentDetailScreen(
    documentId: Long,
    uiState: DocumentDetailUiState,
    pdfViewerState: PdfViewerUiState,
    thumbnailHandoff: DocumentThumbnailHandoff? = null,
    folders: List<FolderItem>,
    isPreparingShare: Boolean,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    openReminderSheet: Boolean = false,
    onOpenReminderSheetConsumed: () -> Unit = {},
    startSigning: Boolean = false,
    onStartSigningConsumed: () -> Unit = {},
    detailChromeVisible: Boolean = true,
    onVisiblePageChanged: (Int, Int) -> Unit,
    onRequestPageScroll: (Int) -> Unit = {},
    onPageNeedsRender: (Int, Int) -> Unit,
    onRetryPage: (Int, Int) -> Unit,
    onPdfFirstPageRendered: () -> Unit = {},
    onPdfFirstPageStateReady: () -> Unit = {},
    onDetailSuccessComposed: () -> Unit = {},
    onPreviewPanelFirstDraw: (String) -> Unit = {},
    onOpeningControlPanelFirstDraw: () -> Unit = {},
    onControlPanelFirstDraw: () -> Unit = {},
    onShellPlaced: () -> Unit = {},
    onShellFirstDraw: () -> Unit = {},
    onPreviewArtifactShown: (String) -> Unit = {},
    onSharePress: () -> Unit,
    onNavigateBack: () -> Unit,
    // Terminal signing success. The host passes the new copy's id and whether signing was
    // armed from post-scan; the app layer routes (home vs. swap-to-copy) and confirms it.
    onSignedCopySaved: (newDocumentId: Long, cameFromPostScan: Boolean) -> Unit = { _, _ -> },
    onNavigateToSigningCapacityPaywall: () -> Unit = {},
    onAction: (DocumentDetailAction) -> Unit
) {
    var showDeleteDialog by remember { mutableStateOf(false) }
    // Signing lives in its own feature and is reached only through this contract, so
    // the document feature never depends on the signatures feature. Null means the
    // composition root did not install signing — the Sign affordance then stays off.
    val signingUi = LocalInPlaceSigningUi.current
    // Signing happens in place on this screen (no separate destination): tapping
    // Sign flips this on and overlays the interactive signature onto the same shared
    // PDF viewer (no second pager / re-render), swapping only the bottom action slot.
    var signingMode by remember(documentId) { mutableStateOf(false) }
    // Which intent armed the current signing session. Post-scan "Save & sign" lands here
    // with signing armed and should return the user to the documents list on success;
    // in-detail signing swaps the viewer to the signed copy instead. The signing feature
    // is ignorant of this — the host decides the destination in [onSignedCopySaved].
    var signingCameFromPostScan by remember(documentId) { mutableStateOf(false) }
    // Source picker (draw/saved/gallery/photo) for signing. Two-close rule: dismissing
    // it while no signature is placed exits signing entirely (no dead-end); once a
    // signature exists, dismissing just returns to placement. Auto-opens on entry.
    var showSignatureSources by remember(documentId) { mutableStateOf(false) }
    var showReminderSheet by remember { mutableStateOf(false) }
    var reminderToDelete by remember { mutableStateOf<DocumentDetailReminderUiModel?>(null) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showOverflowSheet by remember { mutableStateOf(false) }
    var showMoveFolderDialog by remember { mutableStateOf(false) }
    var showDocumentTypeDialog by remember { mutableStateOf(false) }
    var showForgetCorrectionMemoryDialog by remember { mutableStateOf(false) }
    var showDocumentInfoSheet by remember { mutableStateOf(false) }
    var showSmartEditSheet by remember { mutableStateOf(false) }
    var firstPageContentSettledReported by remember(documentId) { mutableStateOf(false) }
    val successState = uiState as? DocumentDetailUiState.Success
    val doc = successState?.document
    val currentOcrText = doc?.extractedText?.takeIf { it.isNotBlank() }
    var retainedOcrText by remember(doc?.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(doc?.id, currentOcrText) {
        if (currentOcrText != null) {
            retainedOcrText = currentOcrText
        }
    }
    val ocrText = currentOcrText ?: retainedOcrText
    val overflowSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val signatureSourceSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val textCopiedMessage = stringResource(R.string.ocr_text_copied)
    val palette = postScanPalette()
    val previewPdfState = doc?.let { document ->
        pdfViewerState.withDetailMetadataFallback(document)
    } ?: pdfViewerState
    val previewPdfStateWithHandoff = remember(previewPdfState, thumbnailHandoff?.thumbnailUri) {
        thumbnailHandoff
            ?.thumbnailUri
            ?.let { previewPdfState.copy(thumbnailUri = it) }
            ?: previewPdfState
    }
    val detailChromeAlpha by animateFloatAsState(
        targetValue = if (detailChromeVisible) 1f else 0f,
        animationSpec = tween(DetailChromeFadeMillis),
        label = "detailChromeVisibility"
    )

    LaunchedEffect(openReminderSheet, doc?.id) {
        if (openReminderSheet && doc != null) {
            showReminderSheet = true
            onOpenReminderSheetConsumed()
        }
    }
    SideEffect {
        if (doc != null) {
            onDetailSuccessComposed()
        }
    }
    LaunchedEffect(previewPdfStateWithHandoff.slots[FIRST_PAGE_INDEX]) {
        if (previewPdfStateWithHandoff.slots[FIRST_PAGE_INDEX] is PdfViewerPageSlot.Ready) {
            onPdfFirstPageStateReady()
        }
    }

    val viewerState = rememberDocumentViewerState()
    // Post-scan "Sign now" saves the document and lands here with signing armed, so
    // the app has one signing surface instead of a second screen after the save form.
    // Consume the request even when signing is not installed, otherwise it would
    // survive and fire on some later visit to this document.
    LaunchedEffect(startSigning, doc?.id) {
        if (!startSigning || doc == null) return@LaunchedEffect
        if (signingUi != null) {
            viewerState.collapseOcr()
            signingCameFromPostScan = true
            signingMode = true
        }
        onStartSigningConsumed()
    }
    val ocrActionFocusRequester = remember { FocusRequester() }
    val ocrBodyNestedScrollConnection = remember(viewerState) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                val consumedY = viewerState.dispatchPanelDragDelta(available.y)
                return if (consumedY == 0f) {
                    Offset.Zero
                } else {
                    Offset(x = 0f, y = consumedY)
                }
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val consumedY = viewerState.settlePanelWithVelocity(available.y)
                return if (consumedY == 0f) {
                    Velocity.Zero
                } else {
                    Velocity(x = 0f, y = consumedY)
                }
            }
        }
    }
    val detailBackHandlerEnabled = !showDeleteDialog &&
        !showReminderSheet &&
        reminderToDelete == null &&
        !showRenameDialog &&
        !showOverflowSheet &&
        !showMoveFolderDialog &&
        !showDocumentTypeDialog &&
        !showForgetCorrectionMemoryDialog &&
        !showDocumentInfoSheet &&
        !showSmartEditSheet &&
        !signingMode

    // While signing in place, hardware/predictive back exits signing mode and
    // returns to the normal detail view — not out of the document.
    BackHandler(enabled = signingMode) { signingMode = false }

    // Leaving signing mode always closes the source picker. Whether it *opens* is
    // decided where the session is hosted, once the session has loaded — opening it
    // here would flash it over a session that already carries a saved signature.
    LaunchedEffect(signingMode) { if (!signingMode) showSignatureSources = false }

    DocumentDetailPredictiveBackHandler(
        enabled = detailBackHandlerEnabled,
        viewerState = viewerState,
        onNavigateBack = onNavigateBack
    )

    Scaffold(
        modifier = Modifier.documentWorkspaceTelemetry(
            onPlaced = onShellPlaced,
            onFirstDraw = {
                onShellFirstDraw()
                onPreviewArtifactShown(
                    previewArtifactName(previewPdfStateWithHandoff)
                )
            }
        ),
        containerColor = palette.bg,
        topBar = {
            CenterAlignedTopAppBar(
                modifier = Modifier
                    .alpha(detailChromeAlpha)
                    .then(
                        if (detailChromeVisible) {
                            Modifier.semantics {
                                isTraversalGroup = true
                                traversalIndex = DetailTopBarTraversalIndex
                            }
                        } else {
                            Modifier.clearAndSetSemantics { }
                        }
                    ),
                title = {
                    Text(
                        text = doc?.displayName ?: stringResource(R.string.detail_title),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleSmall
                    )
                },
                navigationIcon = {
                    IconButton(
                        enabled = detailChromeVisible,
                        onClick = {
                            if (signingMode) {
                                signingMode = false
                            } else {
                                when (viewerState.handleBack()) {
                                    DocumentViewerBackResult.OcrCollapsed -> Unit
                                    DocumentViewerBackResult.NavigateUp -> onAction(DocumentDetailAction.BackClick)
                                }
                            }
                        }
                    ) {
                        Icon(
                            BeamIcons.Back,
                            contentDescription = stringResource(R.string.cd_back_button)
                        )
                    }
                },
                actions = {
                    if (doc != null) {
                        IconButton(
                            enabled = detailChromeVisible,
                            onClick = { showOverflowSheet = true }
                        ) {
                            Icon(
                                BeamIcons.MoreVertical,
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
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (val state = uiState) {
                is DocumentDetailUiState.Loading -> DetailOpeningContent(
                    thumbnailUri = thumbnailHandoff?.thumbnailUri,
                    detailChromeAlpha = detailChromeAlpha,
                    onOpeningControlPanelFirstDraw = onOpeningControlPanelFirstDraw,
                    modifier = Modifier.fillMaxSize()
                )
                is DocumentDetailUiState.FileNotFound -> DetailFileNotFoundContent(
                    onDeleteOrphan = { onAction(DocumentDetailAction.DeleteOrphanClick) },
                    onBack = { onAction(DocumentDetailAction.BackClick) }
                )
                is DocumentDetailUiState.Error -> DetailErrorContent(message = state.message)
                is DocumentDetailUiState.Success -> {
                    // In-place signing (1A): overlay the interactive signature onto the
                    // SAME shared viewer rather than mounting a second pager. The session
                    // owns the ViewModel/events/launchers/dialogs; here we only inject the
                    // overlay, swap the bottom slot, and drive the source sheet.
                    val signingSession: InPlaceSigningSession? = if (signingMode && signingUi != null) {
                        signingUi.rememberSession(
                            documentId = state.document.id,
                            currentPageIndex = previewPdfStateWithHandoff.visiblePage,
                            snackbarHostState = snackbarHostState,
                            onExit = { signingMode = false },
                            onSignedCopySaved = { newId ->
                                onSignedCopySaved(newId, signingCameFromPostScan)
                            },
                            onNavigateToCapacityPaywall = onNavigateToSigningCapacityPaywall
                        )
                    } else {
                        null
                    }
                    // The source sheet exists to pick ink, so it opens only when the session
                    // has none. A saved default signature is already loaded by the session,
                    // which means signing opens straight into placement and the sheet waits
                    // for the floating "change signature" affordance.
                    //
                    // Gated on the load resolving: on the loading frame hasSignature is still
                    // false, so deciding then flashes the sheet open and shut again the moment
                    // the default arrives — the user never gets to use it.
                    LaunchedEffect(signingSession?.isLoading, signingSession?.hasSignature) {
                        val session = signingSession ?: return@LaunchedEffect
                        if (session.isLoading) return@LaunchedEffect
                        showSignatureSources = !session.hasSignature
                    }
                    // Keep the signing VM's page synced to the viewer's authoritative visible
                    // page (drives which page gets edited/saved). Effect-based rather than via
                    // the onVisiblePageChanged callback so it stays reliable on manual swipes.
                    LaunchedEffect(signingSession, previewPdfStateWithHandoff.visiblePage) {
                        signingSession?.onPageChanged(previewPdfStateWithHandoff.visiblePage)
                    }

                    DocumentViewer(
                        state = DocumentViewerUiState(panelPosition = viewerState.panelPosition),
                        viewerState = viewerState,
                        ocrActionFocusRequester = ocrActionFocusRequester,
                        collapsedPanelBottomInset = DetailCollapsedOcrBottomInset,
                        ocrPanel = { _, _, dragHandleModifier ->
                            DetailOcrBottomPanel(
                                document = state.document,
                                text = ocrText,
                                dragHandleModifier = dragHandleModifier,
                                bodyNestedScrollConnection = ocrBodyNestedScrollConnection,
                                onCopyAll = { text ->
                                    clipboardManager.setText(AnnotatedString(text))
                                    Toast.makeText(context, textCopiedMessage, Toast.LENGTH_SHORT).show()
                                },
                                onShareText = { text -> sharePlainText(context, text) },
                                onRetryOcr = { onAction(DocumentDetailAction.RetryOcr) }
                            )
                        }
                    ) { isOcrPanelOpen ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .navigationBarsPadding()
                        ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(horizontal = BeamUi.space20)
                            ) {
                                DetailPreviewPanel(
                                    document = state.document,
                                    previewPdfState = previewPdfStateWithHandoff,
                                    onVisiblePageChanged = onVisiblePageChanged,
                                    onPageNeedsRender = onPageNeedsRender,
                                    onRetryPage = onRetryPage,
                                    onFirstPageContentSettled = {
                                        if (!firstPageContentSettledReported) {
                                            firstPageContentSettledReported = true
                                            onPdfFirstPageRendered()
                                        }
                                    },
                                    onFirstDraw = {
                                        onPreviewPanelFirstDraw(previewArtifactName(previewPdfStateWithHandoff))
                                    },
                                    chromeAlpha = detailChromeAlpha,
                                    zoomEnabled = !signingMode,
                                    pageOverlay = { pageIndex ->
                                        val ui = signingUi
                                        val session = signingSession
                                        // Show the signature on the page the viewer is actually
                                        // showing (authoritative), following manual swipes. Its
                                        // placement is that page's own (or the per-page default).
                                        if (ui != null && session != null && session.hasSignature &&
                                            pageIndex == previewPdfStateWithHandoff.visiblePage
                                        ) {
                                            ui.PageOverlay(session = session, pageIndex = pageIndex)
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .then(
                                            if (isOcrPanelOpen && !signingMode) {
                                                Modifier
                                                    .pointerInput(Unit) {
                                                        awaitPointerEventScope {
                                                            while (true) {
                                                                val event = awaitPointerEvent()
                                                                event.changes.forEach { it.consume() }
                                                            }
                                                        }
                                                    }
                                                    .clearAndSetSemantics { }
                                            } else {
                                                Modifier
                                            }
                                        )
                                )

                                if (signingSession != null) {
                                    // Re-open the source sheet to change/add a signature —
                                    // never resizes the document.
                                    BeamPageOverlaySurface(
                                        onClick = { showSignatureSources = true },
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(BeamUi.space8),
                                        contentPadding = PaddingValues(BeamUi.space8)
                                    ) {
                                        Icon(
                                            BeamIcons.Signature,
                                            contentDescription = stringResource(R.string.add_signature_prompt),
                                            modifier = Modifier.size(BeamUi.iconSm)
                                        )
                                    }
                                    // Move/resize controls are now tethered to the signature
                                    // inside SignatureOverlay (WCAG 2.5.7 non-drag alternative),
                                    // so no screen-docked bar here.

                                    // "Sign where you are" (v2.3): for multi-page docs, a discreet
                                    // non-blocking hint to jump to the last page (contracts). Tapping
                                    // scrolls there; it naturally disappears once on the last page.
                                    // Anchored to the viewport bottom, not per page: routing it
                                    // through pageOverlay would render it against the page cell and
                                    // could briefly double during a swipe. It sits at BottomCenter
                                    // so it can never collide with the TopEnd page indicator.
                                    val lastPageIndex = previewPdfStateWithHandoff.pageCount - 1
                                    DetailGoToLastPageHint(
                                        visible = previewPdfStateWithHandoff.pageCount > 1 &&
                                            previewPdfStateWithHandoff.visiblePage < lastPageIndex,
                                        onClick = { onRequestPageScroll(lastPageIndex) },
                                        modifier = Modifier.align(Alignment.BottomCenter)
                                    )
                                }
                            }
                            if (signingUi != null && signingSession != null) {
                                // Bottom slot swapped for signing: reserve the same height as
                                // the OCR dock + rail so the shared viewer above never resizes.
                                signingUi.ActionBar(
                                    session = signingSession,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = BeamUi.space20)
                                        .heightIn(
                                            min = detailSigningBottomChromeHeight(
                                                LocalDensity.current.fontScale
                                            )
                                        )
                                )
                            } else {
                                DetailCollapsedOcrDock(
                                    document = state.document,
                                    interactive = viewerState.isCollapsedDockInteractive,
                                    focusRequester = ocrActionFocusRequester,
                                    onClick = { viewerState.onEvent(DocumentViewerEvent.ShowOcr) }
                                )
                                DetailDocumentControlPanel(
                                    document = state.document,
                                    isPreparingShare = isPreparingShare,
                                    enabled = detailChromeVisible && !isOcrPanelOpen,
                                    onSharePress = onSharePress,
                                    onShare = { onAction(DocumentDetailAction.ShareClick) },
                                    onSign = {
                                        if (signingUi != null) {
                                            viewerState.collapseOcr()
                                            // In-detail signing returns to the signed copy, not home.
                                            signingCameFromPostScan = false
                                            signingMode = true
                                        }
                                    },
                                    onReminder = { showReminderSheet = true },
                                    onMore = { showOverflowSheet = true },
                                    onApplySmartName = { name ->
                                        onAction(DocumentDetailAction.ApplySmartName(name))
                                    },
                                    onApplySmartFolder = { folderName ->
                                        onAction(DocumentDetailAction.ApplySmartFolder(folderName))
                                    },
                                    onReviewSmartSuggestion = { showSmartEditSheet = true },
                                    modifier = Modifier
                                        .documentWorkspaceTelemetry(
                                            onPlaced = {},
                                            onFirstDraw = onControlPanelFirstDraw
                                        )
                                        .alpha(detailChromeAlpha)
                                        .then(
                                            if (!detailChromeVisible || isOcrPanelOpen) {
                                                Modifier.clearAndSetSemantics { }
                                            } else {
                                                Modifier
                                            }
                                        )
                                )
                            }
                        }
                    }

                        if (signingUi != null && signingSession != null && showSignatureSources) {
                            ModalBottomSheet(
                                onDismissRequest = {
                                    // Two-close rule: no signature yet → leave signing entirely
                                    // (no dead-end); signature placed → just close the sheet.
                                    if (signingSession.hasSignature) {
                                        showSignatureSources = false
                                    } else {
                                        signingMode = false
                                    }
                                },
                                sheetState = signatureSourceSheetState,
                                dragHandle = { BeamBottomSheetDragHandle() },
                                shape = RoundedCornerShape(
                                    topStart = BeamUi.sheetTopRadius,
                                    topEnd = BeamUi.sheetTopRadius
                                ),
                                containerColor = BeamColors.current.surfaceHigh,
                                contentColor = BeamColors.current.text
                            ) {
                                signingUi.SourceSheetContent(
                                    session = signingSession,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = BeamUi.space20)
                                        .navigationBarsPadding()
                                        .padding(bottom = BeamUi.space16)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showOverflowSheet && successState != null) {
        val sheetDocument = successState.document
        ModalBottomSheet(
            onDismissRequest = { showOverflowSheet = false },
            sheetState = overflowSheetState,
            dragHandle = { BeamBottomSheetDragHandle() },
            shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius),
            containerColor = BeamColors.current.surfaceHigh,
            contentColor = BeamColors.current.text
        ) {
            DetailOverflowSheetContent(
                document = sheetDocument,
                onMoveToFolder = {
                    showOverflowSheet = false
                    showMoveFolderDialog = true
                },
                onDocumentInfo = {
                    showOverflowSheet = false
                    showDocumentInfoSheet = true
                },
                onChangeDocumentType = {
                    showOverflowSheet = false
                    showDocumentTypeDialog = true
                },
                onForgetCorrectionMemory = {
                    showOverflowSheet = false
                    showForgetCorrectionMemoryDialog = true
                },
                onRename = {
                    showOverflowSheet = false
                    showRenameDialog = true
                },
                onOpenExternally = {
                    showOverflowSheet = false
                    onAction(DocumentDetailAction.OpenPdfClick)
                },
                onPrint = {
                    showOverflowSheet = false
                    onAction(DocumentDetailAction.PrintClick)
                },
                onToggleFavorite = {
                    showOverflowSheet = false
                    onAction(DocumentDetailAction.ToggleFavorite(!sheetDocument.isFavorite))
                },
                onDelete = {
                    showOverflowSheet = false
                    showDeleteDialog = true
                }
            )
        }
    }

    if (showMoveFolderDialog && doc != null) {
        MoveToFolderDialog(
            folders = folders,
            selectedFolderId = doc.folderId,
            showSelectedFolderCheck = true,
            onMove = { folderId ->
                onAction(DocumentDetailAction.MoveToFolder(folderId))
                showMoveFolderDialog = false
            },
            onCreateAndMove = { name ->
                onAction(DocumentDetailAction.CreateAndMoveToFolder(name))
                showMoveFolderDialog = false
            },
            onDismiss = { showMoveFolderDialog = false }
        )
    }

    if (showDocumentTypeDialog && doc != null) {
        DocumentTypePickerDialog(
            selectedType = doc.currentDocumentType(),
            onTypeSelected = { type ->
                onAction(DocumentDetailAction.ChangeDocumentType(type))
                showDocumentTypeDialog = false
            },
            onDismiss = { showDocumentTypeDialog = false }
        )
    }

    if (showForgetCorrectionMemoryDialog && doc != null) {
        BeamDestructiveConfirmDialog(
            title = stringResource(R.string.correction_memory_forget_issuer_title),
            message = stringResource(R.string.correction_memory_forget_issuer_body),
            confirmLabel = stringResource(R.string.correction_memory_forget_issuer_confirm),
            onConfirm = {
                onAction(DocumentDetailAction.ForgetCorrectionMemoryForIssuer)
                showForgetCorrectionMemoryDialog = false
            },
            onDismiss = { showForgetCorrectionMemoryDialog = false }
        )
    }

    if (showDocumentInfoSheet && doc != null) {
        DetailDocumentInfoSheet(
            document = doc,
            onDismiss = { showDocumentInfoSheet = false }
        )
    }

    if (showDeleteDialog) {
        BeamDestructiveConfirmDialog(
            title = stringResource(R.string.delete_confirm_title),
            message = stringResource(R.string.delete_confirm_message),
            confirmLabel = stringResource(R.string.delete),
            onConfirm = {
                onAction(DocumentDetailAction.DeleteClick)
                showDeleteDialog = false
            },
            onDismiss = { showDeleteDialog = false }
        )
    }

    if (showReminderSheet && doc != null) {
        AddOrEditReminderSheet(
            document = doc,
            onDismiss = { showReminderSheet = false },
            onDelete = { reminder ->
                reminderToDelete = reminder
                showReminderSheet = false
            },
            onSave = { reminderId, dueDate, reminderOption, source ->
                onAction(
                    DocumentDetailAction.AddDocumentReminder(
                        existingReminderId = reminderId,
                        title = doc.displayName,
                        dueDate = dueDate,
                        reminderOption = reminderOption,
                        source = source,
                        notificationsEnabled = reminderOption == DocumentReminderOption.NONE ||
                            android.os.Build.VERSION.SDK_INT < 33 ||
                            androidx.core.content.ContextCompat.checkSelfPermission(
                                context,
                                android.Manifest.permission.POST_NOTIFICATIONS
                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    )
                )
                showReminderSheet = false
            }
        )
    }

    reminderToDelete?.let { reminder ->
        BeamDestructiveConfirmDialog(
            title = stringResource(R.string.reminder_delete_title),
            message = stringResource(
                R.string.reminder_delete_body,
                doc?.displayName ?: reminder.formattedDueDate
            ),
            confirmLabel = stringResource(R.string.reminder_delete),
            onConfirm = {
                onAction(DocumentDetailAction.DeleteDocumentReminder(reminder.reminderId))
                reminderToDelete = null
            },
            onDismiss = { reminderToDelete = null }
        )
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

    if (showSmartEditSheet && doc != null) {
        val proposedFolderName = doc.preferredFolderName
            ?: folderSuggestionName(
                FolderSuggestionPolicy.computeFolderSuggestion(
                    categoryKey = doc.category,
                    confidence = FolderSuggestionConfidence.fromAnalysisConfidence(doc.analysisConfidence)
                )
            )
        SmartSuggestionEditSheet(
            document = doc,
            folders = folders,
            proposedFolderName = proposedFolderName,
            onApply = { name, category, folderName ->
                onAction(
                    DocumentDetailAction.ApplySmartEditedSuggestion(
                        name = name,
                        category = category,
                        folderName = folderName,
                        visibleProposedFolderName = proposedFolderName
                    )
                )
                showSmartEditSheet = false
            },
            onIgnore = {
                onAction(DocumentDetailAction.IgnoreSmartSuggestion(proposedFolderName))
                showSmartEditSheet = false
            },
            onDismiss = { showSmartEditSheet = false }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddOrEditReminderSheet(
    document: DocumentDetailUiModel,
    onDismiss: () -> Unit,
    onDelete: (DocumentDetailReminderUiModel) -> Unit,
    onSave: (String?, String, DocumentReminderOption, DocumentReminderSource) -> Unit
) {
    val existingReminder = document.reminder
    val today = remember { LocalDate.now() }
    var dueDate by remember(existingReminder?.dueDateIso) {
        mutableStateOf(reminderInitialDueDate(existingReminder?.dueDateIso, today))
    }
    var reminderOption by remember(existingReminder?.reminderOption) {
        mutableStateOf(existingReminder?.reminderOption ?: DocumentReminderOption.ONE_DAY)
    }
    var showDatePicker by remember { mutableStateOf(false) }
    val formattedDueDate = remember(dueDate) { dueDate.formatLocalizedDate() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BeamBottomSheetDragHandle() },
        shape = RoundedCornerShape(topStart = BeamUi.sheetTopRadius, topEnd = BeamUi.sheetTopRadius),
        containerColor = BeamColors.current.surfaceHigh,
        contentColor = BeamColors.current.text
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = BeamUi.compactPadding, vertical = BeamUi.space8)
                .padding(bottom = BeamUi.bottomSheetBottomPadding),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Text(
                text = stringResource(R.string.reminder_sheet_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.reminder_sheet_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                onClick = { showDatePicker = true },
                color = BeamColors.current.surfaceMuted,
                shape = RoundedCornerShape(BeamRadius.md)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = BeamUi.minTouchTarget)
                        .padding(BeamUi.space12),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
                ) {
                    Icon(
                        imageVector = BeamIcons.Reminder,
                        contentDescription = null,
                        tint = BeamColors.current.primary
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                    ) {
                        Text(
                            text = stringResource(R.string.reminder_due_date_label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = BeamColors.current.text,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = formattedDueDate,
                            style = MaterialTheme.typography.bodySmall,
                            color = BeamColors.current.textSub
                        )
                    }
                }
            }
            Text(
                text = stringResource(R.string.reminder_offset_title),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                DocumentReminderOption.entries.forEach { option ->
                    ReminderOptionRow(
                        option = option,
                        selected = reminderOption == option,
                        onClick = { reminderOption = option }
                    )
                }
            }
            if (existingReminder != null) {
                TextButton(
                    onClick = { onDelete(existingReminder) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.reminder_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.cancel))
                }
                Button(
                    onClick = {
                        onSave(
                            existingReminder?.reminderId,
                            dueDate.toReminderIsoDate(),
                            reminderOption,
                            existingReminder?.source ?: DocumentReminderSource.MANUAL
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.reminder_save))
                }
            }
        }
    }

    if (showDatePicker) {
        ReminderDatePickerDialog(
            selectedDate = dueDate,
            minDate = today,
            onDismiss = { showDatePicker = false },
            onConfirm = { selectedDate ->
                dueDate = selectedDate
                showDatePicker = false
            }
        )
    }
}

private fun reminderInitialDueDate(initialDueDate: String?, today: LocalDate): LocalDate =
    initialDueDate
        ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ?.coerceAtLeast(today)
        ?: today

private fun DocumentDetailUiModel.currentDocumentType(): DocumentType? =
    analysisType
        ?.let { typeName -> DocumentType.entries.firstOrNull { it.name == typeName } }
        ?: category?.let { categoryKey ->
            DocumentType.entries.firstOrNull { it.categoryKey == categoryKey }
        }

private const val DetailChromeFadeMillis = 120
private val DetailBottomRailHeight = BeamUi.bottomNavShellHeight
private val DetailCollapsedOcrBottomInset =
    DetailBottomRailHeight + BeamUi.space12
private val DetailSmartChipMaxWidth = 176.dp

private const val DetailTopBarTraversalIndex = 0f
