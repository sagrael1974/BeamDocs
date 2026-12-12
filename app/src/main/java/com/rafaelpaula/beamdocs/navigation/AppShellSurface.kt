package com.rafaelpaula.beamdocs.navigation

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.navigation.NavHostController
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.applock.AppLockGate
import com.rafaelpaula.beamdocs.core.security.AppLockUiState
import com.rafaelpaula.beamdocs.applock.AppLockViewModel
import com.rafaelpaula.beamdocs.applock.createAppLockCredentialIntent
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.core.ui.debug.StartupProbeSurface
import com.rafaelpaula.beamdocs.core.ui.debug.StartupSurface
import com.rafaelpaula.beamdocs.core.ui.layout.LocalShellListEndPadding

/** One frame of shell state, passed down instead of a dozen parameters. */
internal data class AppShellSurfaceState(
    val shell: AppShellUiState,
    val scanFlow: ScanFlowUiState,
    val layout: AppShellLayout,
    val startupState: StartupState,
    val currentRoute: String?,
    val documentAcquisitionInProgress: Boolean,
    val startupReveal: StartupRevealGate
)

/**
 * The shell itself: the scaffold with the bottom slot - or, in a wide window of
 * compact height, the navigation rail beside it - and the destination host,
 * the document-menu scrim above it, the scan-flow covers above that,
 * and the App Lock gate above everything. Only the covers survive a
 * fullscreen scan flow.
 */
@Composable
internal fun AppShellSurface(
    state: AppShellSurfaceState,
    navController: NavHostController,
    documentTransitionCoordinator: DocumentTransitionCoordinator,
    snackbarHostState: SnackbarHostState,
    launchers: ScanFlowLaunchers,
    appLockState: AppLockUiState,
    appLockViewModel: AppLockViewModel
) {
    CompositionLocalProvider(LocalStartupRevealHolding provides state.startupReveal.holding) {
        AppShellLayers(
            state = state,
            navController = navController,
            documentTransitionCoordinator = documentTransitionCoordinator,
            snackbarHostState = snackbarHostState,
            launchers = launchers,
            appLockState = appLockState,
            appLockViewModel = appLockViewModel
        )
    }
}

@Composable
private fun AppShellLayers(
    state: AppShellSurfaceState,
    navController: NavHostController,
    documentTransitionCoordinator: DocumentTransitionCoordinator,
    snackbarHostState: SnackbarHostState,
    launchers: ScanFlowLaunchers,
    appLockState: AppLockUiState,
    appLockViewModel: AppLockViewModel
) {
    val layout = state.layout
    val snackbarAnchor = remember { BottomShellSnackbarAnchor() }
    val scaffoldAlpha = if (layout.hideAppScaffoldForScanFlow) 0f else 1f
    Box(
        modifier = Modifier
            .fillMaxSize()
            .semantics { testTagsAsResourceId = true }
    ) {
        if (layout.renderAppScaffold) ShellInertLayer(inert = layout.appScaffoldInert) {
            val useRail = rememberShellUsesRail()
            ShellRailFrame(
                rail = if (useRail && layout.renderBottomShellSlot) {
                    { AppShellRail(state = state, navController = navController, launchers = launchers) }
                } else {
                    null
                },
                snackbarAnchor = snackbarAnchor,
                modifier = Modifier
                    .alpha(scaffoldAlpha)
                    .shellInertSemantics(layout.appScaffoldInert)
            ) { railPadding ->
                Scaffold(
                    bottomBar = {
                        if (!useRail && layout.renderBottomShellSlot) {
                            AppShellBottomBar(
                                state = state,
                                navController = navController,
                                snackbarAnchor = snackbarAnchor
                            )
                        }
                    },
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    containerColor = MaterialTheme.colorScheme.background
                ) { scaffoldPadding ->
                    CompositionLocalProvider(LocalShellListEndPadding provides shellListEndPadding(snackbarAnchor, useRail)) {
                        AppShellContent(
                            // One owner of the clearance: the bottom slot, or the rail beside the content.
                            shellPadding = if (useRail) railPadding else scaffoldPadding,
                            state = state,
                            navController = navController,
                            documentTransitionCoordinator = documentTransitionCoordinator,
                            snackbarHostState = snackbarHostState,
                            launchers = launchers,
                            appLockViewModel = appLockViewModel
                        )
                    }
                }
            }
            if (!useRail && layout.renderBottomShellSlot) {
                AppShellScanAction(
                    state = state,
                    launchers = launchers,
                    snackbarAnchor = snackbarAnchor,
                    modifier = Modifier
                        .alpha(scaffoldAlpha)
                        .shellInertSemantics(layout.appScaffoldInert)
                )
            }
            if (layout.renderShellSnackbarHost) {
                ShellSnackbarHost(
                    hostState = snackbarHostState,
                    anchor = snackbarAnchor,
                    modifier = Modifier
                        .alpha(scaffoldAlpha)
                        .shellInertSemantics(layout.appScaffoldInert)
                )
            }
            if (
                state.shell.documentMenuScrimVisible &&
                state.startupState != StartupState.Loading &&
                state.startupState != StartupState.Locked
            ) {
                DocumentMenuScrimOverlay()
            }
        }
        ScanFlowOverlays(scanFlow = state.scanFlow)
        if (state.startupState == StartupState.Locked) {
            AppLockOverlay(
                appLockState = appLockState,
                appLockViewModel = appLockViewModel
            )
        }
    }
}

