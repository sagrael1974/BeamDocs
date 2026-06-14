package com.rafaelpaula.beamdocs.scanner.scannerapi

import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ScannerOptionsFactoryTest {
    private val factory = ScannerOptionsFactory()

    @Test
    fun `spec uses full scanner mode for cleanup contract`() {
        assertEquals(
            GmsDocumentScannerOptions.SCANNER_MODE_FULL,
            factory.spec(pageLimit = 3).scannerMode
        )
    }

    @Test
    fun `spec requests pdf result format only`() {
        assertEquals(
            listOf(GmsDocumentScannerOptions.RESULT_FORMAT_PDF),
            factory.spec(pageLimit = 3).resultFormats
        )
    }

    @Test
    fun `spec disables gallery import`() {
        assertFalse(factory.spec(pageLimit = 3).isGalleryImportAllowed)
    }

    @Test
    fun `spec coerces page limit to at least one`() {
        assertEquals(1, factory.spec(pageLimit = 0).pageLimit)
        assertEquals(4, factory.spec(pageLimit = 4).pageLimit)
    }
}
