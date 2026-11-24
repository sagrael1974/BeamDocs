package com.rafaelpaula.beamdocs.scanner.scannerapi

import com.rafaelpaula.beamdocs.core.privacy.OperationalUri

/**
 * The test-only way to a scanner result (SEC2i-b). Production code cannot reach it: test fixtures
 * are consumed only through `testImplementation(testFixtures(...))`, which `ScannerOriginSealTest`
 * pins.
 */
object ScannerResultFixtures {
    fun pdfReady(uri: OperationalUri, pageCount: Int = 1): ScannerResult.PdfReady =
        ScannerResult.PdfReady(uri, pageCount)

    fun output(uri: OperationalUri): ScannerOutput = pdfReady(uri).output
}
