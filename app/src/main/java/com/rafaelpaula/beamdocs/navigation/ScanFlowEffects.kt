package com.rafaelpaula.beamdocs.navigation

import android.app.Activity
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.core.app.ActivityOptionsCompat
import androidx.navigation.NavHostController
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import com.rafaelpaula.beamdocs.scanner.ui.ScanUiEffect
import com.rafaelpaula.beamdocs.scanner.ui.ScanUiState
import com.rafaelpaula.beamdocs.scanner.ui.ScanViewModel
import com.rafaelpaula.beamdocs.scanner.ui.toActionRes
import com.rafaelpaula.beamdocs.scanner.ui.toMessageRes
import com.rafaelpaula.beamdocs.scanner.ui.toPaywallSource
import kotlinx.coroutines.delay

/**
 * Turns every scanner/import state into shell state: which cover is up, which
 * stage the flow is in, and the navigation into post-scan review.
 */
@Composable
internal fun ScanStateEffect(
    scanFlow: ScanFlowUiState,
    scanState: ScanUiState,
    scanViewModel: ScanViewModel,
    navController: NavHostController,
    snackbarHostState: SnackbarHostState,
    currentRoute: String?
) {
    val context = LocalContext.current
    val resources by rememberUpdatedState(LocalResources.current)
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(scanState) {
        DebugTimelineLogger.mark(
            "scanner.scan_state",
            "state" to scanState.timelineName(),
            "route" to currentRoute.orEmpty(),
            "preparing" to (scanFlow.preparingReviewTransition != null),
            "externalCover" to scanFlow.showExternalCaptureCover
        )
        when (val state = scanState) {
            is ScanUiState.Idle -> {
                scanFlow.externalCaptureCoverVisible = false
                if (scanFlow.preparingReviewTransition == null) {
                    scanFlow.pendingImportLaunch = false
                }
            }
            is ScanUiState.Scanning -> {
                if (scanFlow.stage == ScanFlowStage.LaunchingScanner) {
                    scanFlow.stage = ScanFlowStage.WaitingForResult
                }
                if (scanFlow.preparingReviewTransition == null && !scanFlow.active) {
                    scanFlow.externalCaptureCoverVisible = true
                }
            }
            is ScanUiState.Saving -> {
                scanFlow.stage = ScanFlowStage.PreparingReview
                if (scanFlow.preparingReviewTransition == null) {
                    scanFlow.beginPreparingReview(scanFlow.preparingReviewSource ?: PreparingReviewSource.Scan, null)
                }
            }
            is ScanUiState.ReviewSessionReady -> {
                scanFlow.stage = ScanFlowStage.ReviewRouteLoading
                scanFlow.beginPreparingReview(PreparingReviewSource.Scan, state.sessionId)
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
            }
            is ScanUiState.ImportReviewSessionReady -> {
                scanFlow.stage = ScanFlowStage.ReviewRouteLoading
                scanFlow.beginPreparingReview(PreparingReviewSource.Import, state.sessionId)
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
            }
            is ScanUiState.Error -> {
                scanFlow.externalCaptureCoverVisible = false
                scanFlow.stage = ScanFlowStage.Idle
                scanFlow.handoffPreview = null
                scanFlow.pendingPdfPreview = null
                scanFlow.finalContentReady = false
                scanFlow.finalReady = false
                scanFlow.clearPreparingReview()
                val result = snackbarHostState.showSnackbar(
                    message = resources.getString(state.error.toMessageRes()),
                    actionLabel = state.error.toActionRes()?.let(resources::getString)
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
                scanFlow.externalCaptureCoverVisible = false
                scanFlow.stage = ScanFlowStage.Idle
                scanFlow.handoffPreview = null
                scanFlow.pendingPdfPreview = null
                scanFlow.finalContentReady = false
                scanFlow.finalReady = false
                scanFlow.clearPreparingReview()
                scanViewModel.resetState()
            }
            else -> Unit
        }
    }
}

/**
 * Launches the external scanner. The launch is deferred by one frame so the
 * cover is on screen before the activity transition starts.
 */
@Composable
internal fun ScannerLaunchEffects(
    scanFlow: ScanFlowUiState,
    scanViewModel: ScanViewModel,
    launchers: ScanFlowLaunchers,
    currentRoute: String?,
    onTrustedExternalActivityStarted: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scannerClient = launchers.scannerClient
    // Held, not captured: the collector below outlives the composition that supplied it.
    val startTrustedExternalActivity by rememberUpdatedState(onTrustedExternalActivityStarted)

    LaunchedEffect(scanFlow.pendingScanLaunch) {
        if (!scanFlow.pendingScanLaunch) return@LaunchedEffect
        withFrameNanos { }
        DebugTimelineLogger.mark(
            "scanner.launch_after_frame",
            "route" to currentRoute.orEmpty(),
            "flow" to scanFlow.stage
        )
        scanFlow.stage = ScanFlowStage.WaitingForResult
        scanFlow.pendingScanLaunch = false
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
                            // The scanner is the user's own next step inside the scan, not a
                            // departure from the app - the same reason the PDF picker, share
                            // and print are trusted. Without this the lock arms as soon as the
                            // scanner takes the foreground, and the finished scan comes back
                            // behind a lock screen with nothing left to save.
                            launchScannerTrusted(
                                launch = {
                                    launchers.scanLauncher.launch(
                                        request,
                                        ActivityOptionsCompat.makeCustomAnimation(context, 0, 0)
                                    )
                                },
                                onLaunched = { startTrustedExternalActivity() }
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
}

/**
 * Route-driven bookkeeping: timeline marks, clearing a transition that a
 * top-level route made stale, and the delayed handoff/"taking long" states.
 */
@Composable
internal fun ShellRouteEffects(
    scanFlow: ScanFlowUiState,
    shell: AppShellUiState,
    scanState: ScanUiState,
    currentRoute: String?,
    renderAppScaffold: Boolean
) {
    LaunchedEffect(currentRoute) {
        DebugTimelineLogger.mark(
            "nav.route",
            "route" to currentRoute.orEmpty(),
            "scanState" to scanState.timelineName(),
            "preparing" to (scanFlow.preparingReviewTransition != null),
            "externalCover" to scanFlow.showExternalCaptureCover,
            "flow" to scanFlow.stage,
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
        if (scanFlow.hasPendingTransition) {
            DebugTimelineLogger.mark(
                "nav.top_level_stale_transition_clear",
                "route" to currentRoute.orEmpty(),
                "flow" to scanFlow.stage,
                "preparing" to (scanFlow.preparingReviewSource != null),
                "postScanExitCover" to scanFlow.postScanExitCoverVisible
            )
        }
        scanFlow.resetToIdle(
            keepPostScanExitCover = shouldKeepPostScanExitCover(
                route = currentRoute,
                postScanExitCoverVisible = scanFlow.postScanExitCoverVisible
            )
        )
    }

    LaunchedEffect(scanFlow.postScanExitCoverVisible) {
        if (!scanFlow.postScanExitCoverVisible) return@LaunchedEffect
        delay(POST_SCAN_EXIT_COVER_TIMEOUT_MILLIS)
        if (!scanFlow.postScanExitCoverVisible) return@LaunchedEffect
        DebugTimelineLogger.mark(
            "nav.postscan_exit.timeout",
            "route" to currentRoute.orEmpty()
        )
        scanFlow.postScanExitCoverVisible = false
    }

    LaunchedEffect(scanFlow.stage) {
        if (scanFlow.stage == ScanFlowStage.Idle) return@LaunchedEffect
        DebugTimelineLogger.mark(
            "scan_flow.stage",
            "stage" to scanFlow.stage,
            "route" to currentRoute.orEmpty()
        )
        withFrameNanos { }
        DebugTimelineLogger.mark(
            "scan_flow.first_frame",
            "stage" to scanFlow.stage,
            "route" to currentRoute.orEmpty()
        )
    }

    LaunchedEffect(currentRoute) {
        shell.documentMenuScrimVisible = false
        if (currentRoute != Routes.DOCUMENTS) {
            shell.homeEmptyWelcomeVisible = false
        }
    }

    LaunchedEffect(scanFlow.finalReady) {
        if (!scanFlow.finalReady) return@LaunchedEffect
        delay(REVIEW_HANDOFF_CLEAR_AFTER_MILLIS)
        if (scanFlow.finalReady) {
            scanFlow.stage = ScanFlowStage.Idle
            scanFlow.clearPreparingReview()
        }
    }

    LaunchedEffect(currentRoute, scanFlow.preparingReviewSessionId) {
        scanFlow.exposeSlowImportReview(currentRoute)
    }

    LaunchedEffect(scanFlow.preparingReviewTransition != null) {
        if (scanFlow.preparingReviewTransition == null) return@LaunchedEffect
        delay(PREPARING_REVIEW_LONG_DELAY_MILLIS)
        scanFlow.preparingReviewTookLong = true
    }
}
