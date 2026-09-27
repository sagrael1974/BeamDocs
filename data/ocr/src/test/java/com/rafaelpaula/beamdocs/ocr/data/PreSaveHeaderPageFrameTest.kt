package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrBox
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrPoint
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedTextBlock
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractedTextLine
import com.rafaelpaula.beamdocs.core.ocr.OcrPageOutcome
import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.TextCleaner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreSaveHeaderPageFrameTest {

    private val textCleaner = TextCleaner()

    @Test
    fun `a line at the bottom of the header crop sits 40 percent down the page, not at its bottom`() {
        val spec = PreSaveHeaderRenderPolicy.calculate(pageWidth = A4_WIDTH, pageHeight = A4_HEIGHT)
        val cropBottom = spec.height.toFloat()
        val extraction = PreSaveHeaderPageFrame.extraction(
            text = "Title",
            cropBlocks = listOf(block(line("Title", CanonicalOcrBox(96f, cropBottom - 34f, 700f, cropBottom - 4f)))),
            spec = spec,
            pageWidth = A4_WIDTH,
            pageHeight = A4_HEIGHT
        )

        val bounds = requireNotNull(textCleaner.cleanToDocumentText(extraction).lines.single().bounds)

        // Measured against the crop itself the top would be about 0.94: body text.
        assertEquals(0.375f, bounds.top, 0.01f)
        assertEquals(0.397f, bounds.bottom, 0.01f)
        assertEquals(96f / spec.width, bounds.left, 0.001f)
        assertEquals(700f / spec.width, bounds.right, 0.001f)
    }

    @Test
    fun `a crop scaled down for the pixel budget keeps its place on the page`() {
        val spec = PreSaveHeaderRenderPolicy.calculate(pageWidth = 1_000, pageHeight = 20_000)
        val cropBottom = spec.height.toFloat()
        val extraction = PreSaveHeaderPageFrame.extraction(
            text = "Title",
            cropBlocks = listOf(block(line("Title", CanonicalOcrBox(0f, cropBottom - 1f, 10f, cropBottom)))),
            spec = spec,
            pageWidth = 1_000,
            pageHeight = 20_000
        )

        val bounds = requireNotNull(textCleaner.cleanToDocumentText(extraction).lines.single().bounds)

        assertEquals(PreSaveHeaderRenderPolicy.HEADER_HEIGHT_RATIO, bounds.bottom, 0.01f)
    }

    @Test
    fun `boxes and corners move by the crop origin on the page`() {
        val spec = PreSaveHeaderRenderPolicy.RenderSpec(
            width = 500,
            height = 250,
            sourceClip = PreSaveHeaderRenderPolicy.SourceClip(left = 100, top = 200, right = 600, bottom = 450)
        )
        val source = OcrExtractedTextLine(
            text = "Title",
            pageIndex = 0,
            blockIndex = 0,
            lineIndex = 0,
            bounds = CanonicalOcrBox(0f, 0f, 50f, 10f),
            corners = listOf(CanonicalOcrPoint(0f, 0f), CanonicalOcrPoint(50f, 10f))
        )
        val extraction = PreSaveHeaderPageFrame.extraction(
            text = "Title",
            cropBlocks = listOf(block(source).copy(bounds = CanonicalOcrBox(0f, 0f, 50f, 10f))),
            spec = spec,
            pageWidth = 1_000,
            pageHeight = 1_000
        )

        val block = extraction.blocks.single()
        val line = block.lines.single()
        assertEquals(CanonicalOcrBox(100f, 200f, 150f, 210f), block.bounds)
        assertEquals(CanonicalOcrBox(100f, 200f, 150f, 210f), line.bounds)
        assertEquals(listOf(CanonicalOcrPoint(100f, 200f), CanonicalOcrPoint(150f, 210f)), line.corners)
        val geometry = extraction.pageGeometry.single()
        assertEquals(1_000, geometry.width)
        assertEquals(1_000, geometry.height)
    }

    @Test
    fun `lines keep their text and order, and a line without a box gets no position`() {
        val spec = PreSaveHeaderRenderPolicy.calculate(pageWidth = A4_WIDTH, pageHeight = A4_HEIGHT)
        val extraction = PreSaveHeaderPageFrame.extraction(
            text = "Issuer\nTitle",
            cropBlocks = listOf(
                block(line("Issuer", null), line("Title", CanonicalOcrBox(10f, 20f, 30f, 40f), lineIndex = 1))
            ),
            spec = spec,
            pageWidth = A4_WIDTH,
            pageHeight = A4_HEIGHT
        )

        val lines = textCleaner.cleanToDocumentText(extraction).lines

        assertEquals(listOf("Issuer", "Title"), lines.map { it.raw })
        assertNull(lines[0].bounds)
        assertEquals(listOf(OcrPageOutcome.OCR_TEXT), extraction.coverage.pages.map { it.outcome })
    }

    private fun line(text: String, bounds: CanonicalOcrBox?, lineIndex: Int = 0) =
        OcrExtractedTextLine(text = text, pageIndex = 0, blockIndex = 0, lineIndex = lineIndex, bounds = bounds)

    private fun block(vararg lines: OcrExtractedTextLine) =
        OcrExtractedTextBlock(pageIndex = 0, blockIndex = 0, lines = lines.toList())

    private companion object {
        const val A4_WIDTH = 595
        const val A4_HEIGHT = 842
    }
}
