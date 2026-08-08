package com.rafaelpaula.beamdocs.navigation

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.navigation.DocumentListOrigin
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.security.AppLockGate
import com.rafaelpaula.beamdocs.core.security.AppLockViewModel
import com.rafaelpaula.beamdocs.core.security.SecureWindowForRoute
import com.rafaelpaula.beamdocs.core.security.createAppLockCredentialIntent
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.postscan.POST_SCAN_PREVIEW_RENDER_WIDTH
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewHandoffSurface
import com.rafaelpaula.beamdocs.documents.ui.list.ChromeOwnerId
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentSelectionChrome
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognizer
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.model.toShareableDocument
import com.rafaelpaula.beamdocs.documents.ui.rememberShareManager
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerOptionsFactory
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import com.rafaelpaula.beamdocs.scanner.ui.ScanUiEffect
import com.rafaelpaula.beamdocs.scanner.ui.ScanUiState
import com.rafaelpaula.beamdocs.scanner.ui.ScanViewModel
import com.rafaelpaula.beamdocs.scanner.ui.toActionRes
import com.rafaelpaula.beamdocs.scanner.ui.toMessageRes
import com.rafaelpaula.beamdocs.scanner.ui.toPaywallSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun NavGraph(
    scanViewModel: ScanViewModel = hiltViewModel(),
    appLockViewModel: AppLockViewModel = hiltViewModel(),
    startupViewModel: StartupViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val documentTransitionCoordinator: DocumentTransitionCoordinator = viewModel()
    val context = LocalContext.current
    val activity = context as? Activity
    val scannerClient = remember { ScannerClient(ScannerOptionsFactory()) }
    val previewRenderScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val signedCopyShareManager = rememberShareManager(context)
    val scanState by scanViewModel.uiState.collectAsStateWithLifecycle()
    val currentScanState by rememberUpdatedState(scanState)
    val appLockState by appLockViewModel.uiState.collectAsStateWithLifecycle()
    val welcomeSeen by startupViewModel.welcomeSeen.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val currentDocumentId = backStackEntry?.arguments?.getLong("id")
    val currentDocumentListOrigin = DocumentListOrigin.fromRouteKey(
        backStackEntry?.arguments?.getString("origin")
    ) ?: DocumentListOrigin.Start
    val documentWorkspaceMode = deriveDocumentWorkspaceMode(
        currentRoute = currentRoute,
        documentId = currentDocumentId,
        transitionOrigin = documentTransitionCoordinator.origin
    )
    val startupState = resolveStartupState(
        appLockInitializing = appLockState.isInitializing,
        appLocked = appLockState.isLocked,
        welcomeSeen = welcomeSeen
    )
    val documentWorkspaceActive = documentWorkspaceMode is DocumentWorkspaceMode.Document
    var screenshotsAllowedForQa by remember { mutableStateOf(false) }
    var foldersTabReselectionVersion by rememberSaveable { mutableStateOf(0) }
    LaunchedEffect(appLockState.isLocked) {
        if (appLockState.isLocked) {
            documentTransitionCoordinator.clearForAppLock()
        }
    }
    // The signing surface is torn down by the navigation that follows a save, so the
    // confirmation rides across as a one-shot and is rendered here, on the shell's
    // snackbar host, which outlives every destination.
    //
    // The effect must not be keyed on the pending id: consuming it clears the state, which
    // would flip the key and cancel this very coroutine while it is suspended in
    // showSnackbar. Collecting the one-shot instead keeps the effect alive across the clear.
    LaunchedEffect(documentTransitionCoordinator, context, signedCopyShareManager) {
        snapshotFlow { documentTransitionCoordinator.signedCopyToastPending }
            .filterNotNull()
            .collect {
                val documentId = documentTransitionCoordinator.consumeSignedCopyToast()
                    ?: return@collect
                val result = snackbarHostState.showSnackbar(
                    message = context.getString(R.string.signature_success_title),
                    actionLabel = context.getString(R.string.share_signed_copy),
                    duration = SnackbarDuration.Long
                )
                if (result != SnackbarResult.ActionPerformed) return@collect
                val repository = EntryPointAccessors.fromApplication(
                    context,
                    SignedCopyShareEntryPoint::class.java
                ).documentsRepository()
                val document = repository.getDocument(documentId) ?: return@collect
                val intent = signedCopyShareManager.buildShareIntent(
                    document.toShareableDocument(),
                    awaitPrepared = true
                ) ?: return@collect
                try {
                    context.startActivity(Intent.createChooser(intent, null))
                } catch (_: ActivityNotFoundException) {
                    snackbarHostState.showSnackbar(context.getString(R.string.error_share_no_app))
                } catch (_: Exception) {
                    snackbarHostState.showSnackbar(context.getString(R.string.error_share_no_app))
                }
            }
    }
    var homeEmptyWelcomeVisible by rememberSaveable { mutableStateOf(false) }
    var foldersRootWithoutCustomFoldersVisible by rememberSaveable(currentRoute) {
        mutableStateOf<Boolean?>(
            if (currentRoute == Routes.FOLDERS) {
                null
            } else {
                false
            }
        )
    }
    val documentSelectionChromeHost = remember { DocumentSelectionChromeHost() }
    val onDocumentSelectionChromeChanged = remember(documentSelectionChromeHost) {
        { ownerId: ChromeOwnerId, chrome: DocumentSelectionChrome? ->
            documentSelectionChromeHost.publish(ownerId, chrome)
        }
    }
    val documentSelectionModeActive = documentSelectionChromeHost.chrome != null
    var documentMenuScrimVisible by remember { mutableStateOf(false) }
    SecureWindowForRoute(
        route = currentRoute,
        appLockEnabled = appLockState.appLockEnabled,
        screenshotsAllowedForQa = screenshotsAllowedForQa
    )
    val documentChromeState = documentTransitionCoordinator.chromeState
    val listChromeVisible = documentChromeState == DocumentFlowChromeState.List && !documentWorkspaceActive
    var externalCaptureCoverVisible by rememberSaveable { mutableStateOf(false) }
    var scanFlowStage by rememberSaveable { mutableStateOf(ScanFlowStage.Idle) }
    var pendingScanLaunch by remember { mutableStateOf(false) }
    var pendingImportLaunch by remember { mutableStateOf(false) }
    var preparingReviewSource by rememberSaveable { mutableStateOf<PreparingReviewSource?>(null) }
    var preparingReviewSessionId by rememberSaveable { mutableStateOf<String?>(null) }
    var preparingReviewTookLong by rememberSaveable { mutableStateOf(false) }
    var reviewHandoffPreview by remember { mutableStateOf<ReviewHandoffPreview?>(null) }
    var pendingPdfReviewPreview by remember { mutableStateOf<PendingPdfReviewPreview?>(null) }
    var finalReviewContentReady by remember { mutableStateOf(false) }
    var finalReviewReady by remember { mutableStateOf(false) }
    var postScanExitCoverVisible by remember { mutableStateOf(false) }
    val preparingReviewTransition = preparingReviewSource?.let { source ->
        PreparingReviewTransition(
            sessionId = preparingReviewSessionId,
            source = source,
            tookLong = preparingReviewTookLong
        )
    }
    val showExternalCaptureCover = externalCaptureCoverVisible && preparingReviewTransition == null
    val scanFlowActive = scanFlowStage != ScanFlowStage.Idle
    val documentAcquisitionInProgress = scanState !is ScanUiState.Idle ||
        scanFlowActive ||
        preparingReviewTransition != null ||
        externalCaptureCoverVisible ||
        pendingScanLaunch ||
        pendingImportLaunch
    val shellPresentation = shellPresentationForRoute(currentRoute)
    val bottomShellState = deriveBottomShellState(
        presentation = shellPresentation,
        selectedDestination = selectedBottomDestinationForRoute(
            route = currentRoute,
            documentListOrigin = currentDocumentListOrigin
        ),
        documentAcquisitionInProgress = documentAcquisitionInProgress,
        appLockInitializing = startupState == StartupState.Loading,
        appLocked = startupState == StartupState.Locked,
        selectionModeActive = documentSelectionModeActive,
        listChromeVisible = listChromeVisible
    )
    val renderBottomShellSlot =
        shellPresentation != ShellPresentation.TaskFullscreen || documentSelectionChromeHost.chrome != null
    val bottomShellSlotEnabled = shellPresentation != ShellPresentation.TaskFullscreen &&
        listChromeVisible &&
        startupState != StartupState.Loading &&
        startupState != StartupState.Locked
    val onPostScanRoute = currentRoute == Routes.POST_SCAN_REVIEW ||
        currentRoute == Routes.POST_SCAN_REVIEW_SESSION
    val renderAppScaffold = !scanFlowActive || onPostScanRoute
    val hideAppScaffoldForScanFlow = scanFlowActive && !finalReviewContentReady
    val reviewPreparationMessage = stringResource(
        when (preparingReviewTransition?.source) {
            PreparingReviewSource.Import -> R.string.preparing_review_import
            PreparingReviewSource.Scan,
            null -> R.string.preparing_review_scan
        }
    )
    val clearPreparingReview = {
        DebugTimelineLogger.mark("nav.preparing_review.clear")
        preparingReviewSource = null
        preparingReviewSessionId = null
        preparingReviewTookLong = false
        reviewHandoffPreview = null
        pendingPdfReviewPreview = null
        finalReviewContentReady = false
        finalReviewReady = false
    }
    val beginPreparingReview = { source: PreparingReviewSource, sessionId: String? ->
        val keepCurrentHandoffPreview = preparingReviewSource == source && preparingReviewSource != null ||
            reviewHandoffPreview != null
        DebugTimelineLogger.mark(
            "nav.preparing_review.begin",
            "source" to source,
            "sessionIdKnown" to (sessionId != null)
        )
        if (source == PreparingReviewSource.Scan) {
            scanFlowStage = ScanFlowStage.PreparingReview
        }
        externalCaptureCoverVisible = false
        if (!keepCurrentHandoffPreview) {
            reviewHandoffPreview = null
            pendingPdfReviewPreview = null
        }
        finalReviewContentReady = false
        finalReviewReady = false
        preparingReviewSource = source
        preparingReviewSessionId = sessionId
        preparingReviewTookLong = false
    }
    val scanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        DebugTimelineLogger.mark(
            "scanner.result_callback",
            "resultOk" to (result.resultCode == Activity.RESULT_OK)
        )
        activity?.overridePendingTransition(0, 0)
        externalCaptureCoverVisible = false
        if (result.resultCode != Activity.RESULT_OK) {
            scanFlowStage = ScanFlowStage.Idle
            reviewHandoffPreview = null
            pendingPdfReviewPreview = null
            finalReviewContentReady = false
            finalReviewReady = false
        }
        val scannerResult = scannerClient.parseResult(result.resultCode, result.data)
        if (scannerResult is ScannerResult.PdfReady) {
            val pendingPreview = PendingPdfReviewPreview(
                uri = scannerResult.uri,
                pageCount = scannerResult.pageCount
            )
            pendingPdfReviewPreview = pendingPreview
            previewRenderScope.launch {
                DebugTimelineLogger.mark(
                    "nav.review_handoff.pdf_preview_render_start",
                    "targetWidthPx" to REVIEW_HANDOFF_TARGET_WIDTH_PX
                )
                val bitmap = renderFirstPdfPageForHandoff(context, pendingPreview.uri)
                if (
                    pendingPdfReviewPreview == pendingPreview &&
                    !finalReviewReady
                ) {
                    if (bitmap != null) {
                        DebugTimelineLogger.mark("nav.review_handoff.pdf_preview_ready")
                        reviewHandoffPreview = ReviewHandoffPreview(
                            bitmap = bitmap,
                            pageCount = pendingPreview.pageCount
                        )
                    } else {
                        DebugTimelineLogger.mark("nav.review_handoff.pdf_preview_unavailable")
                    }
                    scanFlowStage = ScanFlowStage.PreparingReview
                    beginPreparingReview(PreparingReviewSource.Scan, null)
                    withFrameNanos { }
                    DebugTimelineLogger.mark("nav.review_handoff.pdf_preview_first_frame")
                    scanViewModel.onScannerResult(scannerResult)
                }
            }
        } else {
            scanViewModel.onScannerResult(scannerResult)
        }
    }
    val importPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        pendingImportLaunch = false
        externalCaptureCoverVisible = false
        if (uri == null) {
            clearPreparingReview()
        } else {
            beginPreparingReview(PreparingReviewSource.Import, null)
            scanViewModel.importPdf(OperationalUri.from(uri))
        }
    }
    val appUnlockLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        appLockViewModel.onAuthenticationPromptFinished()
        if (result.resultCode == Activity.RESULT_OK) {
            appLockViewModel.onUnlockSucceeded()
        } else {
            appLockViewModel.refreshLockState()
        }
    }

    val startScan: () -> Unit = startScan@{
        if (documentAcquisitionInProgress) return@startScan
        DebugTimelineLogger.mark(
            "scanner.scan_click",
            "route" to currentRoute.orEmpty()
        )
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        previewRenderScope.launch {
            prewarmPdfRenderer(context.applicationContext)
            prewarmPreSaveHeaderRecognizer(context.applicationContext)
        }
        reviewHandoffPreview = null
        pendingPdfReviewPreview = null
        finalReviewContentReady = false
        finalReviewReady = false
        scanFlowStage = ScanFlowStage.LaunchingScanner
        externalCaptureCoverVisible = false
        pendingScanLaunch = true
    }
    val startImport: () -> Unit = startImport@{
        if (documentAcquisitionInProgress) return@startImport
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        pendingImportLaunch = true
        importPdfLauncher.launch(arrayOf(PDF_MIME_TYPE))
    }

    LaunchedEffect(scanState) {
        DebugTimelineLogger.mark(
            "scanner.scan_state",
            "state" to scanState.timelineName(),
            "route" to currentRoute.orEmpty(),
            "preparing" to (preparingReviewTransition != null),
            "externalCover" to showExternalCaptureCover
        )
        when (val state = scanState) {
            is ScanUiState.Idle -> {
                externalCaptureCoverVisible = false
                if (preparingReviewTransition == null) {
                    pendingImportLaunch = false
                }
            }
            is ScanUiState.Scanning -> {
                if (scanFlowStage == ScanFlowStage.LaunchingScanner) {
                    scanFlowStage = ScanFlowStage.WaitingForResult
                }
                if (preparingReviewTransition == null && !scanFlowActive) {
                    externalCaptureCoverVisible = true
                }
            }
            is ScanUiState.Saving -> {
                scanFlowStage = ScanFlowStage.PreparingReview
                if (preparingReviewTransition == null) {
                    beginPreparingReview(preparingReviewSource ?: PreparingReviewSource.Scan, null)
                }
            }
            is ScanUiState.ReviewSessionReady -> {
                scanFlowStage = ScanFlowStage.ReviewRouteLoading
                beginPreparingReview(PreparingReviewSource.Scan, state.sessionId)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                DebugTimelineLogger.mark(
                    "nav.pending_session_ready_for_review",
                    "source" to "scan"
                )
                DebugTimelineLogger.mark(
                    "nav.navigate_postscan_session",
                    "source" to "scan"
                )
                navController.navigate(Routes.postScanReviewSession(state.sessionId)) {
                    popUpTo(Routes.DOCUMENTS) { inclusive = false }
                    launchSingleTop = true
                }
                scanViewModel.resetState()
                snackbarHostState.showSnackbar(context.getString(R.string.scan_ready_to_review))
            }
            is ScanUiState.ImportReviewSessionReady -> {
                scanFlowStage = ScanFlowStage.ReviewRouteLoading
                beginPreparingReview(PreparingReviewSource.Import, state.sessionId)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                DebugTimelineLogger.mark(
                    "nav.pending_session_ready_for_review",
                    "source" to "import"
                )
                DebugTimelineLogger.mark(
                    "nav.navigate_postscan_session",
                    "source" to "import"
                )
                navController.navigate(Routes.postScanReviewSession(state.sessionId)) {
                    popUpTo(Routes.DOCUMENTS) { inclusive = false }
                    launchSingleTop = true
                }
                scanViewModel.resetState()
                snackbarHostState.showSnackbar(context.getString(R.string.import_ready_to_review))
            }
            is ScanUiState.Error -> {
                externalCaptureCoverVisible = false
                scanFlowStage = ScanFlowStage.Idle
                reviewHandoffPreview = null
                pendingPdfReviewPreview = null
                finalReviewContentReady = false
                finalReviewReady = false
                clearPreparingReview()
                val result = snackbarHostState.showSnackbar(
                    message = context.getString(state.error.toMessageRes()),
                    actionLabel = state.error.toActionRes()?.let(context::getString)
                )
                val paywallSource = state.error.toPaywallSource()
                if (result == SnackbarResult.ActionPerformed && paywallSource != null) {
                    navController.navigate(Routes.paywall(paywallSource)) {
                        popUpTo(Routes.DOCUMENTS) { inclusive = false }
                        launchSingleTop = true
                    }
                }
                scanViewModel.resetState()
            }
            is ScanUiState.Cancelled -> {
                externalCaptureCoverVisible = false
                scanFlowStage = ScanFlowStage.Idle
                reviewHandoffPreview = null
                pendingPdfReviewPreview = null
                finalReviewContentReady = false
                finalReviewReady = false
                clearPreparingReview()
                scanViewModel.resetState()
            }
            else -> Unit
        }
    }

    LaunchedEffect(pendingScanLaunch) {
        if (!pendingScanLaunch) return@LaunchedEffect
        withFrameNanos { }
        DebugTimelineLogger.mark(
            "scanner.launch_after_frame",
            "route" to currentRoute.orEmpty(),
            "flow" to scanFlowStage
        )
        scanFlowStage = ScanFlowStage.WaitingForResult
        pendingScanLaunch = false
        scanViewModel.startScan(requiresSignature = false)
    }

    LaunchedEffect(scanViewModel, scannerClient, activity) {
        scanViewModel.uiEffects.collect { effect ->
            when (effect) {
                is ScanUiEffect.LaunchScanner -> {
                    val launchActivity = activity
                    if (launchActivity == null) {
                        scanViewModel.onScannerResult(ScannerResult.ScannerUnavailable)
                        return@collect
                    }
                    scannerClient.startScan(
                        activity = launchActivity,
                        pageLimit = effect.pageLimit,
                        onLaunchRequest = { request ->
                            scanLauncher.launch(
                                request,
                                ActivityOptionsCompat.makeCustomAnimation(context, 0, 0)
                            )
                        },
                        onFailure = { result, _ ->
                            scanViewModel.onScannerResult(result)
                        }
                    )
                }
            }
        }
    }

    LaunchedEffect(currentRoute) {
        DebugTimelineLogger.mark(
            "nav.route",
            "route" to currentRoute.orEmpty(),
            "scanState" to scanState.timelineName(),
            "preparing" to (preparingReviewTransition != null),
            "externalCover" to showExternalCaptureCover,
            "flow" to scanFlowStage,
            "renderApp" to renderAppScaffold
        )
        withFrameNanos { }
        DebugTimelineLogger.mark(
            "nav.route_first_frame",
            "route" to currentRoute.orEmpty()
        )
    }

    LaunchedEffect(currentRoute, scanState) {
        if (currentRoute !in topLevelRoutes || scanState !is ScanUiState.Idle) return@LaunchedEffect
        if (
            scanFlowStage != ScanFlowStage.Idle ||
            preparingReviewSource != null ||
            preparingReviewSessionId != null ||
            externalCaptureCoverVisible ||
            postScanExitCoverVisible ||
            pendingImportLaunch
        ) {
            DebugTimelineLogger.mark(
                "nav.top_level_stale_transition_clear",
                "route" to currentRoute.orEmpty(),
                "flow" to scanFlowStage,
                "preparing" to (preparingReviewSource != null),
                "postScanExitCover" to postScanExitCoverVisible
            )
        }
        scanFlowStage = ScanFlowStage.Idle
        externalCaptureCoverVisible = false
        pendingImportLaunch = false
        preparingReviewSource = null
        preparingReviewSessionId = null
        preparingReviewTookLong = false
        reviewHandoffPreview = null
        pendingPdfReviewPreview = null
        finalReviewContentReady = false
        finalReviewReady = false
        postScanExitCoverVisible = false
    }

    LaunchedEffect(scanFlowStage) {
        if (scanFlowStage == ScanFlowStage.Idle) return@LaunchedEffect
        DebugTimelineLogger.mark(
            "scan_flow.stage",
            "stage" to scanFlowStage,
            "route" to currentRoute.orEmpty()
        )
        withFrameNanos { }
        DebugTimelineLogger.mark(
            "scan_flow.first_frame",
            "stage" to scanFlowStage,
            "route" to currentRoute.orEmpty()
        )
    }

    LaunchedEffect(currentRoute) {
        documentMenuScrimVisible = false
        if (currentRoute != Routes.DOCUMENTS) {
            homeEmptyWelcomeVisible = false
        }
    }

    LaunchedEffect(finalReviewReady) {
        if (!finalReviewReady) return@LaunchedEffect
        delay(REVIEW_HANDOFF_CLEAR_AFTER_MILLIS)
        if (finalReviewReady) {
            scanFlowStage = ScanFlowStage.Idle
            clearPreparingReview()
        }
    }

    LaunchedEffect(preparingReviewTransition != null) {
        if (preparingReviewTransition == null) return@LaunchedEffect
        delay(PREPARING_REVIEW_LONG_DELAY_MILLIS)
        preparingReviewTookLong = true
    }

    DisposableEffect(lifecycleOwner, appLockState.appLockEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> appLockViewModel.onAppForegrounded()
                Lifecycle.Event.ON_STOP -> appLockViewModel.onAppBackgrounded(
                    externalScannerActive = currentScanState is ScanUiState.Scanning ||
                        currentScanState is ScanUiState.Saving,
                    configurationChangeInProgress = activity?.isChangingConfigurations == true
                )
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    BackHandler(enabled = startupState == StartupState.Loading || startupState == StartupState.Locked) {
        // App Lock owns navigation while locked; do not let Back move routes underneath it.
    }

    BackHandler(
        enabled = scanFlowActive ||
            preparingReviewTransition != null ||
            showExternalCaptureCover
    ) {
        // The scan/import commit is preparing a pending review. Keep navigation stable until it resolves.
    }

    BackHandler(
        enabled = shouldMoveTaskToBackOnTopLevelBack(
            currentRoute = currentRoute,
            preparingReviewTransitionActive = preparingReviewTransition != null,
            appLockInitializing = appLockState.isInitializing,
            appLocked = appLockState.isLocked
        )
    ) {
        activity?.moveTaskToBack(true)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .semantics { testTagsAsResourceId = true }
    ) {
        if (renderAppScaffold) {
            Scaffold(
                modifier = Modifier.alpha(if (hideAppScaffoldForScanFlow) 0f else 1f),
                bottomBar = {
                    if (renderBottomShellSlot) {
                        BottomShellSlot(
                            selectedDestination = bottomShellState.selectedDestination,
                            selectionChrome = documentSelectionChromeHost.chrome,
                            normalShellVisible = bottomShellState.visible,
                            enabled = bottomShellSlotEnabled,
                            scanEnabled = shouldEnableEmbeddedScanAction(
                                shellState = bottomShellState,
                                documentAcquisitionInProgress = documentAcquisitionInProgress
                            ),
                            showScanAction = shouldShowEmbeddedScanAction(
                                shellState = bottomShellState,
                                homeEmptyWelcomeVisible = homeEmptyWelcomeVisible,
                                isFoldersRootWithoutCustomFoldersVisible =
                                    shouldSuppressScanForFoldersRootWithoutCustomFolders(
                                        route = currentRoute,
                                        isFoldersRootWithoutCustomFoldersVisible =
                                            foldersRootWithoutCustomFoldersVisible
                                    )
                            ),
                            onDestinationClick = { route ->
                                if (route == Routes.FOLDERS && currentRoute == Routes.FOLDERS) {
                                    foldersTabReselectionVersion += 1
                                } else {
                                    navController.navigate(route) {
                                        popUpTo(Routes.DOCUMENTS) {
                                            inclusive = false
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            onScanClick = startScan,
                            onImportPdfClick = startImport,
                            importMenuDismissKey = currentRoute to documentAcquisitionInProgress,
                            modifier = Modifier
                                .then(
                                    if (bottomShellSlotEnabled) Modifier else Modifier.clearAndSetSemantics { }
                                )
                        )
                    }
                },
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                containerColor = MaterialTheme.colorScheme.background
            ) { shellPadding ->
                Box(modifier = Modifier.fillMaxSize()) {
                    if (startupState == StartupState.Loading) {
                        // Keep app content out of composition until App Lock and the welcome flag are known.
                    } else if (startupState == StartupState.Locked) {
                        AppLockGate(
                            isLocked = true,
                            authenticationPromptPending = appLockState.authenticationPromptPending,
                            onUnlockClick = {
                                val intent = context.createAppLockCredentialIntent() ?: return@AppLockGate
                                appLockViewModel.onAuthenticationPromptShown()
                                appUnlockLauncher.launch(intent)
                            }
                        )
                    } else {
                        BeamDocsAppNavHost(
                            navController = navController,
                            startDestination = if (startupState == StartupState.Welcome) {
                                Routes.WELCOME_VALUE
                            } else {
                                Routes.DOCUMENTS
                            },
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            shellPadding = shellPadding,
                            snackbarHostState = snackbarHostState,
                            onScanClick = startScan,
                            onImportPdfClick = startImport,
                            importPdfEnabled = !documentAcquisitionInProgress,
                            onHomeEmptyChanged = { isEmptyWelcomeVisible ->
                                homeEmptyWelcomeVisible = isEmptyWelcomeVisible
                            },
                            onFoldersRootWithoutCustomFoldersVisibleChanged = { isVisible ->
                                foldersRootWithoutCustomFoldersVisible = isVisible
                            },
                            onDocumentSelectionChromeChanged = onDocumentSelectionChromeChanged,
                            onAppLockConfirmed = { appLockViewModel.onUnlockSucceeded() },
                            onTrustedExternalActivityStarted = appLockViewModel::onTrustedExternalActivityStarted,
                            screenshotsAllowedForQa = screenshotsAllowedForQa,
                            onScreenshotsAllowedForQaChanged = { screenshotsAllowedForQa = it },
                            foldersTabReselectionVersion = foldersTabReselectionVersion,
                            onPostScanReviewSessionHandoffPreviewReady = { sessionId, bitmap, pageCount ->
                                if (preparingReviewTransition?.sessionId == sessionId) {
                                    if (reviewHandoffPreview == null) {
                                        DebugTimelineLogger.mark("nav.review_handoff.preview_ready")
                                        reviewHandoffPreview = ReviewHandoffPreview(
                                            bitmap = bitmap,
                                            pageCount = pageCount
                                        )
                                    } else {
                                        DebugTimelineLogger.mark("nav.review_handoff.preview_kept")
                                    }
                                }
                            },
                            onPostScanReviewSessionFinalContentReady = { contentReadySessionId ->
                                if (preparingReviewTransition?.sessionId == contentReadySessionId) {
                                    DebugTimelineLogger.mark("nav.review_handoff.final_content_ready")
                                    finalReviewContentReady = true
                                }
                            },
                            onPostScanReviewSessionReady = { readySessionId ->
                                if (preparingReviewTransition?.sessionId == readySessionId) {
                                    DebugTimelineLogger.mark("nav.review_handoff.final_ready")
                                    finalReviewReady = true
                                }
                            },
                            onPostScanReviewExitStarted = {
                                DebugTimelineLogger.mark("nav.postscan_exit.started")
                                postScanExitCoverVisible = true
                            },
                            onPostScanReviewExitCancelled = {
                                DebugTimelineLogger.mark("nav.postscan_exit.cancelled")
                                postScanExitCoverVisible = false
                            },
                            onPostScanReviewFinished = {
                                DebugTimelineLogger.mark("nav.review_handoff.review_finished")
                                postScanExitCoverVisible = true
                            },
                            onDocumentsFirstFrame = {
                                if (postScanExitCoverVisible) {
                                    DebugTimelineLogger.mark("nav.postscan_exit.home_first_frame")
                                    postScanExitCoverVisible = false
                                    scanFlowStage = ScanFlowStage.Idle
                                    clearPreparingReview()
                                }
                            },
                            onDocumentMenuExpandedChange = { expanded ->
                                documentMenuScrimVisible = expanded
                            },
                            onWelcomeBack = { activity?.moveTaskToBack(true) }
                        )
                    }
                }
            }
            if (
                documentMenuScrimVisible &&
                startupState != StartupState.Loading &&
                startupState != StartupState.Locked
            ) {
                DocumentMenuScrimOverlay()
            }
        }
        if (scanFlowActive) {
            ScanFlowShell(
                stage = scanFlowStage,
                handoffPreview = reviewHandoffPreview,
                reviewPreparationMessage = reviewPreparationMessage,
                finalReviewReady = finalReviewReady
            )
        } else {
            if (showExternalCaptureCover) {
                ExternalCaptureCover()
            }
            preparingReviewTransition?.let { transition ->
                PreparingReviewOverlay(transition = transition)
            }
        }
        if (postScanExitCoverVisible) {
            PostScanExitCover()
        }
    }
}

@Composable
private fun DocumentMenuScrimOverlay() {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.40f))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {}
            )
    )
}

