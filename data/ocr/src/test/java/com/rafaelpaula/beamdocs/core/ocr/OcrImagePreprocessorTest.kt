package com.rafaelpaula.beamdocs.core.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrImagePreprocessorTest {

    @Test
    fun `calculates tone mapping from robust histogram percentiles`() {
        val histogram = IntArray(256)
        histogram[0] = 1
        histogram[40] = 20
        histogram[210] = 20
        histogram[255] = 1

        val toneMapping = OcrImagePreprocessor.calculateToneMapping(histogram, pixelCount = 42)

        assertEquals(40, toneMapping.blackPoint)
        assertEquals(210, toneMapping.whitePoint)
        assertTrue(toneMapping.usesHistogramStretch)
    }

    @Test
    fun `ignores nearly flat histograms to avoid amplifying blank pages`() {
        val histogram = IntArray(256)
        histogram[235] = 100
        histogram[240] = 100

        val toneMapping = OcrImagePreprocessor.calculateToneMapping(histogram, pixelCount = 200)

        assertEquals(0, toneMapping.blackPoint)
        assertEquals(255, toneMapping.whitePoint)
        assertFalse(toneMapping.usesHistogramStretch)
    }

    @Test
    fun `maps low contrast document gray range into stronger OCR contrast`() {
        val toneMapping = OcrImagePreprocessor.ToneMapping(blackPoint = 80, whitePoint = 180)

        val darkText = OcrImagePreprocessor.mapGray(80, toneMapping)
        val lightPaper = OcrImagePreprocessor.mapGray(180, toneMapping)
        val midGray = OcrImagePreprocessor.mapGray(130, toneMapping)

        assertEquals(0, darkText)
        assertEquals(255, lightPaper)
        assertTrue(midGray in 120..135)
    }

    @Test
    fun `tone mapping can represent useless narrow spread`() {
        val toneMapping = OcrImagePreprocessor.ToneMapping(blackPoint = 120, whitePoint = 130)

        assertFalse(toneMapping.usesHistogramStretch)
    }
}
