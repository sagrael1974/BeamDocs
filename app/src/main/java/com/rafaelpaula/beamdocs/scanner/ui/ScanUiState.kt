package com.rafaelpaula.beamdocs.scanner.ui

sealed class ScanUiState {
    data object Idle : ScanUiState()
    data object Scanning : ScanUiState()
    data object Saving : ScanUiState()
    data class RenameRequest(val defaultName: String, val pdfUri: android.net.Uri, val pageCount: Int) : ScanUiState()
    data class Success(val documentId: Long) : ScanUiState()
    data object Cancelled : ScanUiState()
    data class Error(val message: String) : ScanUiState()
}
