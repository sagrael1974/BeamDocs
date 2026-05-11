package com.rafaelpaula.beamdocs.scanner.ui

sealed class ScanUiState {
    data object Idle : ScanUiState()
    data object Scanning : ScanUiState()
    data object Saving : ScanUiState()
    data class Success(val documentId: Long) : ScanUiState()
    data class ImportSuccess(val documentId: Long) : ScanUiState()
    data object Cancelled : ScanUiState()
    data class Error(val error: ScanError) : ScanUiState()
}
