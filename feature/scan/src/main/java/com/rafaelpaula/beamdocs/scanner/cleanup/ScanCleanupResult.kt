package com.rafaelpaula.beamdocs.scanner.cleanup

sealed interface ScanCleanupResult {
    data class Enhanced(val filePath: String) : ScanCleanupResult
    data class Skipped(val reason: ScanCleanupReason) : ScanCleanupResult
    data class Failed(val reason: ScanCleanupReason) : ScanCleanupResult
}
