package com.rafaelpaula.beamdocs.navigation

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FabPosition
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
    var preparingReviewSource by rememberSaveable { mutableStateOf<PreparingReviewSource?>(null) }
    var preparingReviewDocumentId by rememberSaveable { mutableStateOf<Long?>(null) }
    var preparingReviewTookLong by rememberSaveable { mutableStateOf(false) }
    val preparingReviewTransition = preparingReviewSource?.let { source ->
        PreparingReviewTransition(
            documentId = preparingReviewDocumentId,
            source = source,
            tookLong = preparingReviewTookLong
        )
    }
    val showExternalCaptureCover = externalCaptureCoverVisible && preparingReviewTransition == null
    val clearPreparingReview = {
        preparingReviewSource = null
        preparingReviewDocumentId = null
        preparingReviewTookLong = false
    }
    val beginPreparingReview = { source: PreparingReviewSource, documentId: Long? ->
        externalCaptureCoverVisible = false
        preparingReviewSource = source
        preparingReviewDocumentId = documentId
        preparingReviewTookLong = false
    }
    val scanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        externalCaptureCoverVisible = false
        if (result.resultCode == Activity.RESULT_OK) {
            beginPreparingReview(PreparingReviewSource.Scan, null)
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
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        scanViewModel.startScan(context as Activity, scanLauncher, requiresSignature = false)
    }
    val startImport = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        importPdfLauncher.launch(arrayOf(PDF_MIME_TYPE))
    }

    LaunchedEffect(scanState) {
        when (val state = scanState) {
            is ScanUiState.Idle -> {
                externalCaptureCoverVisible = false
            }
            is ScanUiState.Scanning -> {
                if (preparingReviewTransition == null) {
                    externalCaptureCoverVisible = true
                }
            }
            is ScanUiState.Saving -> {
                if (preparingReviewTransition == null) {
                    beginPreparingReview(preparingReviewSource ?: PreparingReviewSource.Scan, null)
                }
            }
            is ScanUiState.Success -> {
                beginPreparingReview(preparingReviewSource ?: PreparingReviewSource.Scan, state.documentId)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                navController.navigate(Routes.postScanReview(state.documentId)) {
                    popUpTo(Routes.DOCUMENTS) { inclusive = false }
                    launchSingleTop = true
                }
                scanViewModel.resetState()
                snackbarHostState.showSnackbar(context.getString(R.string.scan_ready_to_review))
            }
            is ScanUiState.ImportSuccess -> {
                beginPreparingReview(PreparingReviewSource.Import, state.documentId)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                navController.navigate(Routes.postScanReview(state.documentId)) {
                    popUpTo(Routes.DOCUMENTS) { inclusive = false }
                    launchSingleTop = true
                }
                scanViewModel.resetState()
                snackbarHostState.showSnackbar(context.getString(R.string.import_ready_to_review))
            }
            is ScanUiState.Error -> {
                externalCaptureCoverVisible = false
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
                clearPreparingReview()
                scanViewModel.resetState()
            }
            else -> Unit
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

    BackHandler(enabled = appLockState.isInitializing || appLockState.isLocked) {
        // App Lock owns navigation while locked; do not let Back move routes underneath it.
    }

    BackHandler(enabled = preparingReviewTransition != null || showExternalCaptureCover) {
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
                    onPostScanReviewReady = { readyDocumentId ->
                        if (preparingReviewTransition?.documentId == readyDocumentId) {
                            clearPreparingReview()
                        }
                    }
                )
            }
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

private data class PreparingReviewTransition(
    val documentId: Long? = null,
    val source: PreparingReviewSource,
    val tookLong: Boolean = false
)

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
