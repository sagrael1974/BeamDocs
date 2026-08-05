package com.rafaelpaula.beamdocs.documents.ui.detail

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.print.PrintAttributes
import android.print.PrintManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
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
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.core.file.DisplayNameFormatter
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderError
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionError
import com.rafaelpaula.beamdocs.core.file.ShareManager
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomSheetDragHandle
import com.rafaelpaula.beamdocs.core.ui.components.BeamDestructiveConfirmDialog
import com.rafaelpaula.beamdocs.core.ui.components.BeamMenuRow
import com.rafaelpaula.beamdocs.core.ui.components.BeamPageOverlaySurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.model.toShareableDocument
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionConfidence
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionPolicy
import com.rafaelpaula.beamdocs.documents.ui.rememberShareManager
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DocumentTypePickerDialog
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailErrorContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailFileNotFoundContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailSmartSuggestionRow
import com.rafaelpaula.beamdocs.documents.ui.detail.components.OcrTextViewerSheetContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailRenameDialog
import com.rafaelpaula.beamdocs.documents.ui.detail.components.SmartSuggestionEditSheet
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.intelligence.AnalysisSummaryUi
import com.rafaelpaula.beamdocs.documents.ui.list.components.MoveToFolderDialog
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.smart.folderSuggestionName
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfWorkspacePageLayout
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfPreviewRenderWidthPolicy
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerUiState
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerPageSlot
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfWorkspaceContent
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerViewModel
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfWorkspacePageSizing
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentThumbnailHandoff
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewer
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewerBackResult
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewerEvent
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewerState
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentViewerUiState
import com.rafaelpaula.beamdocs.documents.ui.viewer.LocalDocumentSharedTransition
import com.rafaelpaula.beamdocs.documents.ui.viewer.documentSharedThumbnail
import com.rafaelpaula.beamdocs.documents.ui.viewer.OcrPanelPosition
import com.rafaelpaula.beamdocs.documents.ui.viewer.rememberDocumentViewerState
import com.rafaelpaula.beamdocs.documents.ui.viewer.traceViewerSection
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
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
    onNavigateToSignedDocument: (Long) -> Unit = {},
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
        onNavigateToSignedDocument = onNavigateToSignedDocument,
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

private fun Modifier.documentWorkspaceTelemetry(
    onPlaced: () -> Unit,
    onFirstDraw: () -> Unit
): Modifier {
    var firstDrawLogged = false
    return this
        .onPlaced { onPlaced() }
        .drawWithContent {
            drawContent()
            if (!firstDrawLogged) {
                firstDrawLogged = true
                onFirstDraw()
            }
        }
}

private fun previewArtifactName(state: PdfViewerUiState): String =
    when {
        state.slots[FIRST_PAGE_INDEX] is PdfViewerPageSlot.Ready -> "pdf_page"
        state.thumbnailUri != null -> "thumbnail"
        state.viewerError != null -> "error"
        else -> "placeholder"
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
    nameSource = nameSource,
    fileUri = fileUri,
    thumbnailUri = thumbnailUri,
    createdAt = 0L,
    pageCount = pageCount
)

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
    onNavigateToSignedDocument: (Long) -> Unit = {},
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
                            onOpenSignedDocument = onNavigateToSignedDocument,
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

/**
 * Signing-mode hint anchored to the viewport bottom. Own composable so the
 * scopeless [AnimatedVisibility] overload resolves — at the call site both a
 * ColumnScope and a BoxScope are in implicit scope.
 */
