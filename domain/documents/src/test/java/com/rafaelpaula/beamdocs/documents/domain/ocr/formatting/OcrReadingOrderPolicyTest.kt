package com.rafaelpaula.beamdocs.documents.domain.ocr.formatting

import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrBlock
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrBox
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutContract
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLine
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrPage
import org.junit.Assert.assertEquals
import org.junit.Test

class OcrReadingOrderPolicyTest {

    @Test
    fun `a page without geometry is shown exactly as extracted`() {
        val presented = OcrReadingOrderPolicy.present(
            page(
                width = null,
                height = null,
                coordUnit = CanonicalOcrLayoutContract.COORD_UNIT_UNKNOWN,
                blocks = listOf(
                    block("Betrag 12,50 EUR", box = null),
                    block("Rechnung Nr. 2026-17", box = null)
                )
            )
        )

        assertEquals(listOf(listOf("Betrag 12,50 EUR"), listOf("Rechnung Nr. 2026-17")), presented)
    }

    @Test
    fun `one column is read down the page whatever order the engine reported`() {
        val presented = OcrReadingOrderPolicy.present(
            page(
                blocks = listOf(
                    block("Betrag 12,50 EUR", box(40f, 600f, 300f, 630f)),
                    block("Kundennummer 4711", box(40f, 300f, 300f, 330f)),
                    block("Rechnung Nr. 2026-17", box(40f, 100f, 300f, 130f))
                )
            )
        )

        assertEquals(
            listOf(
                listOf("Rechnung Nr. 2026-17"),
                listOf("Kundennummer 4711"),
                listOf("Betrag 12,50 EUR")
            ),
            presented
        )
    }

    @Test
    fun `two columns are read left to its end, then right`() {
        val presented = OcrReadingOrderPolicy.present(
            page(
                blocks = listOf(
                    block("Links Eins", box(40f, 100f, 420f, 130f)),
                    block("Rechts Eins", box(560f, 100f, 940f, 130f)),
                    block("Links Zwei", box(40f, 200f, 420f, 230f)),
                    block("Rechts Zwei", box(560f, 200f, 940f, 230f))
                )
            )
        )

        assertEquals(
            listOf(
                listOf("Links Eins"),
                listOf("Links Zwei"),
                listOf("Rechts Eins"),
                listOf("Rechts Zwei")
            ),
            presented
        )
    }

    @Test
    fun `a header spanning the page closes the section above the columns`() {
        val presented = OcrReadingOrderPolicy.present(
            page(
                blocks = listOf(
                    block("ACME Energy GmbH", box(40f, 40f, 960f, 80f)),
                    block("Links Eins", box(40f, 200f, 420f, 230f)),
                    block("Rechts Eins", box(560f, 200f, 940f, 230f))
                )
            )
        )

        assertEquals(
            listOf(listOf("ACME Energy GmbH"), listOf("Links Eins"), listOf("Rechts Eins")),
            presented
        )
    }

    @Test
    fun `a label and its value alone at one height join onto one line`() {
        val presented = OcrReadingOrderPolicy.present(
            page(
                blocks = listOf(
                    block("Termin płatności", box(40f, 300f, 300f, 330f)),
                    block("2026-05-27", box(360f, 302f, 520f, 332f)),
                    block("Stopka", box(40f, 900f, 300f, 930f))
                )
            )
        )

        assertEquals(
            listOf(listOf("Termin płatności 2026-05-27"), listOf("Stopka")),
            presented
        )
    }

    @Test
    fun `three blocks at one height are a row, not a label and a value`() {
        val presented = OcrReadingOrderPolicy.present(
            page(
                blocks = listOf(
                    block("Pozycja", box(40f, 300f, 200f, 330f)),
                    block("Ilość", box(260f, 300f, 360f, 330f)),
                    block("12,50 EUR", box(400f, 300f, 540f, 330f))
                )
            )
        )

        assertEquals(
            listOf(listOf("Pozycja"), listOf("Ilość"), listOf("12,50 EUR")),
            presented
        )
    }

    @Test
    fun `a multi-line block is never joined to its neighbour`() {
        val presented = OcrReadingOrderPolicy.present(
            page(
                blocks = listOf(
                    block(listOf("Empfänger", "ACME Energy GmbH"), box(40f, 300f, 300f, 360f)),
                    block("2026-05-27", box(360f, 310f, 520f, 340f))
                )
            )
        )

        assertEquals(
            listOf(listOf("Empfänger", "ACME Energy GmbH"), listOf("2026-05-27")),
            presented
        )
    }

