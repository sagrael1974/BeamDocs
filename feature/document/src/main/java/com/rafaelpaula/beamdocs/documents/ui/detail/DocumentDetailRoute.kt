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
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentThumbnailHandoff
import com.rafaelpaula.beamdocs.core.file.ShareManager
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationHost
import com.rafaelpaula.beamdocs.documents.ui.contract.rememberShareManager
import com.rafaelpaula.beamdocs.documents.ui.contract.toDomainForShare
import com.rafaelpaula.beamdocs.documents.ui.contract.toShareableDocument
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailOpeningContent
import com.rafaelpaula.beamdocs.documents.ui.detail.components.documentWorkspaceTelemetry
import com.rafaelpaula.beamdocs.core.file.PdfPreviewRenderWidthPolicy
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerViewModel
import com.rafaelpaula.beamdocs.paywall.PaywallSource
import kotlinx.coroutines.launch
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceContent

/**
 * [snackbarHostState] is the host state the app shell also shows messages on,
 * such as the signed-copy confirmation that arrives with the navigation. Detail
 * renders it above its own bottom dock, which the shell cannot measure.
 */
@Composable
fun DocumentDetailRoute(
    args: DocumentDetailRouteArgs,
    navigation: DocumentDetailRouteNavigation,
    reminderNotificationHost: ReminderNotificationHost,
    callbacks: DocumentDetailRouteCallbacks = DocumentDetailRouteCallbacks(),
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    viewModel: DocumentDetailViewModel = hiltViewModel(),
    pdfViewerViewModel: PdfViewerViewModel = hiltViewModel()
) {
    val documentId = args.documentId
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var hasStableShellDrawn by remember(documentId) { mutableStateOf(false) }
    val isRouteForeground = rememberRouteForegroundState()

    viewModel.workspaceTelemetry.onRouteEntered(
        id = documentId,
        routeKey = args.routeTelemetryKey,
        enteredAtMillis = args.routeEnteredAtMillis
    )
    viewModel.workspaceTelemetry.onShellComposed(documentId, args.routeTelemetryKey)

    LaunchedEffect(documentId) {
        DebugTimelineLogger.mark("detail.enter", "documentId" to documentId)
        viewModel.loadDocumentForPreview(documentId)
    }

    val previewDocument = (uiState as? DocumentDetailUiState.Success)?.document
    DocumentDetailPdfWorkspaceEntry(
        document = previewDocument,
        canAttach = previewDocument != null && hasStableShellDrawn && isRouteForeground.value,
        opensOnLastPage = remember(documentId) { args.startSigning },
        pdfViewerViewModel = pdfViewerViewModel
    )

    if (uiState is DocumentDetailUiState.Loading) {
        DocumentDetailOpeningShell(
            thumbnailHandoff = args.thumbnailHandoff,
            detailChromeVisible = args.detailChromeVisible,
            onShellPlaced = { viewModel.workspaceTelemetry.onShellPlaced(documentId) },
            onShellFirstDraw = {
                hasStableShellDrawn = true
                viewModel.workspaceTelemetry.onShellFirstDraw(documentId)
            },
            onPreviewArtifactShown = { artifact ->
                viewModel.workspaceTelemetry.onPreviewArtifactShown(documentId, artifact)
            },
            onOpeningControlPanelFirstDraw = {
                viewModel.workspaceTelemetry.onOpeningControlPanelFirstDraw(documentId)
            },
            onNavigateBack = {
                viewModel.workspaceTelemetry.onDetailBackTap(documentId)
                navigation.onNavigateBack()
            }
        )
        return
    }

    val context = LocalContext.current
    val pdfViewerState by pdfViewerViewModel.uiState.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val routeScope = rememberCoroutineScope()
    val shareManager = rememberShareManager(context)
    var isPreparingShare by remember { mutableStateOf(false) }

    DocumentDetailViewerLifecycle(
        pdfViewerViewModel = pdfViewerViewModel,
        shareManager = shareManager
    )
    DocumentDetailEvents(
        documentId = documentId,
        viewModel = viewModel,
        pdfViewerViewModel = pdfViewerViewModel,
        navigation = navigation,
        snackbarHostState = snackbarHostState,
        shareManager = shareManager,
        reminderNotificationHost = reminderNotificationHost,
        onPreparingShareChanged = { isPreparingShare = it }
    )

    DocumentDetailScreen(
        state = DocumentDetailScreenState(
            documentId = documentId,
            uiState = uiState,
            pdfViewerState = pdfViewerState,
            folders = folders,
            thumbnailHandoff = args.thumbnailHandoff,
            isPreparingShare = isPreparingShare,
            detailChromeVisible = args.detailChromeVisible,
            openReminderSheet = args.openReminderSheet,
            startSigning = args.startSigning
        ),
        viewerCallbacks = DocumentDetailViewerCallbacks(
            onVisiblePageChanged = pdfViewerViewModel::onVisiblePageChanged,
            onPageNeedsRender = pdfViewerViewModel::onPageNeedsRender,
            onRetryPage = pdfViewerViewModel::retryPage
        ),
        telemetry = detailTelemetryCallbacks(
            documentId = documentId,
            viewModel = viewModel,
            onShellFirstDrawn = { hasStableShellDrawn = true },
            onPdfFirstPageRendered = callbacks.onPdfFirstPageRendered
        ),
        actions = detailScreenActions(
            documentId = documentId,
            document = (uiState as? DocumentDetailUiState.Success)?.document,
            viewModel = viewModel,
            navigation = navigation,
            callbacks = callbacks,
            onPrepareShare = { document ->
                routeScope.launch {
                    document.toDomainForShare().toShareableDocument()
                        ?.let { shareManager.prepareShare(it) }
                }
            }
        ),
        reminderNotificationHost = reminderNotificationHost,
        snackbarHostState = snackbarHostState
    )
}