internal fun shouldMoveTaskToBackOnTopLevelBack(
    currentRoute: String?,
    preparingReviewTransitionActive: Boolean,
    appLockInitializing: Boolean,
    appLocked: Boolean,
    routes: Set<String> = topLevelRoutes
): Boolean =
    !preparingReviewTransitionActive &&
        !appLockInitializing &&
        !appLocked &&
        currentRoute in routes &&
        currentRoute != Routes.DOCUMENTS

internal fun shouldEnableEmbeddedScanAction(
    shellState: BottomShellState,
    documentAcquisitionInProgress: Boolean
): Boolean =
    shellState.visible &&
        shellState.scanEnabled &&
        !documentAcquisitionInProgress

internal fun shouldShowEmbeddedScanAction(
    shellState: BottomShellState,
    homeEmptyWelcomeVisible: Boolean,
    isFoldersRootWithoutCustomFoldersVisible: Boolean = false
): Boolean =
    shellState.visible &&
        !homeEmptyWelcomeVisible &&
        !isFoldersRootWithoutCustomFoldersVisible

internal fun shouldSuppressScanForFoldersRootWithoutCustomFolders(
    route: String?,
    isFoldersRootWithoutCustomFoldersVisible: Boolean?
): Boolean =
    route == Routes.FOLDERS && isFoldersRootWithoutCustomFoldersVisible != false

