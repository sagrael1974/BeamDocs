package com.rafaelpaula.beamdocs.navigation

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.security.AppLockUiState
import com.rafaelpaula.beamdocs.core.security.AppLockViewModel
import com.rafaelpaula.beamdocs.documents.ui.contract.rememberShareManager
import com.rafaelpaula.beamdocs.documents.ui.contract.toShareableDocument
import com.rafaelpaula.beamdocs.scanner.ui.ScanUiState
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.filterNotNull

/**
 * The signing surface is torn down by the navigation that follows a save, so the
 * confirmation rides across as a one-shot and is rendered here, on the shell's
 * snackbar host, which outlives every destination.
 */
@Composable
internal fun SignedCopyToastEffect(
    documentTransitionCoordinator: DocumentTransitionCoordinator,
    snackbarHostState: SnackbarHostState
) {
    val context = LocalContext.current
    val resources by rememberUpdatedState(LocalResources.current)
    val signedCopyShareManager = rememberShareManager(context)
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
                    message = resources.getString(R.string.signature_success_title),
                    actionLabel = resources.getString(R.string.share_signed_copy),
                    duration = SnackbarDuration.Long
                )
                if (result != SnackbarResult.ActionPerformed) return@collect
                val repository = EntryPointAccessors.fromApplication(
                    context,
                    SignedCopyShareEntryPoint::class.java
                ).documentsRepository()
                val document = repository.getDocument(documentId) ?: return@collect
                val shareable = document.toShareableDocument() ?: return@collect
                val intent = signedCopyShareManager.buildShareIntent(
                    shareable,
                    awaitPrepared = true
                ) ?: return@collect
                try {
                    context.startActivity(Intent.createChooser(intent, null))
                } catch (_: ActivityNotFoundException) {
                    snackbarHostState.showSnackbar(resources.getString(R.string.error_share_no_app))
                } catch (_: Exception) {
                    snackbarHostState.showSnackbar(resources.getString(R.string.error_share_no_app))
                }
            }
    }
}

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
    val activity = LocalContext.current as? Activity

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