@Composable
private fun DetailGoToLastPageHint(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(BeamMotion.standard()) +
            slideInVertically(BeamMotion.standard()) { it },
        exit = fadeOut(BeamMotion.fast()) +
            slideOutVertically(BeamMotion.fast()) { it }
    ) {
        BeamPageOverlaySurface(
            onClick = onClick,
            modifier = Modifier
                .padding(bottom = BeamUi.space12)
                .defaultMinSize(minHeight = BeamUi.minTouchTarget)
        ) {
            Icon(
                BeamIcons.ChevronDown,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconSm)
            )
            Spacer(Modifier.width(BeamUi.space8))
            Text(
                text = stringResource(R.string.signature_go_to_last_page),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DetailPreviewPanel(
    document: DocumentDetailUiModel,
    previewPdfState: PdfViewerUiState,
    onVisiblePageChanged: (Int, Int) -> Unit,
    onPageNeedsRender: (Int, Int) -> Unit,
    onRetryPage: (Int, Int) -> Unit,
    onFirstPageContentSettled: () -> Unit,
    onFirstDraw: () -> Unit,
    chromeAlpha: Float,
    modifier: Modifier = Modifier,
    zoomEnabled: Boolean = true,
    pageOverlay: @Composable BoxScope.(pageIndex: Int) -> Unit = {}
) {
    val palette = BeamColors.current
    val minPreviewHeight = DetailPreviewPanelMinHeight
    val horizontalContentPadding = 0.dp
    val pageOuterPadding = BeamUi.space4
    val pageVerticalPadding = BeamUi.space8
    val pageInnerPadding = DetailPreviewPageInnerPadding
    val sharedTransition = LocalDocumentSharedTransition.current
    val sharedThumbnailKey = sharedTransition?.sourceKeyFor?.invoke(document.id)
    val sharedPageModifier: @Composable (Int) -> Modifier = { pageIndex ->
        if (pageIndex == 0 && sharedThumbnailKey != null &&
            sharedTransition.activeKey() == sharedThumbnailKey
        ) {
            with(sharedTransition.transitionScope) {
                documentSharedThumbnail(
                    modifier = Modifier,
                    key = sharedThumbnailKey,
                    animatedVisibilityScope = sharedTransition.visibilityScope,
                    enabled = true
                )
            }
        } else {
            Modifier
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .heightIn(min = minPreviewHeight),
            shape = RoundedCornerShape(BeamRadius.xl),
            color = if (palette.isDark) palette.surfaceRaised else palette.surface,
            contentColor = palette.text
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                when {
                    previewPdfState.viewerError != null -> DetailPreviewError(
                        message = stringResource(previewPdfState.viewerError.toDetailPreviewMessageRes())
                    )
                    previewPdfState.slots[FIRST_PAGE_INDEX] is PdfViewerPageSlot.Error -> DetailPreviewError(
                        message = stringResource(
                            (previewPdfState.slots[FIRST_PAGE_INDEX] as PdfViewerPageSlot.Error)
                                .error
                                .toDetailPreviewMessageRes()
                        )
                    )
                    else -> {
                        PdfWorkspaceContent(
                            uiState = previewPdfState,
                            onVisiblePageChanged = onVisiblePageChanged,
                            onPageNeedsRender = onPageNeedsRender,
                            pageLayout = PdfWorkspacePageLayout.Horizontal,
                            pageSizing = PdfWorkspacePageSizing.FitHeight,
                            backgroundColor = if (palette.isDark) palette.surfaceRaised else palette.surface,
                            horizontalContentPadding = PaddingValues(horizontal = horizontalContentPadding),
                            pageContentPadding = PaddingValues(
                                start = pageOuterPadding,
                                top = pageVerticalPadding,
                                end = pageOuterPadding,
                                bottom = pageVerticalPadding
                            ),
                            pageContentAlignment = Alignment.Center,
                            pageSpacing = BeamUi.space4,
                            pageInnerPadding = pageInnerPadding,
                            onRetryPage = onRetryPage,
                            zoomEnabled = zoomEnabled,
                            pageOverlay = pageOverlay,
                            showLoadingIndicator = false,
                            showEmptyPageSurface = false,
                            onPageContentSettled = { pageIndex ->
                                if (pageIndex == FIRST_PAGE_INDEX) {
                                    onFirstPageContentSettled()
                                }
                            },
                            sharedPageModifier = sharedPageModifier,
                            modifier = Modifier
                                .fillMaxSize()
                                .documentWorkspaceTelemetry(
                                    onPlaced = {},
                                    onFirstDraw = onFirstDraw
                                )
                        )
                        DetailPageIndicator(
                            visiblePage = previewPdfState.visiblePage,
                            pageCount = previewPdfState.pageCount,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .alpha(chromeAlpha)
                                .padding(top = BeamUi.space12, end = BeamUi.space12)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailPreviewError(
    message: String,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(BeamUi.space20),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(BeamRadius.lg),
            color = if (palette.isDark) palette.surface else palette.surfaceMuted,
            contentColor = palette.text,
            border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
        ) {
            Row(
                modifier = Modifier
                    .padding(horizontal = BeamUi.space16, vertical = BeamUi.space12)
                    .widthIn(max = DetailPreviewErrorMaxWidth),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = BeamIcons.PdfDocument,
                    contentDescription = null,
                    tint = palette.textSub,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.text,
                    textAlign = TextAlign.Start
                )
            }
        }
    }
}

private fun PdfViewerSessionError.toDetailPreviewMessageRes(): Int =
    when (this) {
        PdfViewerSessionError.SOURCE_UNAVAILABLE -> R.string.pdf_preview_error_missing
        PdfViewerSessionError.EMPTY_DOCUMENT -> R.string.pdf_preview_error_corrupted
        PdfViewerSessionError.OPEN_FAILED -> R.string.pdf_preview_error_open_failed
    }

private fun PdfViewerPageRenderError.toDetailPreviewMessageRes(): Int =
    when (this) {
        PdfViewerPageRenderError.PAGE_OUT_OF_RANGE,
        PdfViewerPageRenderError.RENDER_FAILED -> R.string.pdf_preview_error_corrupted
        PdfViewerPageRenderError.SESSION_CLOSED -> R.string.pdf_preview_error_open_failed
    }

@Composable
private fun DetailOpeningContent(
    thumbnailUri: String?,
    detailChromeAlpha: Float,
    onOpeningControlPanelFirstDraw: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space20)
                    .weight(1f)
                    .heightIn(min = DetailPreviewPanelMinHeight),
                shape = RoundedCornerShape(BeamRadius.xl),
                color = if (palette.isDark) palette.surfaceRaised else palette.surface,
                contentColor = palette.text
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            start = BeamUi.space4,
                            top = BeamUi.space8,
                            end = BeamUi.space4,
                            bottom = BeamUi.space8
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(DetailPdfPageAspectRatio),
                        shape = RoundedCornerShape(BeamRadius.md),
                        color = MaterialTheme.colorScheme.surface,
                        contentColor = palette.textSub,
                        tonalElevation = 1.dp
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(DetailPreviewPageInnerPadding),
                            contentAlignment = Alignment.Center
                        ) {
                            if (thumbnailUri != null) {
                                AsyncImage(
                                    model = thumbnailUri,
                                    contentDescription = stringResource(R.string.cd_document_thumbnail),
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(DetailCollapsedOcrDockSlotHeight))
            DetailOpeningControlPanelPlaceholder(
                modifier = Modifier
                    .documentWorkspaceTelemetry(
                        onPlaced = {},
                        onFirstDraw = onOpeningControlPanelFirstDraw
                    )
                    .alpha(detailChromeAlpha)
            )
        }
    }
}

@Composable
private fun DetailOpeningControlPanelPlaceholder(
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val shellHeight = detailBottomRailShellHeight(density.fontScale)
    val actionLabels = listOf(
        stringResource(R.string.post_scan_action_share),
        stringResource(R.string.sign_document_action_short),
        stringResource(R.string.post_scan_action_add_reminder),
        stringResource(R.string.post_scan_action_more)
    )
    val actionLabelStyle = MaterialTheme.typography.labelMedium
    val textMeasurer = rememberTextMeasurer()
    val actionLabelWidths = remember(actionLabels, density, actionLabelStyle) {
        actionLabels.map { label ->
            with(density) {
                textMeasurer.measure(
                    text = AnnotatedString(label),
                    style = actionLabelStyle,
                    maxLines = 1,
                    softWrap = false
                ).size.width.toDp() + BeamUi.space8
            }
        }
    }
    val shellShape = RoundedCornerShape(BeamUi.bottomNavShellRadius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = BeamUi.space16,
                top = BeamUi.space8,
                end = BeamUi.space16,
                bottom = BeamUi.space12
            )
            .clearAndSetSemantics { },
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = DetailBottomRailMaxWidth)
                .height(shellHeight)
                .shadow(BeamElevation.raised, shellShape, clip = false)
                .background(
                    if (palette.isDark) {
                        palette.bottomNavContainer.copy(alpha = 0.86f)
                    } else {
                        palette.bottomNavContainer
                    },
                    shellShape
                )
                .border(
                    width = BeamUi.borderHairline,
                    color = palette.bottomNavBorder.copy(alpha = if (palette.isDark) 0.56f else 0.86f),
                    shape = shellShape
                )
                .padding(horizontal = BeamUi.space6)
        ) {
            val showLabels = shouldShowDetailDockLabels(
                availableWidth = maxWidth,
                labelWidths = actionLabelWidths,
                fontScale = density.fontScale
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space6),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DetailRailAction(
                    icon = BeamIcons.Share,
                    label = actionLabels[0],
                    contentDescription = stringResource(R.string.cd_share_document),
                    showLabel = showLabels,
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.weight(1f)
                )
                DetailRailAction(
                    icon = BeamIcons.Signature,
                    label = actionLabels[1],
                    contentDescription = stringResource(R.string.sign_document_action),
                    showLabel = showLabels,
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.weight(1f)
                )
                DetailRailAction(
                    icon = BeamIcons.Reminder,
                    label = actionLabels[2],
                    contentDescription = actionLabels[2],
                    showLabel = showLabels,
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.weight(1f)
                )
                DetailRailAction(
                    icon = BeamIcons.MoreHorizontal,
                    label = actionLabels[3],
                    contentDescription = stringResource(R.string.post_scan_more_actions),
                    showLabel = showLabels,
                    onClick = {},
                    enabled = false,
                    modifier = Modifier.weight(1f)
                )
            }
        }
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

/**
 * The open/transitioning OCR sheet only. The collapsed dock is no longer part of
 * this overlay: it lives in the Detail layout as [DetailCollapsedOcrDock], which
 * keeps a single OCR hit target while the sheet slides.
 */
@Composable
private fun DetailOcrBottomPanel(
    document: DocumentDetailUiModel,
    text: String?,
    dragHandleModifier: Modifier,
    bodyNestedScrollConnection: NestedScrollConnection,
    onCopyAll: (String) -> Unit,
    onShareText: (String) -> Unit,
    onRetryOcr: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(DetailOcrDragAffordanceHeight)
                .then(dragHandleModifier),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .width(DetailOcrDragHandleWidth)
                    .height(DetailOcrDragHandleHeight),
                shape = RoundedCornerShape(BeamRadius.pill),
                color = palette.textMuted.copy(alpha = if (palette.isDark) 0.68f else 0.48f),
                contentColor = palette.textMuted
            ) {}
        }
        HorizontalDivider(
            thickness = BeamUi.borderHairline,
            color = palette.borderSoft.copy(alpha = if (palette.isDark) 0.74f else 0.84f)
        )
        OcrTextViewerSheetContent(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            title = stringResource(R.string.ocr_text_title),
            text = text,
            ocrStatus = document.ocrStatus,
            layoutJson = document.ocrLayoutJson,
            canRetryOcr = document.ocrStatus != OcrStatus.PENDING &&
                document.ocrStatus != OcrStatus.PROCESSING,
            copyLabel = stringResource(R.string.ocr_text_copy_all),
            shareLabel = stringResource(R.string.ocr_text_share_text),
            moreLabel = stringResource(R.string.ocr_text_more_actions),
            useMoreMenu = true,
            includeNavigationBarPadding = true,
            bodyNestedScrollConnection = bodyNestedScrollConnection,
            onCopyAll = onCopyAll,
            onShareText = onShareText,
            onRetryOcr = onRetryOcr
        )
    }
}

