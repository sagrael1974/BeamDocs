package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrBlock
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrBox
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayout
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutBuilder
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutCodec
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutContract
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLine
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrPage
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrPoint
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedTextBlock
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedTextLine
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CanonicalOcrLayoutCodecTest {

    @Test
    fun `builds canonical pages blocks and lines from structured extraction`() {
        val layout = CanonicalOcrLayoutBuilder.fromExtraction(
            OcrExtractionResult(
                text = "Invoice\nTotal 123,45 EUR\n\nFooter",
                pageCount = 2,
                successfulPages = 2,
                failedPages = 0,
                blocks = listOf(
                    OcrExtractedTextBlock(
                        pageIndex = 0,
                        blockIndex = 1,
                        lines = listOf(
                            OcrExtractedTextLine("Total 123,45 EUR", pageIndex = 0, blockIndex = 1, lineIndex = 1),
                            OcrExtractedTextLine("Invoice", pageIndex = 0, blockIndex = 1, lineIndex = 0)
                        )
                    ),
                    OcrExtractedTextBlock(
                        pageIndex = 1,
                        blockIndex = 0,
                        lines = listOf(
                            OcrExtractedTextLine("Footer", pageIndex = 1, blockIndex = 0, lineIndex = 0)
                        )
                    )
                )
            )
        )

        assertEquals(2, layout.pages.size)
        assertEquals("p0_b1", layout.pages[0].blocks.single().id)
        assertEquals("Invoice", layout.pages[0].blocks.single().lines[0].text)
        assertEquals("Total 123,45 EUR", layout.pages[0].blocks.single().lines[1].text)
        assertEquals(0, layout.pages[0].blocks.single().readingOrderIndex)
        assertEquals(1, layout.pages[0].blocks.single().lines[1].readingOrderIndex)
        assertEquals("Invoice\nTotal 123,45 EUR\n\nFooter", layout.extractedTextSnapshot)
    }

    @Test
    fun `round trip preserves canonical layout and geometry placeholders`() {
        val layout = CanonicalOcrLayout(
            layoutVersion = CanonicalOcrLayoutContract.LAYOUT_VERSION,
            readingOrderVersion = CanonicalOcrLayoutContract.READING_ORDER_VERSION,
            pages = listOf(
                CanonicalOcrPage(
                    pageIndex = 0,
                    width = 1000,
                    height = 2000,
                    coordUnit = "PX",
                    source = OcrExtractionSource.OCR.name,
                    blocks = listOf(
                        CanonicalOcrBlock(
                            id = "p0_b0",
                            text = "Header",
                            bbox = CanonicalOcrBox(0f, 0f, 100f, 24f),
                            corners = listOf(CanonicalOcrPoint(0f, 0f), CanonicalOcrPoint(100f, 24f)),
                            angleDeg = 0f,
                            readingOrderIndex = 0,
                            source = OcrExtractionSource.OCR.name,
                            lines = listOf(
                                CanonicalOcrLine(
                                    id = "p0_b0_l0",
                                    text = "Header",
                                    bbox = null,
                                    corners = emptyList(),
                                    angleDeg = null,
                                    readingOrderIndex = 0,
                                    source = OcrExtractionSource.OCR.name
                                )
                            )
                        )
                    )
                )
            )
        )

        val encoded = CanonicalOcrLayoutCodec.encode(layout)
        val decoded = CanonicalOcrLayoutCodec.decode(encoded)

        assertEquals(layout, decoded)
        assertTrue(encoded.contains("\"layoutVersion\":1"))
        assertTrue(encoded.contains("\"bbox\""))
    }

    @Test
    fun `hash is stable for identical layout and changes when text changes`() {
        val first = CanonicalOcrLayoutBuilder.fromExtraction(
            OcrExtractionResult(
                text = "Invoice",
                pageCount = 1,
                successfulPages = 1,
                failedPages = 0
            )
        )
        val same = CanonicalOcrLayoutBuilder.fromExtraction(
            OcrExtractionResult(
                text = "Invoice",
                pageCount = 1,
                successfulPages = 1,
                failedPages = 0
            )
        )
        val changed = CanonicalOcrLayoutBuilder.fromExtraction(
            OcrExtractionResult(
                text = "Receipt",
                pageCount = 1,
                successfulPages = 1,
                failedPages = 0
            )
        )

        assertEquals(CanonicalOcrLayoutCodec.layoutHash(first), CanonicalOcrLayoutCodec.layoutHash(same))
        assertNotEquals(CanonicalOcrLayoutCodec.layoutHash(first), CanonicalOcrLayoutCodec.layoutHash(changed))
        assertEquals(
            CanonicalOcrLayoutCodec.extractedTextHash("Invoice"),
            CanonicalOcrLayoutCodec.extractedTextHash(" Invoice ")
        )
    }

    @Test
    fun `fallback preserves flat text paragraphs when structured blocks are missing`() {
        val layout = CanonicalOcrLayoutBuilder.fromExtraction(
            OcrExtractionResult(
                text = "Header\nDate 2026-06-04\n\nPayment block",
                pageCount = 1,
                successfulPages = 1,
                failedPages = 0
            )
        )

        assertFalse(layout.pages.single().blocks.isEmpty())
        assertEquals(2, layout.pages.single().blocks.size)
        assertEquals("Header\nDate 2026-06-04\n\nPayment block", layout.extractedTextSnapshot)
    }
}
