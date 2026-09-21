package com.rafaelpaula.beamdocs.navigation

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.file.PdfHandoffRenderCoordinator
import com.rafaelpaula.beamdocs.core.navigation.DocumentListOrigin
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.security.AppLockViewModel
import com.rafaelpaula.beamdocs.core.security.SecureWindowForRoute
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.ocr.PreSaveHeaderRecognizer
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.documents.ui.postscan.POST_SCAN_PREVIEW_RENDER_WIDTH
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanHandoffPreview
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewHandoffSurface
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.scanner.ui.ScanUiState
import com.rafaelpaula.beamdocs.scanner.ui.ScanViewModel
import com.rafaelpaula.beamdocs.settings.ui.SettingsRootViewModel
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * The application shell. It owns nothing a destination could own: the scan flow
 * state, the shell chrome state, App Lock gating and the one snackbar host every
 * destination shares. Everything else lives in the destination groups.
 */
@Composable
fun NavGraph(
    scanViewModel: ScanViewModel = hiltViewModel(),
    appLockViewModel: AppLockViewModel = hiltViewModel(),
    startupViewModel: StartupViewModel = hiltViewModel(),
    settingsViewModel: SettingsRootViewModel = hiltViewModel()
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
    SignedCopyToastEffect(
        documentTransitionCoordinator = documentTransitionCoordinator,
        snackbarHostState = snackbarHostState
    )
    val documentAcquisitionInProgress = scanState !is ScanUiState.Idle ||
        scanFlow.active ||
        scanFlow.preparingReviewTransition != null ||
        scanFlow.externalCaptureCoverVisible ||
        scanFlow.pendingScanLaunch ||
        scanFlow.pendingImportLaunch
    val layout = deriveAppShellLayout(
        currentRoute = currentRoute,
        documentListOrigin = currentDocumentListOrigin,
        startupState = startupState,
        shell = shell,
        scanFlow = scanFlow,
        documentAcquisitionInProgress = documentAcquisitionInProgress,
        listChromeVisible = isListChromeVisible(
            documentTransitionCoordinator = documentTransitionCoordinator,
            currentRoute = currentRoute,
            currentDocumentId = backStackEntry?.arguments?.getLong("id")
        )
    )
    val launchers = rememberScanFlowLaunchers(
        scanFlow = scanFlow,
        scanViewModel = scanViewModel,
        currentRoute = currentRoute,
        acquisitionInProgress = documentAcquisitionInProgress,
        onTrustedExternalActivityStarted = appLockViewModel::onTrustedExternalActivityStarted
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
        onTrustedExternalActivityStarted = appLockViewModel::onTrustedExternalActivityStarted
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
            documentAcquisitionInProgress = documentAcquisitionInProgress
        ),
        navController = navController,
        documentTransitionCoordinator = documentTransitionCoordinator,
        snackbarHostState = snackbarHostState,
        launchers = launchers,
        appLockState = appLockState,
        appLockViewModel = appLockViewModel
    )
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
private const val REVIEW_HANDOFF_FADE_OUT_MILLIS = 220
internal const val REVIEW_HANDOFF_CLEAR_AFTER_MILLIS = REVIEW_HANDOFF_FADE_OUT_MILLIS + 80L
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
internal interface SignedCopyShareEntryPoint {
    fun documentsRepository(): DocumentsRepository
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

@Composable
internal fun ScanFlowShell(
    stage: ScanFlowStage,
    handoffPreview: PostScanHandoffPreview?,
    reviewPreparationMessage: String,
    finalReviewReady: Boolean
) {
    val interactionSource = remember { MutableInteractionSource() }
    val message = when {
        stage.isReviewHandoffStage() && handoffPreview == null -> reviewPreparationMessage
        else -> when (scanFlowShellMessage(stage)) {
            ScanFlowShellMessage.ScannerLoading -> stringResource(CoreUiR.string.scanner_loading)
            null -> null
        }
    }
    val handoffSurfacePreview = handoffPreview

    // The shell eats every tap while it is up, so when it is up - and when it finally goes - is the
    // difference between "the signal never came" and "the signal came and the curtain stayed".
    // Stage and readiness only, never a name or a path.
    DisposableEffect(Unit) {
        DebugTimelineLogger.mark("nav.scan_flow_shell.shown", "stage" to stage.name)
        onDispose { DebugTimelineLogger.mark("nav.scan_flow_shell.hidden") }
    }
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
                DisposableEffect(Unit) {
                    DebugTimelineLogger.mark(
                        "nav.review_handoff.curtain_shown",
                        "pageCount" to preview.pageCount,
                        "page" to preview.pageIndex
                    )
                    onDispose { DebugTimelineLogger.mark("nav.review_handoff.curtain_gone") }
                }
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
    preview: PostScanHandoffPreview
) {
    PostScanReviewHandoffSurface(
        preview = preview,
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
internal fun ExternalCaptureCover() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    )
}

@Composable
internal fun PostScanExitCover() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    )
}

@Composable
internal fun PreparingReviewOverlay(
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