/**
 * Collapsed OCR dock in the Detail layout. It reserves a fixed slot between the
 * preview and the control panel and shows the OCR chip. The chip fades in and
 * only becomes clickable once [interactive] is true — i.e. the sheet has settled
 * at Collapsed — so it never competes with the sliding sheet's drag handle.
 */
@Composable
private fun DetailCollapsedOcrDock(
    document: DocumentDetailUiModel,
    interactive: Boolean,
    focusRequester: FocusRequester,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dockAlpha by animateFloatAsState(
        targetValue = if (interactive) 1f else 0f,
        label = "collapsedOcrDockAlpha"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(DetailCollapsedOcrDockSlotHeight),
        contentAlignment = Alignment.Center
    ) {
        DetailOcrActionChip(
            document = document,
            onClick = onClick,
            enabled = interactive,
            focusRequester = focusRequester,
            modifier = Modifier
                .widthIn(max = DetailOcrChipMaxWidth)
                .alpha(dockAlpha)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailDocumentInfoSheet(
    document: DocumentDetailUiModel,
    onDismiss: () -> Unit
) {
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
                text = stringResource(R.string.post_scan_action_document_info),
                style = MaterialTheme.typography.titleMedium,
                color = BeamColors.current.text,
                fontWeight = FontWeight.SemiBold
            )
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(BeamRadius.md),
                color = BeamColors.current.surfaceMuted,
                contentColor = BeamColors.current.text
            ) {
                Column(
                    modifier = Modifier.padding(BeamUi.space12),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
                ) {
                    DetailInfoRow(
                        label = stringResource(R.string.detail_created_at),
                        value = document.formattedDate
                    )
                    DetailInfoRow(
                        label = stringResource(R.string.detail_file_type),
                        value = stringResource(R.string.detail_file_type_pdf)
                    )
                    document.formattedFileSize?.let { fileSize ->
                        DetailInfoRow(
                            label = stringResource(R.string.detail_file_size),
                            value = fileSize
                        )
                    }
                    DetailInfoRow(
                        label = stringResource(R.string.sort_page_count),
                        value = pluralStringResource(
                            R.plurals.page_count,
                            document.pageCount,
                            document.pageCount
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailInfoRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(0.42f),
            style = MaterialTheme.typography.labelMedium,
            color = BeamColors.current.textMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            modifier = Modifier.weight(0.58f),
            style = MaterialTheme.typography.bodyMedium,
            color = BeamColors.current.text,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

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

@Composable
private fun ReminderOptionRow(
    option: DocumentReminderOption,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        color = if (selected) BeamColors.current.selectedSurface else BeamColors.current.surface,
        shape = RoundedCornerShape(BeamRadius.md)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.minTouchTarget)
                .padding(horizontal = BeamUi.space8, vertical = BeamUi.space4),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            RadioButton(
                selected = selected,
                onClick = onClick
            )
            Text(
                text = stringResource(option.labelRes()),
                style = MaterialTheme.typography.bodyMedium,
                color = BeamColors.current.text,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderDatePickerDialog(
    selectedDate: LocalDate,
    minDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    val minDateMillis = remember(minDate) { minDate.toUtcDatePickerMillis() }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = selectedDate.coerceAtLeast(minDate).toUtcDatePickerMillis(),
        selectableDates = remember(minDateMillis) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    utcTimeMillis >= minDateMillis
            }
        }
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val picked = datePickerState.selectedDateMillis
                        ?.toLocalDateFromUtcDatePickerMillis()
                        ?: selectedDate
                    onConfirm(picked)
                }
            ) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}

private fun reminderInitialDueDate(initialDueDate: String?, today: LocalDate): LocalDate =
    initialDueDate
        ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ?.coerceAtLeast(today)
        ?: today

private fun LocalDate.formatLocalizedDate(): String =
    format(DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM))

private fun LocalDate.toReminderIsoDate(): String =
    format(DateTimeFormatter.ISO_LOCAL_DATE)

private fun LocalDate.toUtcDatePickerMillis(): Long =
    atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()

private fun Long.toLocalDateFromUtcDatePickerMillis(): LocalDate =
    Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

private fun DocumentReminderOption.labelRes(): Int = when (this) {
    DocumentReminderOption.NONE -> R.string.reminder_option_none
    DocumentReminderOption.SAME_DAY -> R.string.reminder_option_same_day
    DocumentReminderOption.ONE_DAY -> R.string.reminder_option_one_day
    DocumentReminderOption.THREE_DAYS -> R.string.reminder_option_three_days
    DocumentReminderOption.SEVEN_DAYS -> R.string.reminder_option_seven_days
}

private fun DocumentDetailUiModel.currentDocumentType(): DocumentType? =
    analysisType
        ?.let { typeName -> DocumentType.entries.firstOrNull { it.name == typeName } }
        ?: category?.let { categoryKey ->
            DocumentType.entries.firstOrNull { it.categoryKey == categoryKey }
        }

@Composable
private fun DetailOcrActionChip(
    document: DocumentDetailUiModel,
    onClick: () -> Unit,
    enabled: Boolean,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val wordCount = document.extractedText.wordCountOrNull()
    val baseLabel = if (document.ocrStatus == OcrStatus.DONE) {
        stringResource(R.string.ocr_text_show)
    } else {
        stringResource(detailOcrPreviewCompactLabel(document.ocrStatus))
    }
    val chipLabel = if (document.ocrStatus == OcrStatus.DONE) {
        stringResource(R.string.ocr_text_chip_label)
    } else {
        stringResource(detailOcrPreviewCompactLabel(document.ocrStatus))
    }
    val fullLabel = if (document.ocrStatus == OcrStatus.DONE && wordCount != null) {
        baseLabel + " \u00B7 " + pluralStringResource(R.plurals.ocr_word_count, wordCount, wordCount)
    } else {
        baseLabel
    }
    val compactLabel = if (document.ocrStatus == OcrStatus.DONE && wordCount != null) {
        chipLabel +
            " \u00B7 " +
            pluralStringResource(R.plurals.ocr_word_count, wordCount, wordCount)
    } else {
        chipLabel
    }
    val iconColor = detailOcrPreviewColor(document.ocrStatus, palette)
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .height(DetailPreviewStatusChipHeight)
            .focusRequester(focusRequester)
            .semantics(mergeDescendants = true) {
                contentDescription = fullLabel
                role = Role.Button
            },
        shape = RoundedCornerShape(BeamRadius.pill),
        color = if (palette.isDark) palette.surfaceRaised else palette.surface,
        contentColor = palette.text,
        border = BorderStroke(
            BeamUi.borderThin,
            if (document.ocrStatus == OcrStatus.DONE) {
                palette.secondary.copy(alpha = if (palette.isDark) 0.32f else 0.42f)
            } else {
                palette.borderSoft
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space10, vertical = BeamUi.space4),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space6)
        ) {
            Icon(
                imageVector = BeamIcons.Ocr,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(BeamUi.iconSm)
            )
            Text(
                text = compactLabel,
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.labelMedium,
                color = palette.text,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = BeamIcons.ChevronUp,
                contentDescription = null,
                tint = palette.textSub,
                modifier = Modifier.size(BeamUi.iconSm)
            )
        }
    }
}

