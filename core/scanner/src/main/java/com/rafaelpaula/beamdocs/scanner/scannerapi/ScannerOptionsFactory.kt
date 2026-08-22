package com.rafaelpaula.beamdocs.scanner.scannerapi

import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import javax.inject.Inject

data class ScannerOptionsSpec(
    val scannerMode: Int = GmsDocumentScannerOptions.SCANNER_MODE_FULL,
    val resultFormats: List<Int> = listOf(GmsDocumentScannerOptions.RESULT_FORMAT_PDF),
    val isGalleryImportAllowed: Boolean = false,
    val pageLimit: Int
)

class ScannerOptionsFactory @Inject constructor() {
    fun spec(pageLimit: Int): ScannerOptionsSpec =
        ScannerOptionsSpec(pageLimit = pageLimit.coerceAtLeast(1))

    fun build(pageLimit: Int): GmsDocumentScannerOptions {
        val spec = spec(pageLimit)
        return GmsDocumentScannerOptions.Builder()
            .setScannerMode(spec.scannerMode)
            .setResultFormats(spec.resultFormats.single())
            .setGalleryImportAllowed(spec.isGalleryImportAllowed)
            .setPageLimit(spec.pageLimit)
            .build()
    }
}
