package com.rafaelpaula.beamdocs.navigation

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