/**
 * App content is kept out of composition until App Lock and the welcome flag
 * are known, and while the lock gate owns the screen from above the shell.
 */
@Composable
private fun AppShellContent(
    shellPadding: PaddingValues,
    state: AppShellSurfaceState,
    navController: NavHostController,
    documentTransitionCoordinator: DocumentTransitionCoordinator,
    snackbarHostState: SnackbarHostState,
    launchers: ScanFlowLaunchers,
    appLockViewModel: AppLockViewModel
) {
    val shell = state.shell
    val scanFlow = state.scanFlow
    val context = LocalContext.current
    val activity = context as? Activity
    Box(modifier = Modifier.fillMaxSize()) {
        if (
            state.startupState == StartupState.Loading ||
            state.startupState == StartupState.Locked
        ) {
            // Nothing: App Lock and the welcome flag are not known yet, or the gate owns the screen.
            StartupProbeSurface(
                if (state.startupState == StartupState.Locked) StartupSurface.SHELL_LOCKED else StartupSurface.SHELL_BLANK
            )
        } else {
            BeamDocsAppNavHost(
                navController = navController,
                startDestination = if (state.startupState == StartupState.Welcome) {
                    Routes.WELCOME_VALUE
                } else {
                    Routes.DOCUMENTS
                },
                documentTransitionCoordinator = documentTransitionCoordinator,
                chrome = AppNavHostChrome(
                    shellPadding = shellPadding,
                    snackbarHostState = snackbarHostState,
                    onScanClick = launchers.startScan,
                    onImportPdfClick = launchers.startImport,
                    importPdfEnabled = !state.documentAcquisitionInProgress,
                    onHomeEmptyChanged = { isEmptyWelcomeVisible ->
                        shell.homeEmptyWelcomeVisible = isEmptyWelcomeVisible
                    },
                    onSearchOverlayChanged = { isVisible -> shell.searchOverlayVisible = isVisible },
                    onDocumentSelectionChromeChanged = shell.onSelectionChromeChanged,
                    foldersTabReselectionVersion = shell.foldersTabReselectionVersion
                ),
                callbacks = AppNavHostCallbacks(
                    onAppLockConfirmed = { appLockViewModel.onUnlockSucceeded() },
                    onTrustedExternalActivityStarted =
                        appLockViewModel::onTrustedExternalActivityStarted,
                    onDocumentsFirstFrame = {
                        if (scanFlow.postScanExitCoverVisible) {
                            DebugTimelineLogger.mark("nav.postscan_exit.home_first_frame")
                            scanFlow.postScanExitCoverVisible = false
                            scanFlow.stage = ScanFlowStage.Idle
                            scanFlow.clearPreparingReview()
                        }
                    },
                    onWelcomeBack = { activity?.moveTaskToBack(true) },
                    onTopLevelDestinationSelected = { route ->
                        navigateToShellDestination(route, state, navController)
                    },
                    onDocumentMenuExpandedChange = { expanded ->
                        shell.documentMenuScrimVisible = expanded
                    },
                    onStartupReadiness = state.startupReveal::report,
                    isStartupRevealPending = { state.startupReveal.holding }
                ),
                postScanReview = PostScanReviewCallbacks(
                    onSessionHandoffPreviewReady = { sessionId, snapshot ->
                        if (scanFlow.preparingReviewTransition?.sessionId == sessionId) {
                            // The newest snapshot wins. The review screen only sends one for a page
                            // the user is on and that has rendered, so a later one is a page they
                            // moved to - freezing the first would show them a page they left.
                            DebugTimelineLogger.mark(
                                "nav.review_handoff.preview_ready",
                                "page" to snapshot.pageIndex
                            )
                            scanFlow.handoffPreview = snapshot
                        }
                    },
                    onSessionFinalContentReady = { contentReadySessionId ->
                        if (scanFlow.preparingReviewTransition?.sessionId == contentReadySessionId) {
                            DebugTimelineLogger.mark("nav.review_handoff.final_content_ready")
                            scanFlow.finalContentReady = true
                        }
                    },
                    onSessionReady = { readySessionId ->
                        if (scanFlow.preparingReviewTransition?.sessionId == readySessionId) {
                            DebugTimelineLogger.mark("nav.review_handoff.final_ready")
                            scanFlow.finalReady = true
                        }
                    },
                    onExitStarted = {
                        DebugTimelineLogger.mark("nav.postscan_exit.started")
                        scanFlow.postScanExitCoverVisible = true
                    },
                    onExitCancelled = {
                        DebugTimelineLogger.mark("nav.postscan_exit.cancelled")
                        scanFlow.postScanExitCoverVisible = false
                    },
                    onFinished = {
                        DebugTimelineLogger.mark("nav.review_handoff.review_finished")
                        scanFlow.postScanExitCoverVisible = true
                    }
                )
            )
        }
    }
}