/**
 * What the detail screen sends back. Sharing is warmed on press-down, before the
 * action itself, so the share sheet has a prepared file when it opens.
 */
private fun detailScreenActions(
    documentId: Long,
    document: DocumentDetailUiModel?,
    viewModel: DocumentDetailViewModel,
    navigation: DocumentDetailRouteNavigation,
    callbacks: DocumentDetailRouteCallbacks,
    onPrepareShare: (DocumentDetailUiModel) -> Unit
): DocumentDetailScreenActions = DocumentDetailScreenActions(
    onSharePress = { document?.let(onPrepareShare) },
    onNavigateBack = navigation.onNavigateBack,
    onAction = viewModel::onAction,
    onOpenReminderSheetConsumed = { callbacks.onOpenReminderSheetConsumed(documentId) },
    onStartSigningConsumed = { callbacks.onStartSigningConsumed(documentId) },
    onSignedCopySaved = navigation.onSignedCopySaved,
    onNavigateToSigningCapacityPaywall = {
        navigation.onNavigateToPaywall(PaywallSource.DOCUMENT_LIMIT)
    }
)

/**
 * Whether the route is in the foreground. The PDF workspace only attaches while
 * it is, so a backgrounded route never opens a renderer it cannot show.
 */
@Composable
private fun rememberRouteForegroundState(): MutableState<Boolean> {
    val lifecycleOwner = LocalLifecycleOwner.current
    val isRouteForeground = remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isRouteForeground.value = when (event) {
                Lifecycle.Event.ON_START -> true
                Lifecycle.Event.ON_STOP -> false
                else -> isRouteForeground.value
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            isRouteForeground.value = false
        }
    }
    return isRouteForeground
}

/**
 * Opens the PDF workspace once per document entry.
 *
 * Returning from background must NOT re-open here: `canAttach` flips false→true on
 * resume, so a re-open would race `restoreAfterBackgroundIfNeeded` (the resume owner,
 * which restores the saved page). Since slice 2 made `openResolvedDocument`
 * synchronous, that re-open wins the race and resets the viewer to page 0, dropping
 * the saved page. Resume is handled solely by the lifecycle observer.
 *
 * [opensOnLastPage] starts the viewer on the last page instead of the first, so a
 * document opened to be signed never visibly scrolls there. The caller reads it once
 * on entry: the screen consumes the signing request as soon as it arms signing, which
 * can happen before the viewer is allowed to attach.
 */
