package com.rafaelpaula.beamdocs.documents.ui.contract

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Test

class DocumentViewerContractTest {
    @Test
    fun `layout copies input blocks into an immutable presentation snapshot`() {
        val source = mutableListOf(
            OcrLayoutBlockUi("OCR", NormalizedBoundsUi(0f, 0f, 1f, 1f))
        )

        val layout = OcrLayoutUi(source)
        source.clear()

        assertEquals(1, layout.blocks.size)
        assertNotSame(source, layout.blocks)
    }

    @Test(expected = UnsupportedOperationException::class)
    fun `layout blocks cannot be mutated through a cast`() {
        val layout = OcrLayoutUi(
            listOf(OcrLayoutBlockUi("OCR", NormalizedBoundsUi(0f, 0f, 1f, 1f)))
        )

        @Suppress("UNCHECKED_CAST")
        (layout.blocks as MutableList<OcrLayoutBlockUi>).clear()
    }

    @Test
    fun `ocr presentation state toString redacts raw recognized text`() {
        val rawText = "Private invoice number 12345"
        val state = OcrUiState.Ready(
            text = rawText,
            layout = OcrLayoutUi(
                listOf(OcrLayoutBlockUi(rawText, NormalizedBoundsUi(0f, 0f, 1f, 1f)))
            )
        )

        val debugString = state.toString()

        assertFalse(debugString.contains(rawText))
        assertFalse(debugString.contains("12345"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `normalized bounds reject values outside the document range`() {
        NormalizedBoundsUi(left = -0.01f, top = 0f, right = 1f, bottom = 1f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `normalized bounds reject inverted horizontal edges`() {
        NormalizedBoundsUi(left = 0.8f, top = 0f, right = 0.2f, bottom = 1f)
    }
}