private fun String?.wordCountOrNull(): Int? =
    this
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?.split(Regex("\\s+"))
        ?.size

private fun detailOcrPreviewCompactLabel(status: OcrStatus): Int = when (status) {
    OcrStatus.DONE -> R.string.detail_meta_text_detected
    OcrStatus.PENDING,
    OcrStatus.PROCESSING -> R.string.detail_meta_ocr_running
    OcrStatus.FAILED -> R.string.detail_meta_ocr_failed
    OcrStatus.NO_TEXT,
    OcrStatus.NONE -> R.string.detail_meta_no_text
}

private fun detailOcrPreviewColor(status: OcrStatus, palette: BeamPalette): Color = when (status) {
    OcrStatus.DONE -> palette.secondary
    OcrStatus.PENDING,
    OcrStatus.PROCESSING -> palette.secondary
    OcrStatus.FAILED -> palette.danger
    OcrStatus.NO_TEXT,
    OcrStatus.NONE -> palette.textSub
}

@Composable
private fun DetailDocumentControlPanel(
    document: DocumentDetailUiModel,
    isPreparingShare: Boolean,
    enabled: Boolean,
    onSharePress: () -> Unit,
    onShare: () -> Unit,
    onSign: () -> Unit,
    onReminder: () -> Unit,
    onMore: () -> Unit,
    onApplySmartName: (String) -> Unit,
    onApplySmartFolder: (String) -> Unit,
    onReviewSmartSuggestion: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val categoryLabel = document.categoryLabel
    val proposedFolderName = document.preferredFolderName
        ?: folderSuggestionName(
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = document.category,
                confidence = FolderSuggestionConfidence.fromAnalysisConfidence(document.analysisConfidence)
            )
        )
    val analysisSummary = AnalysisSummaryUi.rememberSummary(document)
    val suggestionGate = AnalysisSummaryUi.buildSuggestionGate(
        ocrStatus = document.ocrStatus,
        confidence = document.analysisConfidence,
        hasAnalysisSummary = analysisSummary != null,
        suggestedName = document.suggestedName,
        currentName = document.displayName,
        hasCategoryLabel = categoryLabel != null
    )
    val smartDecision = SmartSuggestionUiPolicy.evaluate(
        SmartSuggestionUiInput(
            ocrDone = document.ocrStatus == OcrStatus.DONE,
            analysisConfidence = document.analysisConfidence,
            suggestedName = document.suggestedName,
            currentName = document.displayName,
            proposedFolderName = proposedFolderName,
            currentFolderId = document.folderId,
            category = document.category,
            ignoredFingerprintKeys = document.ignoredSmartFingerprintKeys,
            acceptedFingerprintKeys = document.acceptedSmartFingerprintKeys
        )
    )
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
    ) {
        // The analysis-summary gate stays in front of the policy: without a
        // visible issuer/type/date summary there is nothing to justify a
        // suggestion, no matter how confident the name or folder is.
        if (suggestionGate.showSmartSuggestion && smartDecision.shouldShow) {
            Box(modifier = Modifier.padding(horizontal = BeamUi.space20)) {
                DetailSmartSuggestionRow(
                    presentation = smartDecision.presentation,
                    onReview = onReviewSmartSuggestion,
                    onApplyName = onApplySmartName,
                    onApplyFolder = onApplySmartFolder
                )
            }
        }

        DetailMainActionRow(
            document = document,
            isPreparingShare = isPreparingShare,
            enabled = enabled,
            onSharePress = onSharePress,
            onShare = onShare,
            onSign = onSign,
            onReminder = onReminder,
            onMore = onMore
        )
    }
}

