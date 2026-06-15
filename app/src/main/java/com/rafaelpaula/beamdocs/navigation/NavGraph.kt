package com.rafaelpaula.beamdocs.navigation

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.FabPosition
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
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
    SecureWindowForRoute(
        route = currentRoute,
        appLockEnabled = appLockState.appLockEnabled
    )
    val showShell = currentRoute in topLevelRoutes
    val showScanFab = currentRoute in scanFabRoutes
    var showHomeEmptyScanPulse by remember { mutableStateOf(false) }
    val scanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        scanViewModel.handleScanResult(result.resultCode, result.data)
    }
    val importPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { scanViewModel.importPdf(OperationalUri.from(it)) }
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
            is ScanUiState.Success -> {
                scanViewModel.resetState()
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                navController.navigate(Routes.postScanReview(state.documentId)) {
                    popUpTo(Routes.DOCUMENTS) { inclusive = false }
                    launchSingleTop = true
                }
                snackbarHostState.showSnackbar(context.getString(R.string.scan_ready_to_review))
            }
            is ScanUiState.ImportSuccess -> {
                scanViewModel.resetState()
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                navController.navigate(Routes.postScanReview(state.documentId)) {
                    popUpTo(Routes.DOCUMENTS) { inclusive = false }
                    launchSingleTop = true
                }
                snackbarHostState.showSnackbar(context.getString(R.string.import_ready_to_review))
            }
            is ScanUiState.Error -> {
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
            else -> Unit
        }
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

    BackHandler(enabled = !appLockState.isInitializing && !appLockState.isLocked && currentRoute in topLevelRoutes && currentRoute != Routes.DOCUMENTS) {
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
                    showShell = showShell,
                    shellPadding = shellPadding,
                    scanState = scanState,
                    snackbarHostState = snackbarHostState,
                    onScanClick = startScan,
                    onImportPdfClick = startImport,
                    onHomeEmptyChanged = { showHomeEmptyScanPulse = it },
                    onAppLockConfirmed = { appLockViewModel.onUnlockSucceeded() },
                    onTrustedExternalActivityStarted = appLockViewModel::onTrustedExternalActivityStarted
                )
            }
        }
    }
}

private const val PDF_MIME_TYPE = "application/pdf"
