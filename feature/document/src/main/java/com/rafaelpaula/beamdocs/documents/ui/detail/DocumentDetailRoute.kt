package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailEvent
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentThumbnailHandoff
import com.rafaelpaula.beamdocs.documents.ui.contract.handleOpen
import com.rafaelpaula.beamdocs.documents.ui.contract.handlePrint
import com.rafaelpaula.beamdocs.documents.ui.contract.handleShare
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.contract.rememberShareManager
import com.rafaelpaula.beamdocs.documents.ui.contract.toDomainForShare
import com.rafaelpaula.beamdocs.documents.ui.contract.toShareableDocument
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOpeningContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.documentWorkspaceTelemetry
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfPreviewRenderWidthPolicy
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerViewModel
import com.rafaelpaula.beamdocs.documents.ui.viewer.traceViewerSection
import com.rafaelpaula.beamdocs.paywall.PaywallSource
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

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

    viewModel.workspaceTelemetry.onRouteEntered(
        id = documentId,
        routeKey = routeTelemetryKey,
        enteredAtMillis = routeEnteredAtMillis
    )
    viewModel.workspaceTelemetry.onShellComposed(documentId, routeTelemetryKey)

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
        // pdfPath is the artifact path the data layer resolved, not the stored column value
        // (slice 4C-3). A Success state always carries one — isFileAvailable is false without
        // it, which routes to FileNotFound — so a null here means there is nothing to open.
        val previewPdfPath = previewDocument?.pdfPath
        if (previewDocument != null && previewPdfPath != null && canAttachPdfWorkspace && !hasOpenedPdfWorkspace) {
            hasOpenedPdfWorkspace = true
            // Detail already resolved the row (loadDocumentForPreview), so hand the
            // resolved fields straight to the viewer instead of re-reading the row
            // through documentResolver (F3, plan §5).
            pdfViewerViewModel.openResolvedDocument(
                documentId = previewDocument.id,
                pdfPath = previewPdfPath,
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
            onShellPlaced = { viewModel.workspaceTelemetry.onShellPlaced(documentId) },
            onShellFirstDraw = {
                hasStableShellDrawn = true
                viewModel.workspaceTelemetry.onShellFirstDraw(documentId)
            },
            onPreviewArtifactShown = { artifact -> viewModel.workspaceTelemetry.onPreviewArtifactShown(documentId, artifact) },
            onOpeningControlPanelFirstDraw = { viewModel.workspaceTelemetry.onOpeningControlPanelFirstDraw(documentId) },
            onNavigateBack = {
                viewModel.workspaceTelemetry.onDetailBackTap(documentId)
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
                        viewModel.workspaceTelemetry.onDetailBackTap(documentId)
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
            viewModel.workspaceTelemetry.onPdfPageZeroShown(documentId)
            onPdfFirstPageRendered(documentId)
        },
        onPdfFirstPageStateReady = { viewModel.workspaceTelemetry.onPdfPageZeroStateReady(documentId) },
        onDetailSuccessComposed = { viewModel.workspaceTelemetry.onDetailSuccessComposed(documentId) },
        onPreviewPanelFirstDraw = { artifact -> viewModel.workspaceTelemetry.onPreviewPanelFirstDraw(documentId, artifact) },
        onOpeningControlPanelFirstDraw = { viewModel.workspaceTelemetry.onOpeningControlPanelFirstDraw(documentId) },
        onControlPanelFirstDraw = { viewModel.workspaceTelemetry.onControlPanelFirstDraw(documentId) },
        onNavigateBack = onNavigateBack,
        onShellPlaced = { viewModel.workspaceTelemetry.onShellPlaced(documentId) },
        onShellFirstDraw = {
            hasStableShellDrawn = true
            viewModel.workspaceTelemetry.onShellFirstDraw(documentId)
        },
        onPreviewArtifactShown = { artifact ->
            viewModel.workspaceTelemetry.onPreviewArtifactShown(
                documentId,
                artifact
            )
        },
        onSharePress = {
            val document = (uiState as? DocumentDetailUiState.Success)?.document ?: return@DocumentDetailScreen
            routeScope.launch {
                document.toDomainForShare().toShareableDocument()?.let { shareManager.prepareShare(it) }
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