@Composable
private fun DetailMainActionRow(
    document: DocumentDetailUiModel,
    isPreparingShare: Boolean,
    enabled: Boolean,
    onSharePress: () -> Unit,
    onShare: () -> Unit,
    onSign: () -> Unit,
    onReminder: () -> Unit,
    onMore: () -> Unit
) {
    val palette = BeamColors.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val shellHeight = detailBottomRailShellHeight(density.fontScale)
    val actionLabels = listOf(
        stringResource(R.string.post_scan_action_share),
        stringResource(R.string.sign_document_action_short),
        stringResource(R.string.post_scan_action_add_reminder),
        stringResource(R.string.post_scan_action_more)
    )
    val actionLabelStyle = MaterialTheme.typography.labelMedium
    val textMeasurer = rememberTextMeasurer()
    val actionLabelWidths = remember(actionLabels, density, actionLabelStyle) {
        actionLabels.map { label ->
            with(density) {
                textMeasurer.measure(
                    text = AnnotatedString(label),
                    style = actionLabelStyle,
                    maxLines = 1,
                    softWrap = false
                ).size.width.toDp() + BeamUi.space8
            }
        }
    }
    val shellShape = RoundedCornerShape(BeamUi.bottomNavShellRadius)
    Box(
        modifier = Modifier
            .fillMaxWidth()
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
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = DetailBottomRailMaxWidth)
                .height(shellHeight)
                .shadow(BeamElevation.raised, shellShape, clip = false)
                .background(
                    if (palette.isDark) {
                        palette.bottomNavContainer.copy(alpha = 0.86f)
                    } else {
                        palette.bottomNavContainer
                    },
                    shellShape
                )
                .border(
                    width = BeamUi.borderHairline,
                    color = palette.bottomNavBorder.copy(alpha = if (palette.isDark) 0.56f else 0.86f),
                    shape = shellShape
                )
                .padding(horizontal = BeamUi.space6)
        ) {
            val showLabels = shouldShowDetailDockLabels(
                availableWidth = maxWidth,
                labelWidths = actionLabelWidths,
                fontScale = density.fontScale
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space6),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DetailRailAction(
                    icon = BeamIcons.Share,
                    label = actionLabels[0],
                    contentDescription = stringResource(R.string.cd_share_document),
                    showLabel = showLabels,
                    onClick = onShare,
                    onPress = onSharePress,
                    isLoading = isPreparingShare,
                    enabled = enabled,
                    modifier = Modifier.weight(1f)
                )
                DetailRailAction(
                    icon = BeamIcons.Signature,
                    label = actionLabels[1],
                    contentDescription = stringResource(R.string.sign_document_action),
                    showLabel = showLabels,
                    onClick = onSign,
                    enabled = enabled && !document.isSignedCopy,
                    modifier = Modifier.weight(1f)
                )
                DetailRailAction(
                    icon = BeamIcons.Reminder,
                    label = actionLabels[2],
                    contentDescription = document.reminder?.formattedDueDate
                        ?.let { dueDate -> "${actionLabels[2]}: $dueDate" }
                        ?: actionLabels[2],
                    showLabel = showLabels,
                    onClick = onReminder,
                    enabled = enabled,
                    showAttentionMarker = document.reminder != null,
                    modifier = Modifier.weight(1f)
                )
                DetailRailAction(
                    icon = BeamIcons.MoreHorizontal,
                    label = actionLabels[3],
                    contentDescription = stringResource(R.string.post_scan_more_actions),
                    showLabel = showLabels,
                    onClick = onMore,
                    enabled = enabled,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

private fun shouldShowDetailDockLabels(
    availableWidth: Dp,
    labelWidths: List<Dp>,
    fontScale: Float,
    actionGap: Dp = BeamUi.space6,
    minimumActionWidth: Dp = BeamUi.minTouchTarget
): Boolean {
    if (fontScale >= 2f || labelWidths.isEmpty()) return false
    val actionWidth = (availableWidth - actionGap * (labelWidths.size - 1)) / labelWidths.size
    return actionWidth >= minimumActionWidth && labelWidths.all { it <= actionWidth }
}

@Composable
private fun DetailRailAction(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    showLabel: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showAttentionMarker: Boolean = false,
    isLoading: Boolean = false,
    onPress: (() -> Unit)? = null,
    enabled: Boolean = true
) {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    val actionEnabled = enabled && !isLoading
    val containerColor = Color.Transparent
    val iconColor = when {
        !actionEnabled -> stateLayer.disabledContent
        showAttentionMarker -> palette.warning
        else -> palette.bottomNavContent
    }
    val textColor = when {
        !actionEnabled -> stateLayer.disabledContent
        else -> palette.bottomNavContent
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxHeight()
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
                this.contentDescription = contentDescription
                role = Role.Button
                if (!actionEnabled) {
                    disabled()
                }
        },
        enabled = actionEnabled,
        shape = RoundedCornerShape(BeamRadius.md),
        color = containerColor,
        contentColor = textColor,
        border = null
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
                    color = iconColor
                )
            } else {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(DetailRailIconSize),
                        tint = iconColor
                    )
                    if (showAttentionMarker && actionEnabled) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = BeamUi.space4, y = (-BeamUi.space4))
                                .size(DetailRailAttentionDotSize),
                            shape = RoundedCornerShape(BeamRadius.pill),
                            color = palette.warning,
                            contentColor = palette.warning
                        ) {}
                    }
                }
            }
            if (showLabel) {
                Spacer(Modifier.size(BeamUi.space4))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = textColor,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun DetailOverflowSheetContent(
    document: DocumentDetailUiModel,
    onMoveToFolder: () -> Unit,
    onDocumentInfo: () -> Unit,
    onChangeDocumentType: () -> Unit,
    onForgetCorrectionMemory: () -> Unit,
    onRename: () -> Unit,
    onOpenExternally: () -> Unit,
    onPrint: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space16)
            .padding(bottom = BeamUi.space20)
    ) {
        DetailOverflowAction(
            icon = BeamIcons.Folder,
            label = stringResource(R.string.move_to_folder),
            onClick = onMoveToFolder
        )
        DetailOverflowAction(
            icon = BeamIcons.Info,
            label = stringResource(R.string.post_scan_action_document_info),
            onClick = onDocumentInfo
        )
        DetailOverflowAction(
            icon = BeamIcons.Document,
            label = stringResource(R.string.document_type_picker_action),
            onClick = onChangeDocumentType
        )
        if (document.hasCorrectionMemoryForIssuer) {
            DetailOverflowAction(
                icon = BeamIcons.Restore,
                label = stringResource(R.string.correction_memory_forget_issuer_action),
                onClick = onForgetCorrectionMemory
            )
        }
        DetailOverflowAction(
            icon = BeamIcons.Edit,
            label = stringResource(R.string.rename),
            onClick = onRename
        )
        DetailOverflowAction(
            icon = BeamIcons.External,
            label = stringResource(R.string.detail_action_open_externally),
            onClick = onOpenExternally
        )
        DetailOverflowAction(
            icon = BeamIcons.Print,
            label = stringResource(R.string.post_scan_action_print),
            onClick = onPrint
        )
        DetailOverflowAction(
            icon = if (document.isFavorite) BeamIcons.Favorite else BeamIcons.Favorite,
            label = stringResource(
                if (document.isFavorite) {
                    R.string.action_remove_from_favorites
                } else {
                    R.string.action_add_to_favorites
                }
            ),
            onClick = onToggleFavorite
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = BeamUi.space8),
            color = BeamColors.current.borderSoft
        )
        DetailOverflowAction(
            icon = BeamIcons.Delete,
            label = stringResource(R.string.delete),
            onClick = onDelete,
            destructive = true
        )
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
    BeamMenuRow(
        icon = icon,
        label = label,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth(),
        enabled = enabled,
        isDestructive = destructive
    )
}

