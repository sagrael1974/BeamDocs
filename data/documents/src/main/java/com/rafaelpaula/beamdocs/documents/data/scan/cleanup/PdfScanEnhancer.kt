package com.rafaelpaula.beamdocs.documents.data.scan.cleanup

interface PdfScanEnhancer {
    suspend fun enhanceScannedPdf(inputPath: String): ScanCleanupResult
}
