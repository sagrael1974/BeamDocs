package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrRelativeBounds
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pre-save S4.1. Line boxes are the page-relative boxes ML Kit reported for the S4.0 smoke
 * templates on A065 (clean and rotated raster); texts are the synthetic template texts.
 */
class TitleBlockReconstructorTest {

    private val extractor = DocumentTitleCandidateExtractor()

    @Test
    fun `a centred capital title over two lines is one block on the clean and the rotated scan`() {
        listOf(decisionClean(), decisionRotated()).forEach { lines ->
            val result = extractor.extract(page(lines))

            assertTrue(
                result.candidates.any { it.text == "DECISION ON THE ASSESSMENT OF PROPERTY TAX" && it.lineCount == 2 }
            )
            assertEquals("DECISION ON THE ASSESSMENT OF PROPERTY TAX", result.title)
        }
    }

    @Test
    fun `a title block keeps its full length and leaves the name length to the naming policy`() {
        val lines = listOf(
            line("DECYZJA", 0, box(0.424f, 0.202f, 0.578f, 0.216f)),
            line("W SPRAWIE WYMIARU PODATKU OD NIERUCHOMOŚCI", 1, box(0.252f, 0.228f, 0.747f, 0.242f)),
            line("z dnia 2026-01-04", 2, box(0.429f, 0.252f, 0.572f, 0.262f))
        )

        assertEquals(
            "DECYZJA W SPRAWIE WYMIARU PODATKU OD NIERUCHOMOŚCI",
            TitleBlockReconstructor.display(TitleBlockReconstructor.block(lines, 0) { _, _ -> false })
        )
    }

    @Test
    fun `a two-line title in the right column joins, the left column never does`() {
        val lines = listOf(
            line("PARKORA", 0, box(0.096f, 0.092f, 0.175f, 0.104f)),
            line("TERMINAL P", 1, box(0.094f, 0.125f, 0.231f, 0.136f)),
            line("PARKING", 2, box(0.522f, 0.089f, 0.642f, 0.104f)),
            line("RESERVATION", 3, box(0.522f, 0.118f, 0.710f, 0.134f))
        )

        assertEquals(listOf("PARKING", "RESERVATION"), TitleBlockReconstructor.block(lines, 2) { _, _ -> false }.map { it.raw })
        // Same height and caps, one above the other in reading order, but side by side on the page.
        val sideBySide = listOf(lines[0], line("PARKING", 1, box(0.522f, 0.089f, 0.642f, 0.104f)))
        assertFalse(TitleBlockReconstructor.joinsByLayout(sideBySide[0], sideBySide[1]))
    }

    @Test
    fun `a large slogan and a product name far below it stay apart`() {
        val slogan = line("MADE FOR HOME", 0, box(0.329f, 0.214f, 0.671f, 0.237f))
        val product = line("ARVO TOUCH", 1, box(0.388f, 0.281f, 0.607f, 0.299f))

        assertFalse(TitleBlockReconstructor.joinsByLayout(slogan, product))
        // The rotated scan inflates the long slogan's box, which shrinks the gap in line heights.
        assertFalse(
            TitleBlockReconstructor.joinsByLayout(
                line("MADE FOR HOME", 0, box(0.345f, 0.207f, 0.688f, 0.241f)),
                line("ARVO TOUCH", 1, box(0.400f, 0.277f, 0.622f, 0.303f))
            )
        )
    }

    @Test
    fun `fields, mixed case and lines without geometry never join by layout`() {
        val title = line("DECYZJA", 0, box(0.424f, 0.202f, 0.578f, 0.216f))

        assertFalse(TitleBlockReconstructor.joinsByLayout(title, line("Z DNIA 2026-01-04", 1, box(0.424f, 0.228f, 0.578f, 0.242f))))
        assertFalse(TitleBlockReconstructor.joinsByLayout(title, line("w sprawie podatku", 1, box(0.424f, 0.228f, 0.578f, 0.242f))))
        assertFalse(TitleBlockReconstructor.joinsByLayout(line("DECYZJA", 0, null), line("W SPRAWIE PODATKU", 1, null)))
        assertFalse(
            TitleBlockReconstructor.joinsByLayout(title, line("W SPRAWIE PODATKU", 1, box(0.3f, 0.228f, 0.7f, 0.29f)))
        )
    }