    @Test
    fun `a gutter too narrow to be a column break leaves one column`() {
        val presented = OcrReadingOrderPolicy.present(
            page(
                blocks = listOf(
                    block("Links Eins", box(40f, 100f, 498f, 130f)),
                    block("Rechts Eins", box(502f, 400f, 940f, 430f))
                )
            )
        )

        assertEquals(listOf(listOf("Links Eins"), listOf("Rechts Eins")), presented)
    }

    @Test
    fun `rotated text keeps the order it was extracted in`() {
        val presented = OcrReadingOrderPolicy.present(
            page(
                blocks = listOf(
                    block("Betrag 12,50 EUR", box(40f, 600f, 300f, 630f)),
                    block("Rechnung Nr. 2026-17", box(40f, 100f, 300f, 130f), angleDeg = 12f)
                )
            )
        )

        assertEquals(listOf(listOf("Betrag 12,50 EUR"), listOf("Rechnung Nr. 2026-17")), presented)
    }

    @Test
    fun `overlapping blocks keep the order they were extracted in`() {
        val presented = OcrReadingOrderPolicy.present(
            page(
                blocks = listOf(
                    block("Betrag 12,50 EUR", box(40f, 600f, 300f, 630f)),
                    block("Rechnung Nr. 2026-17", box(200f, 610f, 500f, 640f))
                )
            )
        )

        assertEquals(listOf(listOf("Betrag 12,50 EUR"), listOf("Rechnung Nr. 2026-17")), presented)
    }

    @Test
    fun `a box outside the page means the wrong coordinate space and is not trusted`() {
        val presented = OcrReadingOrderPolicy.present(
            page(
                blocks = listOf(
                    block("Betrag 12,50 EUR", box(40f, 600f, 300f, 630f)),
                    block("Rechnung Nr. 2026-17", box(40f, 100f, 1400f, 130f))
                )
            )
        )

        assertEquals(listOf(listOf("Betrag 12,50 EUR"), listOf("Rechnung Nr. 2026-17")), presented)
    }

    @Test
    fun `every extracted line is presented exactly once`() {
        val page = page(
            blocks = listOf(
                block("ACME Energy GmbH", box(40f, 40f, 960f, 80f)),
                block("Links Eins", box(40f, 200f, 420f, 230f)),
                block(listOf("Rechts Eins", "Rechts Zwei"), box(560f, 200f, 940f, 260f)),
                block("Termin płatności", box(40f, 400f, 300f, 430f)),
                block("2026-05-27", box(360f, 402f, 520f, 432f))
            )
        )

        val presented = OcrReadingOrderPolicy.present(page)

        // Joining a label to its value changes where a line breaks, never which words are there.
        val extracted = page.blocks.flatMap { block -> block.lines.map { it.text } }
        val shown = presented.flatten()
        assertEquals(words(extracted), words(shown))
    }

    private fun words(lines: List<String>): List<String> =
        lines.flatMap { it.split(" ") }.filter { it.isNotBlank() }.sorted()

    private fun page(
        blocks: List<CanonicalOcrBlock>,
        width: Int? = 1000,
        height: Int? = 1400,
        coordUnit: String = CanonicalOcrLayoutContract.COORD_UNIT_BITMAP_PIXELS
    ) = CanonicalOcrPage(
        pageIndex = 0,
        width = width,
        height = height,
        coordUnit = coordUnit,
        source = "OCR",
        blocks = blocks.mapIndexed { index, block -> block.copy(readingOrderIndex = index) }
    )

    private fun box(left: Float, top: Float, right: Float, bottom: Float) =
        CanonicalOcrBox(left = left, top = top, right = right, bottom = bottom)

    private fun block(line: String, box: CanonicalOcrBox?, angleDeg: Float? = null) =
        block(listOf(line), box, angleDeg)

    private fun block(
        lines: List<String>,
        box: CanonicalOcrBox?,
        angleDeg: Float? = null
    ) = CanonicalOcrBlock(
        id = "b",
        text = lines.joinToString("\n"),
        bbox = box,
        corners = emptyList(),
        angleDeg = angleDeg,
        readingOrderIndex = 0,
        source = "OCR",
        lines = lines.mapIndexed { index, text ->
            CanonicalOcrLine(
                id = "b_l$index",
                text = text,
                bbox = null,
                corners = emptyList(),
                angleDeg = null,
                readingOrderIndex = index,
                source = "OCR"
            )
        }
    )
}
