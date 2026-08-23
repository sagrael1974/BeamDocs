package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.mutableStateOf

/**
 * A scan-flow holder built from plain state, for pure-JVM tests.
 *
 * Fields are set directly instead of through [ScanFlowUiState.beginPreparingReview]:
 * its telemetry mark reaches SystemClock, which no pure-JVM test in this module
 * can call.
 */
internal fun testScanFlowUiState() = ScanFlowUiState(
    stageState = mutableStateOf(ScanFlowStage.Idle),
    externalCaptureCoverVisibleState = mutableStateOf(false),
    pendingScanLaunchState = mutableStateOf(false),
    pendingImportLaunchState = mutableStateOf(false),
    preparingReviewSourceState = mutableStateOf(null),
    preparingReviewSessionIdState = mutableStateOf(null),
    preparingReviewTookLongState = mutableStateOf(false),
    handoffPreviewState = mutableStateOf(null),
    pendingPdfPreviewState = mutableStateOf(null),
    finalContentReadyState = mutableStateOf(false),
    finalReadyState = mutableStateOf(false),
    postScanExitCoverVisibleState = mutableStateOf(false)
)
