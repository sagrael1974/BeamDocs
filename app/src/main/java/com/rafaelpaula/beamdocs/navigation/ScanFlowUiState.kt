package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.ui.debug.DebugTimelineLogger
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanHandoffPreview
import com.rafaelpaula.beamdocs.scanner.ui.ScanUiState

internal enum class PreparingReviewSource {
    Scan,
    Import
}

internal data class PreparingReviewTransition(
    val sessionId: String? = null,
    val source: PreparingReviewSource,
    val tookLong: Boolean = false
)

internal data class PendingPdfReviewPreview(
    val uri: OperationalUri,
    val pageCount: Int
)

/**
 * The scan/import acquisition state the shell owns from the launch of the
 * scanner to the moment post-scan review has its final content: the stage, the
 * covers painted over the app, and the preview handed across the navigation.
 *
 * It is a holder, not a ViewModel. Every field is a [MutableState] created by
 * [rememberScanFlowUiState] with the same remember/rememberSaveable key the
 * value had when it lived in `NavGraph`, so what survives recomposition and
 * process death is unchanged.
 */
@Stable
internal class ScanFlowUiState(
    stageState: MutableState<ScanFlowStage>,
    externalCaptureCoverVisibleState: MutableState<Boolean>,
    pendingScanLaunchState: MutableState<Boolean>,
    pendingImportLaunchState: MutableState<Boolean>,
    preparingReviewSourceState: MutableState<PreparingReviewSource?>,
    preparingReviewSessionIdState: MutableState<String?>,
    preparingReviewTookLongState: MutableState<Boolean>,
    handoffPreviewState: MutableState<PostScanHandoffPreview?>,
    pendingPdfPreviewState: MutableState<PendingPdfReviewPreview?>,
    finalContentReadyState: MutableState<Boolean>,
    finalReadyState: MutableState<Boolean>,
    postScanExitCoverVisibleState: MutableState<Boolean>
) {
    var stage by stageState
    var externalCaptureCoverVisible by externalCaptureCoverVisibleState
    var pendingScanLaunch by pendingScanLaunchState
    var pendingImportLaunch by pendingImportLaunchState
    var preparingReviewSource by preparingReviewSourceState
    var preparingReviewSessionId by preparingReviewSessionIdState
    var preparingReviewTookLong by preparingReviewTookLongState
    var handoffPreview by handoffPreviewState
    var pendingPdfPreview by pendingPdfPreviewState
    var finalContentReady by finalContentReadyState
    var finalReady by finalReadyState
    var postScanExitCoverVisible by postScanExitCoverVisibleState
    var slowImportReviewExposed by mutableStateOf(false)

    val preparingReviewTransition: PreparingReviewTransition?
        get() = preparingReviewSource?.let { source ->
            PreparingReviewTransition(
                sessionId = preparingReviewSessionId,
                source = source,
                tookLong = preparingReviewTookLong
            )
        }

    val active: Boolean
        get() = stage != ScanFlowStage.Idle

    /** The external scanner owns the screen: it is being launched, or its result is awaited. */
    val externalScannerOpen: Boolean
        get() = stage == ScanFlowStage.LaunchingScanner || stage == ScanFlowStage.WaitingForResult

    val showExternalCaptureCover: Boolean
        get() = externalCaptureCoverVisible && preparingReviewTransition == null

    /** True while any part of the flow still holds the app away from idle. */
    val hasPendingTransition: Boolean
        get() = stage != ScanFlowStage.Idle ||
            preparingReviewSource != null ||
            preparingReviewSessionId != null ||
            externalCaptureCoverVisible ||
            postScanExitCoverVisible ||
            pendingImportLaunch

    /** Drops the handoff preview and both readiness flags. */
    fun clearReviewHandoff() {
        handoffPreview = null
        pendingPdfPreview = null
        finalContentReady = false
        finalReady = false
    }

    fun clearPreparingReview() {
        slowImportReviewExposed = false
        DebugTimelineLogger.mark("nav.preparing_review.clear")
        preparingReviewSource = null
        preparingReviewSessionId = null
        preparingReviewTookLong = false
        clearReviewHandoff()
    }

    fun beginPreparingReview(source: PreparingReviewSource, sessionId: String?) {
        slowImportReviewExposed = false
        val keepCurrentHandoffPreview = preparingReviewSource == source && preparingReviewSource != null ||
            handoffPreview != null
        DebugTimelineLogger.mark(
            "nav.preparing_review.begin",
            "source" to source,
            "sessionIdKnown" to (sessionId != null)
        )
        if (source == PreparingReviewSource.Scan) {
            stage = ScanFlowStage.PreparingReview
        }
        externalCaptureCoverVisible = false
        if (!keepCurrentHandoffPreview) {
            handoffPreview = null
            pendingPdfPreview = null
        }
        finalContentReady = false
        finalReady = false
        preparingReviewSource = source
        preparingReviewSessionId = sessionId
        preparingReviewTookLong = false
    }

    /**
     * Returns the flow to idle without the clear telemetry mark.
     *
     * [keepPostScanExitCover] leaves the post-scan exit cover up. The reset that
     * runs once the shell is back on a top-level route fires during the post-scan
     * exit, not after it, so clearing the cover here would always beat the frame
     * it is waiting for.
     */
    fun resetToIdle(keepPostScanExitCover: Boolean = false) {
        slowImportReviewExposed = false
        stage = ScanFlowStage.Idle
        externalCaptureCoverVisible = false
        pendingImportLaunch = false
        preparingReviewSource = null
        preparingReviewSessionId = null
        preparingReviewTookLong = false
        clearReviewHandoff()
        if (!keepPostScanExitCover) {
            postScanExitCoverVisible = false
        }
    }
}