private const val PDF_MIME_TYPE = "application/pdf"
private const val PREPARING_REVIEW_LONG_DELAY_MILLIS = 9_000L
private const val REVIEW_HANDOFF_FADE_OUT_MILLIS = 220
private const val REVIEW_HANDOFF_CLEAR_AFTER_MILLIS = REVIEW_HANDOFF_FADE_OUT_MILLIS + 80L
private const val REVIEW_HANDOFF_TARGET_WIDTH_PX = POST_SCAN_PREVIEW_RENDER_WIDTH
private const val PDF_RENDERER_WARMUP_FILE_NAME = "beamdocs_pdf_renderer_warmup.pdf"

@Volatile
private var pdfRendererPrewarmed = false

@Volatile
private var preSaveHeaderRecognizerPrewarmed = false

private enum class PreparingReviewSource {
    Scan,
    Import
}

private data class PreparingReviewTransition(
    val sessionId: String? = null,
    val source: PreparingReviewSource,
    val tookLong: Boolean = false
)

private data class ReviewHandoffPreview(
    val bitmap: Bitmap,
    val pageCount: Int
)

private data class PendingPdfReviewPreview(
    val uri: OperationalUri,
    val pageCount: Int
)

private fun ScanUiState.timelineName(): String = when (this) {
    ScanUiState.Idle -> "Idle"
    ScanUiState.Scanning -> "Scanning"
    ScanUiState.Saving -> "Saving"
    is ScanUiState.ReviewSessionReady -> "ReviewSessionReady"
    is ScanUiState.ImportReviewSessionReady -> "ImportReviewSessionReady"
    ScanUiState.Cancelled -> "Cancelled"
    is ScanUiState.Error -> "Error"
}

