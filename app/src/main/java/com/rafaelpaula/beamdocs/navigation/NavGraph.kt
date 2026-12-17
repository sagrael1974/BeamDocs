package com.rafaelpaula.beamdocs.navigation

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.rafaelpaula.beamdocs.core.file.PdfHandoffRenderCoordinator
import com.rafaelpaula.beamdocs.core.navigation.DocumentListOrigin
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.applock.AppLockViewModel
import com.rafaelpaula.beamdocs.applock.SecureWindowForRoute
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognizer
import com.rafaelpaula.beamdocs.documents.ui.postscan.POST_SCAN_PREVIEW_RENDER_WIDTH
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.scanner.ui.ScanUiState
import com.rafaelpaula.beamdocs.scanner.ui.ScanViewModel
import com.rafaelpaula.beamdocs.settings.ui.SettingsRootViewModel
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.StateFlow

/**
 * The application shell. It owns nothing a destination could own: the scan flow
 * state, the shell chrome state, App Lock gating and the one snackbar host every
 * destination shares. Everything else lives in the destination groups.
 *
 * [startupRevealGate] holds the activity's start-up splash; the shell tells it what
 * owns the screen, and the documents surfaces report their readiness to it.
 * [runStartupMaintenance] hears whether the library is visible and active; the default runs
 * nothing, for hosts without the app's start-up.
 */
@Composable
internal fun NavGraph(
    startupRevealGate: StartupRevealGate = remember { StartupRevealGate.withoutSplash() },
    scanViewModel: ScanViewModel = hiltViewModel(),
    appLockViewModel: AppLockViewModel = hiltViewModel(),
    startupViewModel: StartupViewModel = hiltViewModel(),
    settingsViewModel: SettingsRootViewModel = hiltViewModel(),
    runStartupMaintenance: suspend (eligible: StateFlow<Boolean>) -> Unit = {}
) {
    val navController = rememberNavController()
    val documentTransitionCoordinator: DocumentTransitionCoordinator = viewModel()
    val snackbarHostState = remember { SnackbarHostState() }
    val scanState by scanViewModel.uiState.collectAsStateWithLifecycle()
    val appLockState by appLockViewModel.uiState.collectAsStateWithLifecycle()
    val screenshotsAllowed by settingsViewModel.screenshotsAllowed.collectAsStateWithLifecycle()
    val welcomeSeen by startupViewModel.welcomeSeen.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val currentDocumentListOrigin = DocumentListOrigin.fromRouteKey(
        backStackEntry?.arguments?.getString("origin")
    ) ?: DocumentListOrigin.Start
    val startupState = resolveStartupState(
        appLockInitializing = appLockState.isInitializing,
        appLocked = appLockState.isLocked,
        welcomeSeen = welcomeSeen
    )
    val scanFlow = rememberScanFlowUiState()
    val shell = rememberAppShellUiState()
    SecureWindowForRoute(
        route = currentRoute,
        appLockEnabled = appLockState.appLockEnabled,
        screenshotsAllowed = screenshotsAllowed
    )
    val documentAcquisitionInProgress = scanFlow.documentAcquisitionInProgress(scanState)
    val layout = deriveAppShellLayout(
        currentRoute = currentRoute,
        documentListOrigin = currentDocumentListOrigin,
        startupState = startupState,
        shell = shell,
        scanFlow = scanFlow,
        documentAcquisitionInProgress = documentAcquisitionInProgress,
        listChrome = listChromeOf(
            documentTransitionCoordinator = documentTransitionCoordinator,
            currentRoute = currentRoute,
            currentDocumentId = backStackEntry?.arguments?.getLong("id")
        ),
        isCurrentEntry = navController::isCurrentEntry
    )
    val launchers = rememberWiredScanFlowLaunchers(
        scanFlow = scanFlow,
        scanState = scanState,
        scanViewModel = scanViewModel,
        navController = navController,
        snackbarHostState = snackbarHostState,
        currentRoute = currentRoute,
        acquisitionInProgress = documentAcquisitionInProgress,
        trustedExternal = remember(appLockViewModel) {
            TrustedExternalCallbacks(
                onStarted = appLockViewModel::onTrustedExternalActivityStarted,
                onNotStarted = appLockViewModel::onTrustedExternalActivityNotStarted
            )
        }
    )
    ShellRouteEffects(
        scanFlow = scanFlow,
        shell = shell,
        scanState = scanState,
        currentRoute = currentRoute,
        renderAppScaffold = layout.renderAppScaffold
    )
    AppLockLifecycleEffect(
        documentTransitionCoordinator = documentTransitionCoordinator,
        appLockViewModel = appLockViewModel,
        appLockState = appLockState,
        scanState = scanState,
        scanFlow = scanFlow
    )
    ReminderDeepLinkEffect(
        startupState = startupState,
        documentAcquisitionInProgress = documentAcquisitionInProgress,
        navController = navController
    )
    StartupEffects(
        gate = startupRevealGate,
        startupState = startupState,
        navController = navController,
        acquisitionInProgress = documentAcquisitionInProgress,
        runStartupMaintenance = runStartupMaintenance
    )
    ShellBackHandlers(
        scanFlow = scanFlow,
        startupState = startupState,
        appLockState = appLockState,
        currentRoute = currentRoute
    )
    AppShellSurface(
        state = AppShellSurfaceState(
            shell = shell,
            scanFlow = scanFlow,
            layout = layout,
            startupState = startupState,
            currentRoute = currentRoute,
            documentAcquisitionInProgress = documentAcquisitionInProgress,
            startupReveal = startupRevealGate
        ),
        navController = navController,
        documentTransitionCoordinator = documentTransitionCoordinator,
        snackbarHostState = snackbarHostState,
        launchers = launchers,
        appLockState = appLockState,
        appLockViewModel = appLockViewModel
    )
}

