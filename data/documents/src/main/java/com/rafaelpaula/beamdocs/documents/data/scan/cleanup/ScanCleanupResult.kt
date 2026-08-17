package com.rafaelpaula.beamdocs.documents.data.scan.cleanup

sealed interface ScanCleanupResult {
    data class Enhanced(val filePath: String) : ScanCleanupResult
    data class Skipped(val reason: ScanCleanupReason) : ScanCleanupResult
    data class Failed(val reason: ScanCleanupReason) : ScanCleanupResult
}
