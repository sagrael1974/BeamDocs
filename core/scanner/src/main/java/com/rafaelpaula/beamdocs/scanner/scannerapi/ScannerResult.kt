package com.rafaelpaula.beamdocs.scanner.scannerapi

import android.app.Activity
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri

sealed interface ScannerResult {
    data object Cancelled : ScannerResult
    data object ScannerUnavailable : ScannerResult
    data object ScanFailed : ScannerResult
    /**
     * The PDF the ML Kit scanner just wrote. Sealed to its origin (SEC2i-b): the constructor and
     * `copy` are internal, so only [ScannerResultMapper] makes one and no code outside
     * `:core:scanner` main can type an arbitrary URI as a scan. Tests use the module's test fixtures.
     */
    @ConsistentCopyVisibility
    data class PdfReady internal constructor(val uri: OperationalUri, val pageCount: Int) : ScannerResult {
        /** The same PDF typed as the ML Kit scanner's own output, the only thing [ScannerOutputCleaner] takes. */
        val output: ScannerOutput get() = ScannerOutput(uri)
    }
}

internal object ScannerResultMapper {
    fun fromParsedResult(
        resultCode: Int,
        pdfUri: android.net.Uri?,
        pageCount: Int?
    ): ScannerResult {
        if (resultCode != Activity.RESULT_OK) return ScannerResult.Cancelled
        return if (pdfUri != null && pageCount != null) {
            ScannerResult.PdfReady(uri = OperationalUri.from(pdfUri), pageCount = pageCount)
        } else {
            ScannerResult.ScanFailed
        }
    }

    fun fromStartFailure(): ScannerResult.ScannerUnavailable = ScannerResult.ScannerUnavailable

    /** The scanner launch returned but its start failed: shown as a failed scan, not a cancellation. */
    fun fromStartSendFailure(): ScannerResult.ScanFailed = ScannerResult.ScanFailed
}
