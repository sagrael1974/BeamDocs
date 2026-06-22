package com.rafaelpaula.beamdocs.scanner.ui

sealed class ScanUiState {
    data object Idle : ScanUiState()
    data object Scanning : ScanUiState()
    data object Saving : ScanUiState()
    data class ReviewSessionReady(val sessionId: String) : ScanUiState()
    data class ImportReviewSessionReady(val sessionId: String) : ScanUiState()
    data object Cancelled : ScanUiState()
    data class Error(val error: ScanError) : ScanUiState()
}

sealed interface ScanUiEffect {
    data class LaunchScanner(
        val pageLimit: Int
    ) : ScanUiEffect
}