private suspend fun renderFirstPdfPageForHandoff(
    context: Context,
    uri: OperationalUri
): Bitmap? = withContext(Dispatchers.IO) {
    try {
        context.contentResolver.openFileDescriptor(uri.unwrapForOperation(), "r")?.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                if (renderer.pageCount <= 0) return@withContext null
                renderer.openPage(0).use { page ->
                    val width = REVIEW_HANDOFF_TARGET_WIDTH_PX
                    val height = (width.toFloat() / page.width * page.height).toInt().coerceAtLeast(1)
                    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            }
        }
    } catch (e: Exception) {
        null
    }
}

private suspend fun prewarmPdfRenderer(context: Context) = withContext(Dispatchers.IO) {
    if (pdfRendererPrewarmed) return@withContext
    runCatching {
        val warmupFile = File(context.cacheDir, PDF_RENDERER_WARMUP_FILE_NAME)
        writeWarmupPdf(warmupFile)
        ParcelFileDescriptor.open(warmupFile, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                if (renderer.pageCount > 0) {
                    renderer.openPage(0).use { page ->
                        val bitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap.recycle()
                    }
                }
            }
        }
        warmupFile.delete()
        pdfRendererPrewarmed = true
    }
}

private suspend fun prewarmPreSaveHeaderRecognizer(context: Context) {
    if (preSaveHeaderRecognizerPrewarmed) return
    val recognizer = EntryPointAccessors.fromApplication(
        context,
        PreSaveHeaderRecognizerEntryPoint::class.java
    ).preSaveHeaderRecognizer()
    recognizer.prewarm()
    preSaveHeaderRecognizerPrewarmed = true
}

