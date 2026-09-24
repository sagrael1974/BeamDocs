package com.rafaelpaula.beamdocs.navigation

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.navigation.NavHostController
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.security.AppLockGate
import com.rafaelpaula.beamdocs.core.security.AppLockUiState
import com.rafaelpaula.beamdocs.core.security.AppLockViewModel
import com.rafaelpaula.beamdocs.core.security.createAppLockCredentialIntent
import com.rafaelpaula.beamdocs.core.ui.components.BeamSnackbarHost
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanHandoffPreview

/** One frame of shell state, passed down instead of a dozen parameters. */
internal data class AppShellSurfaceState(
    val shell: AppShellUiState,
    val scanFlow: ScanFlowUiState,
    val layout: AppShellLayout,
    val startupState: StartupState,
    val currentRoute: String?,
    val documentAcquisitionInProgress: Boolean
)

/**
 * The shell itself: the scaffold with the bottom slot and the destination
 * host, the document-menu scrim above it, the scan-flow covers above that,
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
    val layout = state.layout
    val snackbarAnchor = remember { BottomShellSnackbarAnchor() }
    val scaffoldAlpha = if (layout.hideAppScaffoldForScanFlow) 0f else 1f
    Box(
        modifier = Modifier
            .fillMaxSize()
            .semantics { testTagsAsResourceId = true }
    ) {
        if (layout.renderAppScaffold) {
            Scaffold(
                modifier = Modifier.alpha(scaffoldAlpha),
                bottomBar = {
                    if (layout.renderBottomShellSlot) {
                        AppShellBottomBar(
                            state = state,
                            navController = navController,
                            snackbarAnchor = snackbarAnchor
                        )
                    }
                },
                floatingActionButton = {
                    if (layout.renderBottomShellSlot) {
                        AppShellScanAction(
                            state = state,
                            launchers = launchers,
                            snackbarAnchor = snackbarAnchor
                        )
                    }
                },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                containerColor = MaterialTheme.colorScheme.background
            ) { shellPadding ->
                AppShellContent(
                    shellPadding = shellPadding,
                    state = state,
                    navController = navController,
                    documentTransitionCoordinator = documentTransitionCoordinator,
                    snackbarHostState = snackbarHostState,
                    launchers = launchers,
                    appLockViewModel = appLockViewModel
                )
            }
            if (layout.renderShellSnackbarHost) {
                ShellSnackbarHost(
                    hostState = snackbarHostState,
                    anchor = snackbarAnchor,
                    modifier = Modifier.alpha(scaffoldAlpha)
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
 * The shell's one snackbar host. It sits above floating Scan while Scan is shown, otherwise above
 * the bottom-shell layer that is on screen - the tabs, the shorter selection bar, or during a swap
 * the higher of the two - and above the navigation bar or the keyboard when no layer is, never
 * above the empty stable reserve.
 */
@Composable
private fun BoxScope.ShellSnackbarHost(
    hostState: SnackbarHostState,
    anchor: BottomShellSnackbarAnchor,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val keyboard = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val shellClearance = with(density) {
        if (anchor.scanActionPx > 0) {
            // Material places the floating action FabSpacing above the whole bottom bar.
            (anchor.slotHeightPx + anchor.scanActionPx).toDp() + ScaffoldFabSpacing
        } else {
            anchor.clearancePx.toDp()
        }
    }
    BeamSnackbarHost(
        hostState = hostState,
        modifier = modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = maxOf(keyboard, navigationBar + shellClearance))
    )
}

/** Material 3 Scaffold's gap between the bottom bar and the floating action. */
private val ScaffoldFabSpacing = BeamUi.space16

/** Scan floats above the tabs wherever the tabs are live and the destination lists documents. */
@Composable
private fun AppShellScanAction(
    state: AppShellSurfaceState,
    launchers: ScanFlowLaunchers,
    snackbarAnchor: BottomShellSnackbarAnchor
) {
    val layout = state.layout
    ShellScanFloatingAction(
        visible = layout.bottomShellSlotEnabled && shouldShowEmbeddedScanAction(
            shellState = layout.bottomShellState,
            homeEmptyWelcomeVisible = state.shell.homeEmptyWelcomeVisible
        ),
        enabled = shouldEnableEmbeddedScanAction(
            shellState = layout.bottomShellState,
            documentAcquisitionInProgress = state.documentAcquisitionInProgress
        ),
        actions = BottomNavActions(
            onDestinationClick = {},
            onScanClick = launchers.startScan,
            onImportPdfClick = launchers.startImport
        ),
        importMenuDismissKey = state.currentRoute to state.documentAcquisitionInProgress,
        snackbarAnchor = snackbarAnchor
    )
}

@Composable
private fun AppShellBottomBar(
    state: AppShellSurfaceState,
    navController: NavHostController,
    snackbarAnchor: BottomShellSnackbarAnchor
) {
    val shell = state.shell
    val layout = state.layout
    val currentRoute = state.currentRoute
    BottomShellSlot(
        selectedDestination = layout.bottomShellState.selectedDestination,
        selectionChrome = shell.selectionChrome,
        normalShellVisible = layout.bottomShellState.visible,
        enabled = layout.bottomShellSlotEnabled,
        onDestinationClick = { route ->
            if (route == Routes.FOLDERS && currentRoute == Routes.FOLDERS) {
                shell.foldersTabReselectionVersion += 1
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
        snackbarAnchor = snackbarAnchor,
        modifier = Modifier
            .then(
                if (layout.bottomShellSlotEnabled) Modifier else Modifier.clearAndSetSemantics { }
            )
    )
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
                    onDocumentMenuExpandedChange = { expanded ->
                        shell.documentMenuScrimVisible = expanded
                    }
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
            finalReviewReady = scanFlow.finalReady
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
