package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionSource
import com.rafaelpaula.beamdocs.core.ocr.OcrSourceFallbackReason
import com.rafaelpaula.beamdocs.core.ocr.OcrSourceTriagePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrSourceTriagePolicyTest {

    @Test
    fun `accepts meaningful native pdf text before OCR`() {
        val report = OcrSourceTriagePolicy.evaluateNativeText(
            listOf(
                """
                    Invoice FV/123/2026
                    Seller ACME Energy GmbH
                    Invoice date 14.05.2026
                    Total due 123,45 EUR
                    Bank transfer reference 123456
                """.trimIndent()
            )
        )

        assertTrue(report.nativeTextAttempted)
        assertEquals(OcrExtractionSource.NATIVE_PDF_TEXT, report.selectedSource)
        assertNull(report.fallbackReason)
        assertEquals(OcrExtractionSource.NATIVE_PDF_TEXT, report.pageDecisions.single().selectedSource)
        assertEquals(OcrSourceFallbackReason.NATIVE_TEXT_ACCEPTED, report.pageDecisions.single().reason)
    }

    @Test
    fun `falls back to OCR when a native page is missing useful text`() {
        val report = OcrSourceTriagePolicy.evaluateNativeText(
            listOf(
                """
                    Insurance policy
                    InterRisk policy number 892179
                    Valid from 2021-08-24
                    Premium total 451,20 PLN
                """.trimIndent(),
                ""
            )
        )

        assertTrue(report.nativeTextAttempted)
        assertEquals(OcrExtractionSource.OCR, report.selectedSource)
        assertEquals(OcrSourceFallbackReason.NATIVE_TEXT_PAGE_TOO_SHORT, report.fallbackReason)
        assertEquals(2, report.pageDecisions.size)
        assertEquals(true, report.pageDecisions.all { it.selectedSource == OcrExtractionSource.OCR })
    }

    @Test
    fun `reports native unavailable without attempting native extraction`() {
        val report = OcrSourceTriagePolicy.nativeUnavailable(pageCount = 3)

        assertFalse(report.nativeTextAttempted)
        assertEquals(OcrExtractionSource.OCR, report.selectedSource)
        assertEquals(OcrSourceFallbackReason.NATIVE_TEXT_UNAVAILABLE, report.fallbackReason)
        assertEquals(3, report.pageDecisions.size)
    }

    @Test
    fun `keeps born digital short fragments on OCR fallback instead of trusting weak native text`() {
        val report = OcrSourceTriagePolicy.evaluateNativeText(listOf("Invoice"))

        assertEquals(OcrExtractionSource.OCR, report.selectedSource)
        assertEquals(OcrSourceFallbackReason.NATIVE_TEXT_PAGE_TOO_SHORT, report.fallbackReason)
    }
}