/**
 * The scan-flow wiring of the shell: the acquisition launchers and the two effects
 * that follow the scan state and start the scanner. Returns the launchers the shell
 * hands to the chrome and the destinations.
 */
@Composable
private fun rememberWiredScanFlowLaunchers(
    scanFlow: ScanFlowUiState,
    scanState: ScanUiState,
    scanViewModel: ScanViewModel,
    navController: NavHostController,
    snackbarHostState: SnackbarHostState,
    currentRoute: String?,
    acquisitionInProgress: Boolean,
    trustedExternal: TrustedExternalCallbacks
): ScanFlowLaunchers {
    val launchers = rememberScanFlowLaunchers(
        scanFlow = scanFlow,
        scanViewModel = scanViewModel,
        currentRoute = currentRoute,
        acquisitionInProgress = acquisitionInProgress,
        snackbarHostState = snackbarHostState,
        trustedExternal = trustedExternal
    )
    ScanStateEffect(
        scanFlow = scanFlow,
        scanState = scanState,
        scanViewModel = scanViewModel,
        navController = navController,
        snackbarHostState = snackbarHostState,
        currentRoute = currentRoute
    )
    ScannerLaunchEffects(
        scanFlow = scanFlow,
        scanViewModel = scanViewModel,
        launchers = launchers,
        currentRoute = currentRoute,
        onTrustedExternalActivityStarted = trustedExternal.onStarted
    )
    return launchers
}

@Composable
internal fun DocumentMenuScrimOverlay() {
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

/**
 * Scan is the primary action wherever documents are listed: Start, Foldery (with
 * or without custom folders, since a scan lands in Unfiled), Ulubione and the
 * lists nested under them. Settings is not a document surface, so it does not
 * carry it. The first-start Home welcome hides it because it shows its own large
 * scan button.
 */
internal fun shouldShowEmbeddedScanAction(
    shellState: BottomShellState,
    homeEmptyWelcomeVisible: Boolean
): Boolean =
    shellState.visible &&
        !homeEmptyWelcomeVisible &&
        shellState.selectedDestination != BottomDestination.Settings

internal const val PDF_MIME_TYPE = "application/pdf"
internal const val PREPARING_REVIEW_LONG_DELAY_MILLIS = 9_000L
internal const val REVIEW_HANDOFF_TARGET_WIDTH_PX = POST_SCAN_PREVIEW_RENDER_WIDTH

@Volatile
private var preSaveHeaderRecognizerPrewarmed = false

internal fun ScanUiState.timelineName(): String = when (this) {
    ScanUiState.Idle -> "Idle"
    ScanUiState.Scanning -> "Scanning"
    ScanUiState.Saving -> "Saving"
    is ScanUiState.ReviewSessionReady -> "ReviewSessionReady"
    is ScanUiState.ImportReviewSessionReady -> "ImportReviewSessionReady"
    ScanUiState.Cancelled -> "Cancelled"
    is ScanUiState.Error -> "Error"
}

internal suspend fun prewarmPreSaveHeaderRecognizer(context: Context) {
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
internal interface PdfHandoffRenderEntryPoint {
    fun pdfHandoffRenderCoordinator(): PdfHandoffRenderCoordinator
}

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface ScannerClientEntryPoint {
    fun scannerClient(): ScannerClient
}