/** Scan-flow covers. They sit above the whole shell, including the scrim. */
@Composable
private fun ScanFlowOverlays(scanFlow: ScanFlowUiState) {
    val reviewPreparationMessage = stringResource(
        when (scanFlow.preparingReviewTransition?.source) {
            PreparingReviewSource.Import -> R.string.preparing_review_import
            PreparingReviewSource.Scan,
            null -> R.string.preparing_review_scan
        }
    )
    if (scanFlow.active && !scanFlow.slowImportReviewExposed) {
        ScanFlowShell(
            stage = scanFlow.stage,
            handoffPreview = scanFlow.handoffPreview,
            reviewPreparationMessage = reviewPreparationMessage,
            finalReviewReady = scanFlow.finalReady,
            preparingSource = scanFlow.preparingReviewSource
        )
    } else if (!scanFlow.slowImportReviewExposed) {
        if (scanFlow.showExternalCaptureCover) {
            ExternalCaptureCover()
        }
        scanFlow.preparingReviewTransition?.let { transition ->
            PreparingReviewOverlay(transition = transition)
        }
    }
    if (scanFlow.postScanExitCoverVisible) {
        PostScanExitCover()
    }
}

/**
 * The lock gate is drawn above the scan-flow covers. A gate that another
 * surface can cover is a privacy hole of its own, and an import that finishes
 * while the lock arms would otherwise strand the app under its own overlay.
 */
@Composable
private fun AppLockOverlay(
    appLockState: AppLockUiState,
    appLockViewModel: AppLockViewModel
) {
    val context = LocalContext.current
    val appUnlockLauncher = rememberAppUnlockLauncher(appLockViewModel)
    AppLockGate(
        isLocked = true,
        authenticationPromptPending = appLockState.authenticationPromptPending,
        onUnlockClick = {
            val intent = context.createAppLockCredentialIntent() ?: return@AppLockGate
            appLockViewModel.onAuthenticationPromptShown()
            appUnlockLauncher.launch(intent)
        }
    )
}

/** The credential prompt result feeds straight back into App Lock. */
@Composable
private fun rememberAppUnlockLauncher(
    appLockViewModel: AppLockViewModel
) = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult()
) { result ->
    appLockViewModel.onAuthenticationPromptFinished()
    if (result.resultCode == Activity.RESULT_OK) {
        appLockViewModel.onUnlockSucceeded()
    } else {
        appLockViewModel.refreshLockState()
    }
}