@Composable
private fun DetailPageIndicator(
    visiblePage: Int,
    pageCount: Int,
    modifier: Modifier = Modifier
) {
    val safePageCount = pageCount.coerceAtLeast(1)
    val palette = BeamColors.current
    val displayPage = visiblePage.coerceIn(0, safePageCount - 1) + 1
    // The pill shows the short form because it is width-capped; a screen reader
    // has no such constraint and gets the sentence with the word "page" in it.
    val label = stringResource(
        R.string.pdf_viewer_page_indicator,
        displayPage,
        safePageCount
    )
    val accessibilityLabel = stringResource(
        R.string.pdf_viewer_page_indicator_a11y,
        displayPage,
        safePageCount
    )

    Surface(
        modifier = modifier
            .widthIn(max = DetailPageIndicatorMaxWidth)
            .clearAndSetSemantics {
                contentDescription = accessibilityLabel
                traversalIndex = DetailPageIndicatorTraversalIndex
            },
        shape = androidx.compose.foundation.shape.RoundedCornerShape(BeamRadius.pill),
        color = if (palette.isDark) palette.surfaceRaised else palette.surface,
        contentColor = palette.text,
        tonalElevation = BeamElevation.floating,
        border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(
                horizontal = BeamUi.space10,
                vertical = BeamUi.space4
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

private val DetailPreviewPanelMinHeight = 284.dp
private const val DetailPdfPageAspectRatio = 0.707f
private val DetailPreviewPageInnerPadding = 2.dp
private val DetailPreviewErrorMaxWidth = 320.dp
private val DetailOcrDragAffordanceHeight = 18.dp
private val DetailOcrDragHandleHeight = 4.dp
private val DetailOcrDragHandleWidth = 40.dp
private const val FIRST_PAGE_INDEX = 0
private const val DetailChromeFadeMillis = 120
private val DetailBottomRailHeight = BeamUi.bottomNavShellHeight
private val DetailBottomRailMaxWidth = 520.dp
private val DetailCollapsedOcrDockSlotHeight = 56.dp
private val DetailCollapsedOcrBottomInset =
    DetailBottomRailHeight + BeamUi.space12

/**
 * The in-place signing editor must reserve the same bottom viewport contract as
 * Detail: OCR dock, the gap before the rail, and the full-width action rail.
 * Keeping this value here makes the cross-feature contract explicit without
 * making signatures depend on document UI implementation details.
 */
private fun detailSigningBottomChromeHeight(fontScale: Float): Dp =
    DetailCollapsedOcrDockSlotHeight +
        BeamUi.space12 +
        detailBottomRailShellHeight(fontScale) +
        BeamUi.space12

private fun detailBottomRailShellHeight(fontScale: Float): Dp =
    if (fontScale >= 1.7f) {
        BeamUi.bottomNavLargeTextShellHeight
    } else {
        BeamUi.bottomNavShellHeight
    }
private val DetailPreviewStatusChipHeight = 32.dp
private val DetailPageIndicatorMaxWidth = 132.dp
private val DetailOcrChipMaxWidth = 260.dp
private val DetailSmartChipMaxWidth = 176.dp
private val DetailRailIconSize = BeamUi.iconMd
private val DetailRailAttentionDotSize = 7.dp

private const val DetailTopBarTraversalIndex = 0f
private const val DetailPageIndicatorTraversalIndex = 1.5f
private const val DetailBottomRailTraversalIndex = 2f
