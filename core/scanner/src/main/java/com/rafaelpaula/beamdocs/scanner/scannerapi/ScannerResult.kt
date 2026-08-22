package com.rafaelpaula.beamdocs.scanner.scannerapi

import android.app.Activity
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri

sealed interface ScannerResult {
    data object Cancelled : ScannerResult
    data object ScannerUnavailable : ScannerResult
    data object ScanFailed : ScannerResult
    data class PdfReady(val uri: OperationalUri, val pageCount: Int) : ScannerResult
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
}
