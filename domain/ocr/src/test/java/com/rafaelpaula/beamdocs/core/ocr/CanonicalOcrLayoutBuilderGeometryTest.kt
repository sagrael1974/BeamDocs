package com.rafaelpaula.beamdocs.core.ocr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The geometry an engine reported reaches the canonical layout, and nothing else is invented. */
class CanonicalOcrLayoutBuilderGeometryTest {

    @Test
    fun `page size and coordinate unit come from the page that reported them`() {
        val layout = CanonicalOcrLayoutBuilder.fromExtraction(
            extraction(
                geometry = listOf(
                    OcrExtractedPageGeometry(
                        pageIndex = 0,
                        width = 1240,
                        height = 1754,
                        coordUnit = CanonicalOcrLayoutContract.COORD_UNIT_BITMAP_PIXELS
                    )
                )
            )
        )

        val page = layout.pages.single()
        assertEquals(1240, page.width)
        assertEquals(1754, page.height)
        assertEquals(CanonicalOcrLayoutContract.COORD_UNIT_BITMAP_PIXELS, page.coordUnit)
    }

    @Test
    fun `a page without reported geometry stays unknown`() {
        val layout = CanonicalOcrLayoutBuilder.fromExtraction(extraction(geometry = emptyList()))

        val page = layout.pages.single()
        assertNull(page.width)
        assertNull(page.height)
        assertEquals(CanonicalOcrLayoutContract.COORD_UNIT_UNKNOWN, page.coordUnit)
    }

    @Test
    fun `reported bounds and corners reach the block and its line`() {
        val blockBox = CanonicalOcrBox(left = 40f, top = 60f, right = 900f, bottom = 120f)
        val lineBox = CanonicalOcrBox(left = 40f, top = 60f, right = 620f, bottom = 90f)

        val layout = CanonicalOcrLayoutBuilder.fromExtraction(
            extraction(
                block = block(
                    bounds = blockBox,
                    lineBounds = lineBox,
                    corners = listOf(
                        CanonicalOcrPoint(40f, 60f),
                        CanonicalOcrPoint(900f, 60f),
                        CanonicalOcrPoint(900f, 120f),
                        CanonicalOcrPoint(40f, 120f)
                    )
                )
            )
        )

        val canonicalBlock = layout.pages.single().blocks.single()
        assertEquals(blockBox, canonicalBlock.bbox)
        assertEquals(0f, requireNotNull(canonicalBlock.angleDeg), 0.001f)
        assertEquals(lineBox, canonicalBlock.lines.single().bbox)
        // Upright corners sit on the box, so storing them again would only grow the artifact.
        assertEquals(emptyList<CanonicalOcrPoint>(), canonicalBlock.corners)
    }

    @Test
    fun `corners alone are enough for a box and an angle`() {
        val layout = CanonicalOcrLayoutBuilder.fromExtraction(
            extraction(
                block = block(
                    bounds = null,
                    lineBounds = null,
                    corners = listOf(
                        CanonicalOcrPoint(0f, 0f),
                        CanonicalOcrPoint(100f, 100f),
                        CanonicalOcrPoint(80f, 120f),
                        CanonicalOcrPoint(-20f, 20f)
                    )
                )
            )
        )

        val canonicalBlock = layout.pages.single().blocks.single()
        assertEquals(CanonicalOcrBox(left = -20f, top = 0f, right = 100f, bottom = 120f), canonicalBlock.bbox)
        assertEquals(45f, requireNotNull(canonicalBlock.angleDeg), 0.001f)
        // Rotated corners say more than the box, so they are kept.
        assertEquals(4, canonicalBlock.corners.size)
    }

    @Test
    fun `a block that reported nothing keeps no geometry`() {
        val layout = CanonicalOcrLayoutBuilder.fromExtraction(
            extraction(block = block(bounds = null, lineBounds = null, corners = emptyList()))
        )

        val canonicalBlock = layout.pages.single().blocks.single()
        assertNull(canonicalBlock.bbox)
        assertNull(canonicalBlock.angleDeg)
        assertEquals(emptyList<CanonicalOcrPoint>(), canonicalBlock.corners)
        assertNull(canonicalBlock.lines.single().bbox)
    }

    private fun block(
        bounds: CanonicalOcrBox?,
        lineBounds: CanonicalOcrBox?,
        corners: List<CanonicalOcrPoint>
    ) = OcrExtractedTextBlock(
        pageIndex = 0,
        blockIndex = 0,
        lines = listOf(
            OcrExtractedTextLine(
                text = "Rechnung Nr. 2026-17",
                pageIndex = 0,
                blockIndex = 0,
                lineIndex = 0,
                bounds = lineBounds
            )
        ),
        bounds = bounds,
        corners = corners
    )

    private fun extraction(
        block: OcrExtractedTextBlock = block(bounds = null, lineBounds = null, corners = emptyList()),
        geometry: List<OcrExtractedPageGeometry> = emptyList()
    ) = OcrExtractionResult(
        text = "Rechnung Nr. 2026-17",
        coverage = OcrExtractionCoverage.uniform(1, OcrPageOutcome.OCR_TEXT),
        blocks = listOf(block),
        pageGeometry = geometry
    )
}
