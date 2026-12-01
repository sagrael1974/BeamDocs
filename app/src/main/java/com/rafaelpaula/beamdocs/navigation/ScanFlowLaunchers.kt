package com.rafaelpaula.beamdocs.navigation

import android.app.Activity
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import com.rafaelpaula.beamdocs.core.file.PdfHandoffRenderCoordinator
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.rememberReplacingSnackbarMessage
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.core.ui.launch.launchOrNoHandler
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanHandoffPreview
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerClient
import com.rafaelpaula.beamdocs.scanner.scannerapi.ScannerResult
import com.rafaelpaula.beamdocs.scanner.ui.ScanViewModel
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The two entry points into document acquisition and the scanner result
 * launcher they feed. Held as one stable object so the shell can hand the same
 * callbacks to the bottom bar and to every destination.
 */
@Stable
internal class ScanFlowLaunchers(
    val startScan: () -> Unit,
    val startImport: () -> Unit,
    val scanLauncher: ManagedActivityResultLauncher<IntentSenderRequest, ActivityResult>,
    val scannerClient: ScannerClient
)

@Composable
internal fun rememberScanFlowLaunchers(
    scanFlow: ScanFlowUiState,
    scanViewModel: ScanViewModel,
    currentRoute: String?,
    acquisitionInProgress: Boolean,
    snackbarHostState: SnackbarHostState,
    trustedExternal: TrustedExternalCallbacks
): ScanFlowLaunchers {
    val context = LocalContext.current
    val activity = context as? Activity
    val resources by rememberUpdatedState(LocalResources.current)
    val haptic = LocalHapticFeedback.current
    val scannerClient = remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            ScannerClientEntryPoint::class.java
        ).scannerClient()
    }
    val handoffRenderCoordinator = remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            PdfHandoffRenderEntryPoint::class.java
        ).pdfHandoffRenderCoordinator()
    }
    val previewRenderScope = rememberCoroutineScope()
    val showNoPickerMessage = rememberReplacingSnackbarMessage(snackbarHostState)
    // Read at click time, not at construction time: the launchers object is
    // remembered, so a captured boolean would freeze on its first value.
    val blocked by rememberUpdatedState(acquisitionInProgress)
    val route by rememberUpdatedState(currentRoute)
    val startTrustedExternalActivity by rememberUpdatedState(trustedExternal.onStarted)
    val showNoPicker by rememberUpdatedState(showNoPickerMessage)

    val scanLauncher = rememberScannerResultLauncher(
        onNotStarted = trustedExternal.onNotStarted
    ) { result ->
        onScannerActivityResult(
            result = result,
            activity = activity,
            scanFlow = scanFlow,
            scannerClient = scannerClient,
            handoffRenderCoordinator = handoffRenderCoordinator,
            previewRenderScope = previewRenderScope,
            scanViewModel = scanViewModel
        )
    }
    val importPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        scanFlow.pendingImportLaunch = false
        scanFlow.externalCaptureCoverVisible = false
        if (uri == null) {
            scanFlow.clearPreparingReview()
        } else {
            scanFlow.beginPreparingReview(PreparingReviewSource.Import, null)
            scanViewModel.importPdf(OperationalUri.from(uri))
        }
    }

    return remember(scanLauncher, importPdfLauncher) {
        ScanFlowLaunchers(
            startScan = startScan@{
                if (blocked) return@startScan
                DebugTimelineLogger.mark(
                    "scanner.scan_click",
                    "route" to route.orEmpty()
                )
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                previewRenderScope.launch {
                    handoffRenderCoordinator.prewarm()
                    prewarmPreSaveHeaderRecognizer(context.applicationContext)
                }
                scanFlow.clearReviewHandoff()
                scanFlow.stage = ScanFlowStage.LaunchingScanner
                scanFlow.externalCaptureCoverVisible = false
                scanFlow.pendingScanLaunch = true
            },
            startImport = startImport@{
                if (blocked) return@startImport
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                launchImportPicker(
                    scanFlow = scanFlow,
                    launch = { importPdfLauncher.launch(PDF_MIME_TYPE) },
                    // The picker is the user's own next step inside the import, not a departure
                    // from the app. Arming App Lock here would hand the file back behind a lock
                    // screen, the same way share and print are already trusted.
                    onLaunched = { startTrustedExternalActivity() },
                    onNoPicker = { showNoPicker(resources.getString(R.string.error_import_no_picker)) }
                )
            },
            scanLauncher = scanLauncher,
            scannerClient = scannerClient
        )
    }
}