@EntryPoint
@InstallIn(SingletonComponent::class)
private interface PreSaveHeaderRecognizerEntryPoint {
    fun preSaveHeaderRecognizer(): PreSaveHeaderRecognizer
}

@EntryPoint
@InstallIn(SingletonComponent::class)
private interface SignedCopyShareEntryPoint {
    fun documentsRepository(): DocumentsRepository
}

private fun writeWarmupPdf(file: File) {
    val document = PdfDocument()
    try {
        val pageInfo = PdfDocument.PageInfo.Builder(1, 1, 1).create()
        val page = document.startPage(pageInfo)
        document.finishPage(page)
        file.outputStream().use(document::writeTo)
    } finally {
        document.close()
    }
}

@Composable
private fun ScanFlowShell(
    stage: ScanFlowStage,
    handoffPreview: ReviewHandoffPreview?,
    reviewPreparationMessage: String,
    finalReviewReady: Boolean
) {
    val interactionSource = remember { MutableInteractionSource() }
    val message = when {
        stage.isReviewHandoffStage() && handoffPreview == null -> reviewPreparationMessage
        else -> when (scanFlowShellMessage(stage)) {
            ScanFlowShellMessage.ScannerLoading -> stringResource(R.string.scanner_loading)
            null -> null
        }
    }
    val handoffSurfacePreview = handoffPreview

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {}
            ),
    ) {
        when {
            stage.isReviewHandoffStage() && handoffSurfacePreview != null -> {
                val preview = handoffSurfacePreview
                AnimatedVisibility(
                    visible = !finalReviewReady,
                    enter = EnterTransition.None,
                    exit = fadeOut(animationSpec = tween(REVIEW_HANDOFF_FADE_OUT_MILLIS))
                ) {
                    ReviewLikeHandoffSurface(preview = preview)
                }
            }
            !finalReviewReady -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    if (message != null) {
                        CenteredScanFlowMessage(message = message)
                    }
                }
            }
        }
    }
}

private fun ScanFlowStage.isReviewHandoffStage(): Boolean =
    this == ScanFlowStage.PreparingReview ||
        this == ScanFlowStage.ReviewRouteLoading

@Composable
private fun ReviewLikeHandoffSurface(
    preview: ReviewHandoffPreview
) {
    PostScanReviewHandoffSurface(
        bitmap = preview.bitmap,
        pageCount = preview.pageCount,
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun CenteredScanFlowMessage(
    message: String
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .padding(BeamUi.space24)
                .widthIn(max = 360.dp)
        ) {
            Column(
                modifier = Modifier.padding(BeamUi.space24),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(modifier = Modifier.size(BeamUi.iconLg))
                Spacer(Modifier.height(BeamUi.space16))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun ExternalCaptureCover() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    )
}

@Composable
private fun PostScanExitCover() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    )
}

@Composable
private fun PreparingReviewOverlay(
    transition: PreparingReviewTransition
) {
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.Center
    ) {
        if (transition.tookLong) {
            CenteredScanFlowMessage(message = stringResource(R.string.preparing_review_taking_longer))
        }
    }
}
