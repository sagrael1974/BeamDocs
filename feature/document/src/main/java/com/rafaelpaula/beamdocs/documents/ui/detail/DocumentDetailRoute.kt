package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiState
import com.rafaelpaula.beamdocs.core.file.ShareManager
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationHost
import com.rafaelpaula.beamdocs.documents.ui.contract.rememberShareManager
import com.rafaelpaula.beamdocs.documents.ui.contract.toDomainForShare
import com.rafaelpaula.beamdocs.documents.ui.contract.toShareableDocument
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerVersion
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerViewModel
import kotlinx.coroutines.launch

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
        enteredAt = args.routeEnteredAt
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
        onOpen = { document, pdfPath, initialPage, targetWidthPx ->
            pdfViewerViewModel.openDetailDocument(
                document, pdfPath, initialPage, targetWidthPx, args.thumbnailHandoff?.thumbnailUri
            )
        }
    )

    val context = LocalContext.current
    val resources = LocalResources.current
    val pdfViewerState by pdfViewerViewModel.uiState.collectAsStateWithLifecycle()
    val viewerVersion by pdfViewerViewModel.version.collectAsStateWithLifecycle()
    // Folders are read once the document has loaded, as they were before Loading
    // shared the screen; nothing on the Loading screen shows them.
    val folders = if (uiState is DocumentDetailUiState.Loading) {
        emptyList()
    } else {
        viewModel.folders.collectAsStateWithLifecycle().value
    }
    val routeScope = rememberCoroutineScope()
    val shareManager = rememberShareManager(context)
    var isPreparingShare by remember { mutableStateOf(false) }

    DocumentDetailRouteHost(
        uiState = uiState,
        loadedEffects = {
            DocumentDetailViewerLifecycle(
                pdfViewerViewModel = pdfViewerViewModel,
                shareManager = shareManager
            )
            DocumentDetailEvents(
                documentId = documentId,
                viewModel = viewModel,
                navigation = navigation,
                snackbarHostState = snackbarHostState,
                shareManager = shareManager,
                reminderNotificationHost = reminderNotificationHost,
                onPreparingShareChanged = { isPreparingShare = it }
            )
        }
    ) {
        DocumentDetailScreen(
            state = DocumentDetailScreenState(
                documentId = documentId,
                uiState = uiState,
                pdfViewerState = pdfViewerState,
                folders = folders,
                thumbnailHandoff = args.thumbnailHandoff,
                isPreparingShare = isPreparingShare,
                openReminderSheet = args.openReminderSheet,
                startSigning = args.startSigning,
                navigationOwnsCollapsedBack = args.navigationOwnsCollapsedBack,
                showsOriginal = viewerVersion == PdfViewerVersion.ORIGINAL,
                takesInput = args.takesInput
            ),
            viewerCallbacks = detailViewerCallbacks(documentId, pdfViewerViewModel),
            telemetry = detailTelemetryCallbacks(
                documentId = documentId,
                viewModel = viewModel,
                onShellFirstDrawn = { hasStableShellDrawn = true },
                onPdfFirstPageRendered = callbacks.onPdfFirstPageRendered
            ),
            actions = detailScreenActions(
                documentId = documentId,
                document = previewDocument,
                viewModel = viewModel,
                navigation = navigation,
                callbacks = callbacks,
                onRevisionSaved = { savedId ->
                    // Same document, new current file: the viewer reads it again where it was.
                    pdfViewerViewModel.onRevisionSaved(savedId)
                    routeScope.launch {
                        snackbarHostState.showSnackbar(resources.getString(R.string.fill_sign_changes_saved))
                    }
                },
                onPrepareShare = { document ->
                    routeScope.launch {
                        document.toDomainForShare().toShareableDocument()
                            ?.let { shareManager.prepareShare(it) }
                    }
                },
                onShowVersion = { version -> pdfViewerViewModel.showVersion(documentId, version) }
            ),
            reminderNotificationHost = reminderNotificationHost,
            snackbarHostState = snackbarHostState
        )
    }
}

/**
 * What the route composes in every load state. The screen is one composition from
 * Loading on, so its scaffold is never swapped while Detail slides in. The effects
 * that need a loaded document — viewer lifecycle and view model events — start
 * once Loading has ended; Loading is only ever the first state.
 */
@Composable
internal fun DocumentDetailRouteHost(
    uiState: DocumentDetailUiState,
    loadedEffects: @Composable () -> Unit,
    screen: @Composable () -> Unit
) {
    if (uiState !is DocumentDetailUiState.Loading) {
        loadedEffects()
    }
    screen()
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
    onRevisionSaved: (Long) -> Unit,
    onPrepareShare: (DocumentDetailUiModel) -> Unit,
    onShowVersion: (PdfViewerVersion) -> Unit
): DocumentDetailScreenActions = DocumentDetailScreenActions(
    onSharePress = { document?.let(onPrepareShare) },
    onNavigateBack = navigation.onNavigateBack,
    onAction = viewModel::onAction,
    onOpenReminderSheetConsumed = { callbacks.onOpenReminderSheetConsumed(documentId) },
    onStartSigningConsumed = { callbacks.onStartSigningConsumed(documentId) },
    onRevisionSaved = onRevisionSaved,
    onShowOriginal = { onShowVersion(PdfViewerVersion.ORIGINAL) },
    onShowCurrent = { onShowVersion(PdfViewerVersion.CURRENT) }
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

/** The viewer's page callbacks, and the editor's move to the source and back, on this route's viewer. */
@Composable
private fun detailViewerCallbacks(documentId: Long, viewer: PdfViewerViewModel) = remember(documentId, viewer) {
    DocumentDetailViewerCallbacks(
        onVisiblePageChanged = viewer::onVisiblePageChanged,
        onPageNeedsRender = viewer::onPageNeedsRender,
        onRetryPage = viewer::retryPage,
        onEditingChanged = { editing -> viewer.onEditingChanged(documentId, editing) }
    )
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
        onDetailSuccessComposed = { telemetry.onDetailSuccessComposed(documentId) },
        onDetailBackTap = { telemetry.onDetailBackTap(documentId) }
    )
}
