package com.rafaelpaula.beamdocs.navigation

import com.rafaelpaula.beamdocs.core.navigation.Routes
import kotlinx.coroutines.delay

internal enum class ScanFlowStage {
    Idle,
    LaunchingScanner,
    WaitingForResult,
    PreparingReview,
    ReviewRouteLoading
}

internal enum class ScanFlowShellMessage {
    ScannerLoading
}

internal fun scanFlowShellMessage(stage: ScanFlowStage): ScanFlowShellMessage? =
    when (stage) {
        ScanFlowStage.LaunchingScanner,
        ScanFlowStage.WaitingForResult -> ScanFlowShellMessage.ScannerLoading
        ScanFlowStage.Idle,
        ScanFlowStage.PreparingReview,
        ScanFlowStage.ReviewRouteLoading -> null
    }

/**
 * How long the post-scan exit cover may wait for the documents list before the
 * shell drops it anyway. The cover has exactly one intended sink - the first
 * frame of the documents list - and this is its safety valve, so a navigation
 * that never reaches that sink cannot strand the app under a blank surface.
 */
internal const val POST_SCAN_EXIT_COVER_TIMEOUT_MILLIS = 1_200L

/** Only removes the curtain: the session continues and owns explicit discard confirmation. */
internal suspend fun ScanFlowUiState.exposeSlowImportReview(route: String?) {
    if (route != Routes.POST_SCAN_REVIEW_SESSION || preparingReviewSource != PreparingReviewSource.Import) return
    val sessionId = preparingReviewSessionId ?: return
    delay(PREPARING_REVIEW_LONG_DELAY_MILLIS)
    if (preparingReviewSessionId == sessionId && !finalReady) {
        slowImportReviewExposed = true
    }
}

/**
 * True while the post-scan exit cover must survive the reset that a top-level
 * route triggers.
 *
 * Landing back on the documents list is not a stale transition, it is the
 * post-scan exit itself: the cover was raised for exactly this navigation and
 * only the list's first frame may take it down. Any other top-level route means
 * the user left the exit path, so the cover has no sink left and is cleared with
 * the rest of the flow.
 */
internal fun shouldKeepPostScanExitCover(
    route: String?,
    postScanExitCoverVisible: Boolean
): Boolean = postScanExitCoverVisible && route == Routes.DOCUMENTS
