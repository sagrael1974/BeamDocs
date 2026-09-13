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
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionCoverage
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionResult
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionSource
import com.rafaelpaula.beamdocs.core.ocr.OcrPageCoverage
import com.rafaelpaula.beamdocs.core.ocr.OcrPageOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CanonicalOcrLayoutCodecTest {

    @Test
    fun `builds canonical pages blocks and lines from structured extraction`() {
        val layout = CanonicalOcrLayoutBuilder.fromExtraction(
            OcrExtractionResult(
                text = "Invoice\nTotal 123,45 EUR\n\nFooter",
                coverage = OcrExtractionCoverage.uniform(2, OcrPageOutcome.OCR_TEXT),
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
    fun `builder keeps original page indices and page sources and leaves skipped pages to the coverage`() {
        val coverage = OcrExtractionCoverage(
            totalPages = 4,
            pages = listOf(
                OcrPageCoverage(0, OcrPageOutcome.NATIVE_TEXT),
                OcrPageCoverage(1, OcrPageOutcome.SKIPPED_BY_BUDGET),
                OcrPageCoverage(2, OcrPageOutcome.OCR_TEXT),
                OcrPageCoverage(3, OcrPageOutcome.OCR_FAILED)
            )
        )

        val layout = CanonicalOcrLayoutBuilder.fromExtraction(
            OcrExtractionResult(
                text = "Native page\n\nScanned page",
                coverage = coverage,
                blocks = listOf(block(pageIndex = 0, text = "Native page"), block(pageIndex = 2, text = "Scanned page"))
            )
        )

        assertEquals(CanonicalOcrLayoutContract.LAYOUT_VERSION, layout.layoutVersion)
        assertEquals(listOf(0, 2, 3), layout.pages.map { it.pageIndex })
        assertEquals(listOf("NATIVE_PDF_TEXT", "OCR", "OCR"), layout.pages.map { it.source })
        assertEquals(listOf("p2_b0"), layout.pages[1].blocks.map { it.id })
        assertTrue(layout.pages[2].blocks.isEmpty())
        assertEquals(coverage, layout.coverage)
        assertEquals("Native page\n\nScanned page", layout.extractedTextSnapshot)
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
        assertTrue(encoded.contains("\"layoutVersion\":2"))
        assertTrue(encoded.contains("\"bbox\""))
        assertFalse(encoded.contains("\"coverage\""))
    }

    @Test
    fun `round trip preserves failed and skipped page coverage`() {
        val layout = CanonicalOcrLayoutBuilder.fromExtraction(
            OcrExtractionResult(
                text = "Scanned page",
                coverage = OcrExtractionCoverage(
                    totalPages = 3,
                    pages = listOf(
                        OcrPageCoverage(0, OcrPageOutcome.OCR_TEXT),
                        OcrPageCoverage(1, OcrPageOutcome.OCR_FAILED),
                        OcrPageCoverage(2, OcrPageOutcome.SKIPPED_BY_BUDGET)
                    )
                ),
                blocks = listOf(block(pageIndex = 0, text = "Scanned page"))
            )
        )

        val decoded = CanonicalOcrLayoutCodec.decode(CanonicalOcrLayoutCodec.encode(layout))

        assertEquals(layout, decoded)
        assertEquals(listOf(1), decoded.coverage?.failedPageIndices)
        assertEquals(listOf(2), decoded.coverage?.skippedPageIndices)
    }

    @Test
    fun `a version 1 layout without coverage still decodes and its coverage is unknown`() {
        val legacy = """{"layoutVersion":1,"readingOrderVersion":1,"pages":[{"pageIndex":0,"width":null,""" +
            """"height":null,"coordUnit":"UNKNOWN","source":"OCR","blocks":[{"id":"p0_b0","text":"Invoice",""" +
            """"bbox":null,"corners":[],"angleDeg":null,"readingOrderIndex":0,"source":"OCR","lines":[{""" +
            """"id":"p0_b0_l0","text":"Invoice","bbox":null,"corners":[],"angleDeg":null,""" +
            """"readingOrderIndex":0,"source":"OCR"}]}]}]}"""

        val decoded = CanonicalOcrLayoutCodec.decode(legacy)

        assertEquals(1, decoded.layoutVersion)
        assertEquals("Invoice", decoded.extractedTextSnapshot)
        assertNull(decoded.coverage)
    }

    @Test
    fun `coverage that does not describe every page once decodes as unknown`() {
        val missingPage = """{"layoutVersion":2,"readingOrderVersion":1,"pages":[],"coverage":""" +
            """{"totalPages":3,"pages":[{"pageIndex":0,"outcome":"OCR_TEXT"},{"pageIndex":2,"outcome":"OCR_TEXT"}]}}"""
        val unknownOutcome = """{"layoutVersion":2,"readingOrderVersion":1,"pages":[],"coverage":""" +
            """{"totalPages":1,"pages":[{"pageIndex":0,"outcome":"REPAIRED"}]}}"""

        assertNull(CanonicalOcrLayoutCodec.decode(missingPage).coverage)
        assertNull(CanonicalOcrLayoutCodec.decode(unknownOutcome).coverage)
    }

    @Test
    fun `hash is stable for identical layout and changes when text or coverage changes`() {
        val first = CanonicalOcrLayoutBuilder.fromExtraction(textOnly("Invoice", OcrPageOutcome.OCR_TEXT))
        val same = CanonicalOcrLayoutBuilder.fromExtraction(textOnly("Invoice", OcrPageOutcome.OCR_TEXT))
        val changed = CanonicalOcrLayoutBuilder.fromExtraction(textOnly("Receipt", OcrPageOutcome.OCR_TEXT))
        val otherCoverage = first.copy(
            coverage = OcrExtractionCoverage.uniform(1, OcrPageOutcome.NATIVE_TEXT)
        )

        assertEquals(CanonicalOcrLayoutCodec.layoutHash(first), CanonicalOcrLayoutCodec.layoutHash(same))
        assertNotEquals(CanonicalOcrLayoutCodec.layoutHash(first), CanonicalOcrLayoutCodec.layoutHash(changed))
        assertNotEquals(CanonicalOcrLayoutCodec.layoutHash(first), CanonicalOcrLayoutCodec.layoutHash(otherCoverage))
        assertEquals(
            CanonicalOcrLayoutCodec.extractedTextHash("Invoice"),
            CanonicalOcrLayoutCodec.extractedTextHash(" Invoice ")
        )
    }

    @Test
    fun `fallback preserves flat text paragraphs when structured blocks are missing`() {
        val layout = CanonicalOcrLayoutBuilder.fromExtraction(
            textOnly("Header\nDate 2026-06-04\n\nPayment block", OcrPageOutcome.OCR_TEXT)
        )

        assertFalse(layout.pages.single().blocks.isEmpty())
        assertEquals(2, layout.pages.single().blocks.size)
        assertEquals("Header\nDate 2026-06-04\n\nPayment block", layout.extractedTextSnapshot)
    }

    private fun textOnly(text: String, outcome: OcrPageOutcome) =
        OcrExtractionResult(text = text, coverage = OcrExtractionCoverage.uniform(1, outcome))

    private fun block(pageIndex: Int, text: String) =
        OcrExtractedTextBlock(
            pageIndex = pageIndex,
            blockIndex = 0,
            lines = listOf(OcrExtractedTextLine(text, pageIndex = pageIndex, blockIndex = 0, lineIndex = 0))
        )
}
