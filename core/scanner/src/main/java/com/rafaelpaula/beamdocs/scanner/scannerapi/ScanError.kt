package com.rafaelpaula.beamdocs.scanner.scannerapi

sealed class ScanError {
    data object Cancelled : ScanError()
    data class Failed(val cause: Throwable? = null, val message: String? = null) : ScanError()
}