/** A scan or an import owns the screen: running, being launched, or handing over to its review. */
internal fun ScanFlowUiState.documentAcquisitionInProgress(scanState: ScanUiState): Boolean =
    scanState !is ScanUiState.Idle ||
        active ||
        preparingReviewTransition != null ||
        externalCaptureCoverVisible ||
        pendingScanLaunch ||
        pendingImportLaunch

@Composable
internal fun rememberScanFlowUiState(): ScanFlowUiState {
    val stage = rememberSaveable { mutableStateOf(ScanFlowStage.Idle) }
    val externalCaptureCoverVisible = rememberSaveable { mutableStateOf(false) }
    val pendingScanLaunch = remember { mutableStateOf(false) }
    val pendingImportLaunch = remember { mutableStateOf(false) }
    val preparingReviewSource = rememberSaveable { mutableStateOf<PreparingReviewSource?>(null) }
    val preparingReviewSessionId = rememberSaveable { mutableStateOf<String?>(null) }
    val preparingReviewTookLong = rememberSaveable { mutableStateOf(false) }
    val handoffPreview = remember { mutableStateOf<PostScanHandoffPreview?>(null) }
    val pendingPdfPreview = remember { mutableStateOf<PendingPdfReviewPreview?>(null) }
    val finalContentReady = remember { mutableStateOf(false) }
    val finalReady = remember { mutableStateOf(false) }
    val postScanExitCoverVisible = remember { mutableStateOf(false) }
    return remember {
        ScanFlowUiState(
            stageState = stage,
            externalCaptureCoverVisibleState = externalCaptureCoverVisible,
            pendingScanLaunchState = pendingScanLaunch,
            pendingImportLaunchState = pendingImportLaunch,
            preparingReviewSourceState = preparingReviewSource,
            preparingReviewSessionIdState = preparingReviewSessionId,
            preparingReviewTookLongState = preparingReviewTookLong,
            handoffPreviewState = handoffPreview,
            pendingPdfPreviewState = pendingPdfPreview,
            finalContentReadyState = finalContentReady,
            finalReadyState = finalReady,
            postScanExitCoverVisibleState = postScanExitCoverVisible
        )
    }
}
