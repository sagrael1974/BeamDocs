package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextQuality
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextSource
import org.junit.Assert.assertEquals
import org.junit.Test

class TextCleanerTest {

    private val cleaner = TextCleaner()

    @Test
    fun `should build document text while preserving raw and normalized line views`() {
        val text = """
            Poczta Polska

            PEŁNOMOCNICTWO POCZTOWE
        """.trimIndent()

        val documentText = cleaner.cleanToDocumentText(text)

        assertEquals(text, documentText.rawText)
        assertEquals("Poczta Polska PEŁNOMOCNICTWO POCZTOWE", documentText.extractionReady)
        assertEquals("poczta polska pelnomocnictwo pocztowe", documentText.matchingReady)
        assertEquals(listOf("Poczta Polska", "PEŁNOMOCNICTWO POCZTOWE"), documentText.rawLines)
        assertEquals(listOf("poczta polska", "pelnomocnictwo pocztowe"), documentText.normalizedLines)
        assertEquals(0, documentText.lines[0].lineIndex)
        assertEquals(1, documentText.lines[1].lineIndex)
        assertEquals(OcrTextSource.OCR, documentText.source)
        assertEquals(OcrTextQuality.UNKNOWN, documentText.quality)
    }

    @Test
    fun `legacy cleaned text stays compatible with document text`() {
        val text = "BIG InfoMonitor\nREJESTRU DLUZNIKOW BIG"

        val legacy = cleaner.clean(text)
        val documentText = cleaner.cleanToDocumentText(text)

        assertEquals(legacy.extractionReady, documentText.extractionReady)
        assertEquals(legacy.matchingReady, documentText.matchingReady)
        assertEquals(legacy.rawLines, documentText.rawLines)
        assertEquals(legacy.lines, documentText.normalizedLines)
    }
}
