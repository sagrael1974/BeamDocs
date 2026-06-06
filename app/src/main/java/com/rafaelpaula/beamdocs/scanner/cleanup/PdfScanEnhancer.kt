package com.rafaelpaula.beamdocs.scanner.cleanup

interface PdfScanEnhancer {
    suspend fun enhanceScannedPdf(inputPath: String): ScanCleanupResult
}
