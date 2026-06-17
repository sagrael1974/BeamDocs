package com.rafaelpaula.beamdocs.core.file

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfPageFormatInspectorTest {
    private val inspector = PdfPageFormatInspector()

    @Test
    fun `summarizes all portrait A4 pages`() {
        val result = inspector.inspect(
            listOf(
                PdfPageSize(widthPt = 595, heightPt = 842),
                PdfPageSize(widthPt = 596, heightPt = 841)
            )
        )

        assertEquals(2, result.pageCount)
        assertTrue(result.allPagesA4)
        assertTrue(result.allPagesPortraitA4)
        assertFalse(result.allPagesLandscapeA4Equivalent)
        assertTrue(result.hasMixedPageSizes)
        assertFalse(result.hasRotation)
        assertEquals(0, result.nonA4PageCount)
        assertEquals(1, result.maxDeviationPt)
    }

    @Test
    fun `summarizes landscape A4 equivalent as non portrait for v1`() {
        val result = inspector.inspect(
            listOf(
                PdfPageSize(widthPt = 842, heightPt = 595),
                PdfPageSize(widthPt = 843, heightPt = 594)
            )
        )

        assertTrue(result.allPagesA4)
        assertFalse(result.allPagesPortraitA4)
        assertTrue(result.allPagesLandscapeA4Equivalent)
        assertEquals(0, result.nonA4PageCount)
    }

    @Test
    fun `counts non A4 mixed pages and rotation metadata`() {
        val result = inspector.inspect(
            listOf(
                PdfPageSize(widthPt = 595, heightPt = 842),
                PdfPageSize(widthPt = 612, heightPt = 792, rotationDegrees = 90)
            )
        )

        assertFalse(result.allPagesA4)
        assertFalse(result.allPagesPortraitA4)
        assertFalse(result.allPagesLandscapeA4Equivalent)
        assertTrue(result.hasMixedPageSizes)
        assertTrue(result.hasRotation)
        assertEquals(1, result.nonA4PageCount)
        assertEquals(50, result.maxDeviationPt)
    }
}
