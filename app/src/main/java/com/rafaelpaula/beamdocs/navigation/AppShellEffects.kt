package com.rafaelpaula.beamdocs.navigation

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rafaelpaula.beamdocs.core.security.AppLockUiState
import com.rafaelpaula.beamdocs.core.security.AppLockViewModel
import com.rafaelpaula.beamdocs.scanner.ui.ScanUiState

/**
 * Everything the lock takes down when it engages. The gate replaces the app,
 * so no transition and no scan-flow cover may outlive it: an acquisition that
 * lands while the lock arms would otherwise keep painting over the gate, and
 * its result is unreachable anyway.
 */
internal fun clearTransientStateForAppLock(
    documentTransitionCoordinator: DocumentTransitionCoordinator,
    scanFlow: ScanFlowUiState
) {
    documentTransitionCoordinator.clearForAppLock()
    scanFlow.resetToIdle()
}

/**
 * Foreground/background transitions for App Lock. A backgrounding caused by the
 * external scanner or a configuration change must not arm the lock.
 */
@Composable
internal fun AppLockLifecycleEffect(
    documentTransitionCoordinator: DocumentTransitionCoordinator,
    appLockViewModel: AppLockViewModel,
    appLockState: AppLockUiState,
    scanState: ScanUiState,
    scanFlow: ScanFlowUiState
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentScanState by rememberUpdatedState(scanState)
    LaunchedEffect(appLockState.isLocked) {
        if (appLockState.isLocked) {
            clearTransientStateForAppLock(
                documentTransitionCoordinator = documentTransitionCoordinator,
                scanFlow = scanFlow
            )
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
}

/** Back is owned by the shell while the app is locked or acquiring a document. */
@Composable
internal fun ShellBackHandlers(
    scanFlow: ScanFlowUiState,
    startupState: StartupState,
    appLockState: AppLockUiState,
    currentRoute: String?
) {
    val activity = LocalActivity.current

    BackHandler(enabled = startupState == StartupState.Loading || startupState == StartupState.Locked) {
        // App Lock owns navigation while locked; do not let Back move routes underneath it.
    }

    BackHandler(
        enabled = !scanFlow.slowImportReviewExposed && (scanFlow.active ||
            scanFlow.preparingReviewTransition != null ||
            scanFlow.showExternalCaptureCover)
    ) {
        // The scan/import commit is preparing a pending review. Keep navigation stable until it resolves.
    }

    BackHandler(
        enabled = shouldMoveTaskToBackOnTopLevelBack(
            currentRoute = currentRoute,
            preparingReviewTransitionActive = scanFlow.preparingReviewTransition != null,
            appLockInitializing = appLockState.isInitializing,
            appLocked = appLockState.isLocked
        )
    ) {
        activity?.moveTaskToBack(true)
    }
}
