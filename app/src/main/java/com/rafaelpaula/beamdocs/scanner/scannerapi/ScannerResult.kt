package com.rafaelpaula.beamdocs.scanner.scannerapi

import android.app.Activity
import android.net.Uri

sealed interface ScannerResult {
    data object Cancelled : ScannerResult
    data object ScannerUnavailable : ScannerResult
    data object ScanFailed : ScannerResult
    data class PdfReady(val uri: Uri, val pageCount: Int) : ScannerResult
}

internal object ScannerResultMapper {
    fun fromParsedResult(
        resultCode: Int,
        pdfUri: Uri?,
        pageCount: Int?
    ): ScannerResult {
        if (resultCode != Activity.RESULT_OK) return ScannerResult.Cancelled
        return if (pdfUri != null && pageCount != null) {
            ScannerResult.PdfReady(uri = pdfUri, pageCount = pageCount)
        } else {
            ScannerResult.ScanFailed
        }
    }

    fun fromStartFailure(): ScannerResult.ScannerUnavailable = ScannerResult.ScannerUnavailable
}