@Composable
private fun DocumentDetailPdfWorkspaceEntry(
    document: DocumentDetailUiModel?,
    canAttach: Boolean,
    opensOnLastPage: Boolean,
    pdfViewerViewModel: PdfViewerViewModel
) {
    val context = LocalContext.current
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
    var hasOpenedPdfWorkspace by remember(document?.id) { mutableStateOf(false) }
    LaunchedEffect(document?.id, canAttach) {
        // pdfPath is the artifact path the data layer resolved, not the stored column value
        // (slice 4C-3). A Success state always carries one — isFileAvailable is false without
        // it, which routes to FileNotFound — so a null here means there is nothing to open.
        val previewPdfPath = document?.pdfPath
        if (document != null && previewPdfPath != null && canAttach && !hasOpenedPdfWorkspace) {
            hasOpenedPdfWorkspace = true
            // Detail already resolved the row (loadDocumentForPreview), so hand the
            // resolved fields straight to the viewer instead of re-reading the row
            // through documentResolver (F3, plan §5).
            pdfViewerViewModel.openResolvedDocument(
                documentId = document.id,
                pdfPath = previewPdfPath,
                displayName = document.displayName,
                fileName = document.fileName,
                thumbnailUri = document.thumbnailUri,
                pageCount = document.pageCount,
                initialPage = detailEntryPage(opensOnLastPage, document.pageCount),
                targetWidthPx = predictedPreviewWidthPx
            )
        }
    }
}

/** The page the viewer opens on: the first, or the last for a document opened to be signed. */
internal fun detailEntryPage(opensOnLastPage: Boolean, pageCount: Int): Int =
    if (opensOnLastPage) (pageCount - 1).coerceAtLeast(0) else 0

/** Viewer and share resources follow the route's own foreground window. */
@Composable
private fun DocumentDetailViewerLifecycle(
    pdfViewerViewModel: PdfViewerViewModel,
    shareManager: ShareManager
) {
    val lifecycleOwner = LocalLifecycleOwner.current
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
}

/** Workspace telemetry, all of it reported against this route's document id. */
@Composable
private fun detailTelemetryCallbacks(
    documentId: Long,
    viewModel: DocumentDetailViewModel,
    onShellFirstDrawn: () -> Unit,
    onPdfFirstPageRendered: (Long) -> Unit
): DocumentDetailTelemetryCallbacks {
    val telemetry = viewModel.workspaceTelemetry
    return DocumentDetailTelemetryCallbacks(
        onShellPlaced = { telemetry.onShellPlaced(documentId) },
        onShellFirstDraw = {
            onShellFirstDrawn()
            telemetry.onShellFirstDraw(documentId)
        },
        onPreviewArtifactShown = { artifact ->
            telemetry.onPreviewArtifactShown(documentId, artifact)
        },
        onPreviewPanelFirstDraw = { artifact ->
            telemetry.onPreviewPanelFirstDraw(documentId, artifact)
        },
        onOpeningControlPanelFirstDraw = { telemetry.onOpeningControlPanelFirstDraw(documentId) },
        onControlPanelFirstDraw = { telemetry.onControlPanelFirstDraw(documentId) },
        onPdfFirstPageRendered = {
            DebugTimelineLogger.mark("detail.pdf_first_page_rendered", "documentId" to documentId)
            telemetry.onPdfPageZeroShown(documentId)
            onPdfFirstPageRendered(documentId)
        },
        onPdfFirstPageStateReady = { telemetry.onPdfPageZeroStateReady(documentId) },
        onDetailSuccessComposed = { telemetry.onDetailSuccessComposed(documentId) }
    )
}
