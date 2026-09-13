package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrBlock
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayout
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutCodec
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutContract
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLine
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrPage
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionCoverage
import com.rafaelpaula.beamdocs.core.ocr.OcrPageCoverage
import com.rafaelpaula.beamdocs.core.ocr.OcrPageOutcome
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntityType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrViewerTextTest {

    @Test
    fun `a canonical layout gives one text to render, copy and share in page order`() {
        val viewerText = OcrViewerText.prepare(
            text = "stale flat text",
            layoutJson = encoded(
                page(0, listOf("Rechnung Nr. 2026-17", "Zahlungs-", "ziel 14 Tage")),
                page(2, listOf("Seite 3 Betrag 12,50 EUR"), listOf("Gläubiger München", "Zażółć gęślą jaźń")),
                coverage = coverage(OcrPageOutcome.NATIVE_TEXT, OcrPageOutcome.OCR_FAILED, OcrPageOutcome.OCR_TEXT)
            )
        )

        assertEquals(
            "Rechnung Nr. 2026-17\nZahlungs-\nziel 14 Tage\n\n" +
                "Seite 3 Betrag 12,50 EUR\n\nGläubiger München\nZażółć gęślą jaźń",
            viewerText.plainText
        )
        assertRenderedTextIsTheCopiedText(viewerText)
        assertEquals(17, viewerText.wordCount)
        assertEquals(listOf(2..2), viewerText.coverageNotice?.failedPages)
    }

    @Test
    fun `marker-like and technical text stays exactly as extracted`() {
        val lines = listOf(
            "<===[CONTROL::NEWPAGE00H]===>",
            "H₂O 5 m² ½ °C",
            "Lehrer:innen Schüler*innen",
            "https://example.org/a?b=c"
        )

        val viewerText = OcrViewerText.prepare(text = null, layoutJson = encoded(page(0, lines)))

        assertEquals(lines.joinToString("\n"), viewerText.plainText)
        assertRenderedTextIsTheCopiedText(viewerText)
    }

    @Test
    fun `entity spans index the displayed text on a page after a missing one`() {
        val iban = "DE89 3704 0044 0532 0130 00"
        val viewerText = OcrViewerText.prepare(
            text = null,
            layoutJson = encoded(
                page(0, listOf("Rechnung", "Kundennummer 4711")),
                page(2, listOf("Bankverbindung", "IBAN $iban")),
                coverage = coverage(
                    OcrPageOutcome.NATIVE_TEXT,
                    OcrPageOutcome.OCR_FAILED,
                    OcrPageOutcome.NATIVE_TEXT
                )
            )
        )

        val ibanSpans = viewerText.entitySpans.filter { it.type == OcrTextEntityType.IBAN }
        assertTrue(ibanSpans.any { viewerText.plainText.substring(it.startOffset, it.endOffset) == iban })
        val ibanBlock = viewerText.readableBlocks.last()
        val highlighted = buildHighlightedBlockText(
            block = ibanBlock,
            entitySpans = viewerText.entitySpans,
            highlightStyle = SpanStyle(fontWeight = FontWeight.Medium)
        )
        assertTrue(highlighted.spanStyles.any { highlighted.text.substring(it.start, it.end) == iban })
    }

    @Test
    fun `flat text without a layout is formatted into the same kind of text`() {
        val viewerText = OcrViewerText.prepare(
            text = "Rechnung\r\nKundennummer 4711\r\n\r\n  Betrag 12,50 EUR  ",
            layoutJson = null
        )

        assertEquals("Rechnung\nKundennummer 4711\n\nBetrag 12,50 EUR", viewerText.plainText)
        assertRenderedTextIsTheCopiedText(viewerText)
        assertNull(viewerText.coverageNotice)
    }

    @Test
    fun `an unreadable layout falls back to the stored text`() {
        val viewerText = OcrViewerText.prepare(text = "Rechnung 2026 Betrag", layoutJson = "{not a layout")

        assertEquals("Rechnung 2026 Betrag", viewerText.plainText)
        assertEquals(3, viewerText.wordCount)
        assertNull(viewerText.coverageNotice)
    }

    @Test
    fun `no text gives nothing to render or copy`() {
        val viewerText = OcrViewerText.prepare(text = null, layoutJson = null)

        assertEquals("", viewerText.plainText)
        assertEquals(emptyList<Any>(), viewerText.readableBlocks)
        assertEquals(0, viewerText.wordCount)
    }

    /** What the viewer draws, block by block, is exactly what copy and share hand over. */
    private fun assertRenderedTextIsTheCopiedText(viewerText: OcrViewerText) {
        assertTrue(viewerText.readableBlocks.isNotEmpty())
        val rendered = viewerText.readableBlocks.map { block -> block.lines.joinToString("\n") { it.text } }
        viewerText.readableBlocks.zip(rendered).forEach { (block, text) ->
            assertEquals(text, viewerText.plainText.substring(block.startOffset, block.endOffset))
        }
        assertEquals(viewerText.plainText, rendered.joinToString("\n\n"))
    }

    private fun encoded(vararg pages: CanonicalOcrPage, coverage: OcrExtractionCoverage? = null): String =
        CanonicalOcrLayoutCodec.encode(
            CanonicalOcrLayout(
                layoutVersion = CanonicalOcrLayoutContract.LAYOUT_VERSION,
                readingOrderVersion = CanonicalOcrLayoutContract.READING_ORDER_VERSION,
                pages = pages.toList(),
                coverage = coverage
            )
        )

    private fun coverage(vararg outcomes: OcrPageOutcome): OcrExtractionCoverage =
        OcrExtractionCoverage(
            totalPages = outcomes.size,
            pages = outcomes.mapIndexed { index, outcome -> OcrPageCoverage(index, outcome) }
        )

    /** One page; each list is one block of lines in reading order. */
    private fun page(pageIndex: Int, vararg blocks: List<String>): CanonicalOcrPage =
        CanonicalOcrPage(
            pageIndex = pageIndex,
            width = null,
            height = null,
            coordUnit = CanonicalOcrLayoutContract.COORD_UNIT_UNKNOWN,
            source = SOURCE,
            blocks = blocks.mapIndexed { blockIndex, lines ->
                CanonicalOcrBlock(
                    id = "p${pageIndex}_b$blockIndex",
                    text = lines.joinToString("\n"),
                    bbox = null,
                    corners = emptyList(),
                    angleDeg = null,
                    readingOrderIndex = blockIndex,
                    source = SOURCE,
                    lines = lines.mapIndexed { lineIndex, text ->
                        CanonicalOcrLine(
                            id = "p${pageIndex}_b${blockIndex}_l$lineIndex",
                            text = text,
                            bbox = null,
                            corners = emptyList(),
                            angleDeg = null,
                            readingOrderIndex = lineIndex,
                            source = SOURCE
                        )
                    }
                )
            }
        )

    private companion object {
        const val SOURCE = "NATIVE_PDF_TEXT"
    }
}
