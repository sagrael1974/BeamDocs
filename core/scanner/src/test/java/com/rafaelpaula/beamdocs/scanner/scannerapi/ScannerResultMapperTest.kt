package com.rafaelpaula.beamdocs.scanner.scannerapi

import android.app.Activity
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.mockito.kotlin.mock

class ScannerResultMapperTest {
    @Test
    fun `non result ok maps to cancelled`() {
        val result = ScannerResultMapper.fromParsedResult(
            resultCode = Activity.RESULT_CANCELED,
            pdfUri = mock(),
            pageCount = 1
        )

        assertSame(ScannerResult.Cancelled, result)
    }

    @Test
    fun `ok with null pdf maps to scan failed`() {
        val result = ScannerResultMapper.fromParsedResult(
            resultCode = Activity.RESULT_OK,
            pdfUri = null,
            pageCount = 1
        )

        assertSame(ScannerResult.ScanFailed, result)
    }

    @Test
    fun `ok with missing page count maps to scan failed`() {
        val result = ScannerResultMapper.fromParsedResult(
            resultCode = Activity.RESULT_OK,
            pdfUri = mock(),
            pageCount = null
        )

        assertSame(ScannerResult.ScanFailed, result)
    }

    @Test
    fun `ok with pdf maps to pdf ready`() {
        val uri = mock<Uri>()

        val result = ScannerResultMapper.fromParsedResult(
            resultCode = Activity.RESULT_OK,
            pdfUri = uri,
            pageCount = 2
        )

        val ready = result as ScannerResult.PdfReady
        assertSame(uri, ready.uri.unwrapForOperation())
        assertEquals(2, ready.pageCount)
    }

    @Test
    fun `start failure maps to scanner unavailable`() {
        assertSame(ScannerResult.ScannerUnavailable, ScannerResultMapper.fromStartFailure())
    }

    @Test
    fun `start send failure maps to scan failed`() {
        assertSame(ScannerResult.ScanFailed, ScannerResultMapper.fromStartSendFailure())
    }
}
