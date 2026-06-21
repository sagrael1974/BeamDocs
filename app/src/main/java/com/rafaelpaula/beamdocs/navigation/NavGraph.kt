package com.rafaelpaula.beamdocs.navigation

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.security.AppLockGate
import com.rafaelpaula.beamdocs.core.security.AppLockViewModel
import com.rafaelpaula.beamdocs.core.security.SecureWindowForRoute
import com.rafaelpaula.beamdocs.core.security.createAppLockCredentialIntent
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.scanner.ui.ScanUiState
import com.rafaelpaula.beamdocs.scanner.ui.ScanViewModel
import com.rafaelpaula.beamdocs.scanner.ui.toActionRes
import com.rafaelpaula.beamdocs.scanner.ui.toMessageRes
import com.rafaelpaula.beamdocs.scanner.ui.toPaywallSource
import kotlinx.coroutines.delay

@Composable
fun NavGraph(
    scanViewModel: ScanViewModel = hiltViewModel(),
    appLockViewModel: AppLockViewModel = hiltViewModel()
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val activity = context as? Activity
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scanState by scanViewModel.uiState.collectAsStateWithLifecycle()
    val currentScanState by rememberUpdatedState(scanState)
    val appLockState by appLockViewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var screenshotsAllowedForQa by remember { mutableStateOf(false) }
    SecureWindowForRoute(
        route = currentRoute,
        appLockEnabled = appLockState.appLockEnabled,
        screenshotsAllowedForQa = screenshotsAllowedForQa
    )
    val showShell = currentRoute in topLevelRoutes
    val showScanFab = currentRoute in scanFabRoutes
    var showHomeEmptyScanPulse by remember { mutableStateOf(false) }
    var externalCaptureCoverVisible by rememberSaveable { mutableStateOf(false) }
    var scanFlowStage by rememberSaveable { mutableStateOf(ScanFlowStage.Idle) }
    var pendingScanLaunch by remember { mutableStateOf(false) }
    var preparingReviewSource by rememberSaveable { mutableStateOf<PreparingReviewSource?>(null) }
    var preparingReviewSessionId by rememberSaveable { mutableStateOf<String?>(null) }
    var preparingReviewTookLong by rememberSaveable { mutableStateOf(false) }
    val preparingReviewTransition = preparingReviewSource?.let { source ->
        PreparingReviewTransition(
            sessionId = preparingReviewSessionId,
            source = source,
            tookLong = preparingReviewTookLong
        )
    }
    val showExternalCaptureCover = externalCaptureCoverVisible && preparingReviewTransition == null
    val scanFlowActive = scanFlowStage != ScanFlowStage.Idle
    val onPostScanRoute = currentRoute == Routes.POST_SCAN_REVIEW ||
        currentRoute == Routes.POST_SCAN_REVIEW_SESSION
    val renderAppScaffold = !scanFlowActive || onPostScanRoute
    val clearPreparingReview = {
        DebugTimelineLogger.mark("nav.preparing_review.clear")
        preparingReviewSource = null
        preparingReviewSessionId = null
        preparingReviewTookLong = false
    }
    val beginPreparingReview = { source: PreparingReviewSource, sessionId: String? ->
        DebugTimelineLogger.mark(
            "nav.preparing_review.begin",
            "source" to source,
            "sessionIdKnown" to (sessionId != null)
        )
        if (source == PreparingReviewSource.Scan) {
            scanFlowStage = ScanFlowStage.PreparingReview
        }
        externalCaptureCoverVisible = false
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
        externalCaptureCoverVisible = false
        if (result.resultCode == Activity.RESULT_OK) {
            scanFlowStage = ScanFlowStage.PreparingReview
            beginPreparingReview(PreparingReviewSource.Scan, null)
        } else {
            scanFlowStage = ScanFlowStage.Idle
        }
        scanViewModel.handleScanResult(result.resultCode, result.data)
    }
    val importPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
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

    val startScan = {
        DebugTimelineLogger.mark(
            "scanner.scan_click",
            "route" to currentRoute.orEmpty()
        )
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scanFlowStage = ScanFlowStage.LaunchingScanner
        externalCaptureCoverVisible = false
        pendingScanLaunch = true
    }
    val startImport = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
        scanViewModel.startScan(context as Activity, scanLauncher, requiresSignature = false)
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

    BackHandler(enabled = appLockState.isInitializing || appLockState.isLocked) {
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
        enabled = preparingReviewTransition == null &&
            !appLockState.isInitializing &&
            !appLockState.isLocked &&
            currentRoute in topLevelRoutes &&
            currentRoute != Routes.DOCUMENTS
    ) {
        navController.navigate(Routes.DOCUMENTS) {
            popUpTo(Routes.DOCUMENTS) { inclusive = false }
            launchSingleTop = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (renderAppScaffold) {
            Scaffold(
                bottomBar = {
                    if (showShell && !appLockState.isInitializing && !appLockState.isLocked) {
                        BeamDocsBottomNavigation(
                            currentRoute = currentRoute,
                            onDestinationClick = { route ->
                                navController.navigate(route) {
                                    popUpTo(Routes.DOCUMENTS) { inclusive = false }
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                },
                floatingActionButton = {
                    if (showScanFab && !appLockState.isInitializing && !appLockState.isLocked) {
                        BeamDocsScanFab(
                            onClick = startScan,
                            pulse = currentRoute == Routes.DOCUMENTS && showHomeEmptyScanPulse,
                            modifier = Modifier.offset(y = -BeamUi.space24)
                        )
                    }
                },
                floatingActionButtonPosition = FabPosition.End,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                containerColor = MaterialTheme.colorScheme.background
            ) { shellPadding ->
                Box(modifier = Modifier.fillMaxSize()) {
                    if (appLockState.isInitializing) {
                        // Keep app content out of composition until the persisted App Lock setting is known.
                    } else if (appLockState.isLocked) {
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
                            shellPadding = shellPadding,
                            snackbarHostState = snackbarHostState,
                            onScanClick = startScan,
                            onImportPdfClick = startImport,
                            onHomeEmptyChanged = { showHomeEmptyScanPulse = it },
                            onAppLockConfirmed = { appLockViewModel.onUnlockSucceeded() },
                            onTrustedExternalActivityStarted = appLockViewModel::onTrustedExternalActivityStarted,
                            screenshotsAllowedForQa = screenshotsAllowedForQa,
                            onScreenshotsAllowedForQaChanged = { screenshotsAllowedForQa = it },
                            onPostScanReviewSessionReady = { readySessionId ->
                                if (preparingReviewTransition?.sessionId == readySessionId) {
                                    scanFlowStage = ScanFlowStage.Idle
                                    clearPreparingReview()
                                }
                            }
                        )
                    }
                }
            }
        }
        if (scanFlowActive) {
            ScanFlowShell(stage = scanFlowStage)
        } else {
            if (showExternalCaptureCover) {
                ExternalCaptureCover()
            }
            preparingReviewTransition?.let { transition ->
                PreparingReviewOverlay(transition = transition)
            }
        }
    }
}

private const val PDF_MIME_TYPE = "application/pdf"
private const val PREPARING_REVIEW_LONG_DELAY_MILLIS = 9_000L

private enum class PreparingReviewSource {
    Scan,
    Import
}

private enum class ScanFlowStage {
    Idle,
    LaunchingScanner,
    WaitingForResult,
    PreparingReview,
    ReviewRouteLoading
}

private data class PreparingReviewTransition(
    val sessionId: String? = null,
    val source: PreparingReviewSource,
    val tookLong: Boolean = false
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

@Composable
private fun ScanFlowShell(
    stage: ScanFlowStage
) {
    val interactionSource = remember { MutableInteractionSource() }
    val message = when (stage) {
        ScanFlowStage.Idle -> null
        ScanFlowStage.LaunchingScanner,
        ScanFlowStage.WaitingForResult -> stringResource(R.string.scanner_loading)
        ScanFlowStage.PreparingReview,
        ScanFlowStage.ReviewRouteLoading -> stringResource(R.string.preparing_review_scan)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {}
            ),
    ) {
        if (message != null) {
            if (stage == ScanFlowStage.PreparingReview || stage == ScanFlowStage.ReviewRouteLoading) {
                ScanReviewLoadingShell(message = message)
            } else {
                CenteredScanFlowMessage(message = message)
            }
        }
    }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScanReviewLoadingShell(
    message: String
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(R.string.post_scan_review_short_title))
                },
                navigationIcon = {
                    Spacer(Modifier.size(48.dp))
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = BeamUi.space24, vertical = BeamUi.space8),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(BeamUi.Preview.postScanHeight)
                        .padding(BeamUi.space24),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(BeamUi.iconLg))
                }
            }
            Text(
                text = message,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            LoadingBarPlaceholder(fraction = 0.82f)
            LoadingBarPlaceholder(fraction = 1f)
            LoadingBarPlaceholder(fraction = 0.62f)
        }
    }
}

@Composable
private fun LoadingBarPlaceholder(
    fraction: Float
) {
    Box(
        modifier = Modifier
            .fillMaxWidth(fraction)
            .height(14.dp)
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small
            )
    )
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
private fun PreparingReviewOverlay(
    transition: PreparingReviewTransition
) {
    val interactionSource = remember { MutableInteractionSource() }
    val message = when {
        transition.tookLong -> stringResource(R.string.preparing_review_taking_longer)
        transition.source == PreparingReviewSource.Import -> stringResource(R.string.preparing_review_import)
        else -> stringResource(R.string.preparing_review_scan)
    }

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
        Card(
            modifier = Modifier
                .padding(BeamUi.space24)
                .widthIn(max = 360.dp)
        ) {
            Column(
                modifier = Modifier.padding(BeamUi.space24),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (transition.tookLong) {
                    CircularProgressIndicator(modifier = Modifier.size(BeamUi.iconLg))
                    Spacer(Modifier.height(BeamUi.space16))
                }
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