    @Test
    fun `a block holds at most three lines`() {
        val lines = (0..4).map { index ->
            line("LINE ${"ABCDE"[index]} OF TITLE", index, box(0.3f, 0.2f + index * 0.02f, 0.7f, 0.212f + index * 0.02f))
        }

        assertEquals(TitleBlockReconstructor.MAX_BLOCK_LINES, TitleBlockReconstructor.block(lines, 0) { _, _ -> false }.size)
    }

    @Test
    fun `letter-spaced words close up, ordinary single letters stay`() {
        assertEquals("DECYZJA", TitleBlockReconstructor.closeLetterSpacing("D E C Y Z J A"))
        assertEquals("DÉCISION", TitleBlockReconstructor.closeLetterSpacing("D É C I S I O N"))
        assertEquals("DOM Z CHARAKTEREM", TitleBlockReconstructor.closeLetterSpacing("DOM Z CHARAKTEREM"))
        assertEquals("ARVO P", TitleBlockReconstructor.closeLetterSpacing("ARVO P"))
        assertEquals("A B C", TitleBlockReconstructor.closeLetterSpacing("A B C"))
    }

    @Test
    fun `a letter-spaced title word counts as its title family`() {
        val result = extractor.extract(
            page(
                listOf(
                    line("B E S C H E I D", 0, null),
                    line("Steuerjahr", 1, null)
                )
            )
        )

        assertEquals("BESCHEID", result.title)
    }

    private fun decisionClean() = listOf(
        line("MAYOR OF THE CITY OF KORVANO", 0, box(0.096f, 0.090f, 0.406f, 0.100f)),
        line("Case ref: FN.3120.4471.2026", 1, box(0.104f, 0.111f, 0.316f, 0.122f)),
        line("DECISION", 2, box(0.419f, 0.202f, 0.581f, 0.216f)),
        line("ON THE ASSESSMENT OF PROPERTY TAX", 3, box(0.310f, 0.229f, 0.688f, 0.240f)),
        line("dated 2026-01-04", 4, box(0.429f, 0.252f, 0.571f, 0.262f))
    )

    private fun decisionRotated() = listOf(
        line("MAYOR OF THE CITY OF KORVANO", 0, box(0.120f, 0.077f, 0.433f, 0.097f)),
        line("Case ref: FN.3120.4471.2026", 1, box(0.127f, 0.098f, 0.340f, 0.117f)),
        line("DECISION", 2, box(0.437f, 0.199f, 0.599f, 0.218f)),
        line("ON THE ASSESSMENT OF PROPERTY TAX", 3, box(0.327f, 0.223f, 0.705f, 0.246f)),
        line("dated 2026-01-04", 4, box(0.444f, 0.249f, 0.586f, 0.264f))
    )

    /** Each line in its own block, as ML Kit reported these headers. */
    private fun line(raw: String, index: Int, bounds: OcrRelativeBounds?) = OcrTextLine(
        raw = raw,
        normalized = raw.lowercase(),
        pageIndex = 0,
        blockIndex = if (bounds == null) 0 else index,
        lineIndex = index,
        bounds = bounds
    )

    private fun box(left: Float, top: Float, right: Float, bottom: Float) = OcrRelativeBounds(left, top, right, bottom)

    private fun page(lines: List<OcrTextLine>) = OcrDocumentText(
        rawText = lines.joinToString("\n") { it.raw },
        extractionReady = lines.joinToString(" ") { it.raw },
        matchingReady = lines.joinToString(" ") { it.normalized },
        lines = lines
    )
}