/**
 * Registers the scanner result launcher. Every result first goes through
 * [disarmIfTrustedStartFailed], so a scanner start that failed after its launch returned
 * disarms the App Lock marker ([onNotStarted]); then [onResult] runs exactly once, in a
 * `finally`, even if [onNotStarted] throws (that exception then propagates).
 */
@Composable
internal fun rememberScannerResultLauncher(
    onNotStarted: () -> Unit,
    onResult: (ActivityResult) -> Unit
): ManagedActivityResultLauncher<IntentSenderRequest, ActivityResult> =
    rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        try {
            disarmIfTrustedStartFailed(result.resultCode, result.data, onNotStarted)
        } finally {
            onResult(result)
        }
    }

/**
 * Starts the PDF import picker. The pending-launch flag is set before [launch], so the
 * acquisition is blocked while the picker opens. [onLaunched] (the App Lock trusted-external
 * marker) runs only after [launch] returned, through [startTrustedExternal], so a launch that
 * throws arms nothing.
 *
 * When no app can handle the picker intent, [launch] throws [ActivityNotFoundException]
 * synchronously and the result callback never runs: the flag goes back to false, nothing
 * else in [scanFlow] changes, and [onNoPicker] tells the user. Any other exception
 * propagates unchanged. Which exception means "no picker" is decided by [launchOrNoHandler].
 */
internal fun launchImportPicker(
    scanFlow: ScanFlowUiState,
    launch: () -> Unit,
    onLaunched: () -> Unit,
    onNoPicker: () -> Unit
) {
    scanFlow.pendingImportLaunch = true
    startTrustedExternal(
        start = {
            launchOrNoHandler(
                launch = launch,
                onNoHandler = {
                    scanFlow.pendingImportLaunch = false
                    onNoPicker()
                }
            )
        },
        onStarted = onLaunched
    )
}

/**
 * Maps one scanner activity result onto the flow. A PDF result renders its first
 * page before the review navigation starts, so the handoff already has an image
 * when post-scan review appears.
 */
private fun onScannerActivityResult(
    result: ActivityResult,
    activity: Activity?,
    scanFlow: ScanFlowUiState,
    scannerClient: ScannerClient,
    handoffRenderCoordinator: PdfHandoffRenderCoordinator,
    previewRenderScope: CoroutineScope,
    scanViewModel: ScanViewModel
) {
    DebugTimelineLogger.mark(
        "scanner.result_callback",
        "resultOk" to (result.resultCode == Activity.RESULT_OK)
    )
    activity?.overridePendingTransition(0, 0)
    scanFlow.externalCaptureCoverVisible = false
    if (result.resultCode != Activity.RESULT_OK) {
        scanFlow.stage = ScanFlowStage.Idle
        scanFlow.clearReviewHandoff()
    }
    val scannerResult = scannerClient.parseResult(result.resultCode, result.data)
    if (scannerResult is ScannerResult.PdfReady) {
        val pendingPreview = PendingPdfReviewPreview(
            uri = scannerResult.uri,
            pageCount = scannerResult.pageCount
        )
        scanFlow.pendingPdfPreview = pendingPreview
        previewRenderScope.launch {
            DebugTimelineLogger.mark(
                "nav.review_handoff.pdf_preview_render_start",
                "targetWidthPx" to REVIEW_HANDOFF_TARGET_WIDTH_PX
            )
            val bitmap = handoffRenderCoordinator.renderFirstPage(
                uri = pendingPreview.uri,
                targetWidthPx = REVIEW_HANDOFF_TARGET_WIDTH_PX
            )
            if (
                scanFlow.pendingPdfPreview == pendingPreview &&
                !scanFlow.finalReady
            ) {
                if (bitmap != null) {
                    DebugTimelineLogger.mark("nav.review_handoff.pdf_preview_ready")
                    scanFlow.handoffPreview = PostScanHandoffPreview(
                        bitmap = bitmap,
                        // The import path renders the first page and only the first page, so its
                        // snapshot says so rather than leaving the number to be assumed.
                        pageIndex = 0,
                        pageCount = pendingPreview.pageCount,
                        // This curtain runs before a session exists, so there is no name yet. An
                        // empty field is the truth; the screen title never was.
                        documentName = ""
                    )
                } else {
                    DebugTimelineLogger.mark("nav.review_handoff.pdf_preview_unavailable")
                }
                scanFlow.stage = ScanFlowStage.PreparingReview
                scanFlow.beginPreparingReview(PreparingReviewSource.Scan, null)
                withFrameNanos { }
                DebugTimelineLogger.mark("nav.review_handoff.pdf_preview_first_frame")
                scanViewModel.onScannerResult(scannerResult)
            }
        }
    } else {
        scanViewModel.onScannerResult(scannerResult)
    }
}
