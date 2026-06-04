package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrBlock
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayout
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutContract
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLine
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrStructuralSegmenterTest {

    private val segmenter = OcrStructuralSegmenter()

    @Test
    fun `segment stores conservative structural ranges without raw values`() {
        val json = segmenter.segment(
            layout(
                block(0, "BeamDocs GmbH", "Invoice 2026-05"),
                block(1, "Musterstrasse 12", "10115 Berlin"),
                block(2, "Description  Qty  Amount", "Paperwork      1     10,00 EUR", "Service        2     20,00 EUR"),
                block(3, "Please pay by bank transfer", "IBAN DE89 3704 0044 0532 0130 00", "Total 30,00 EUR"),
                block(4, "Thank you for your order"),
                block(5, "www.beamdocs.example", "email billing@example.com")
            )
        )

        assertTrue(json.contains("\"containsRawValues\":false"))
        assertTrue(json.contains("\"type\":\"HEADER\""))
        assertTrue(json.contains("\"type\":\"ADDRESS\""))
        assertTrue(json.contains("\"type\":\"TABLE_LIKE\""))
        assertTrue(json.contains("\"type\":\"PAYMENT\""))
        assertTrue(json.contains("\"type\":\"BODY\""))
        assertTrue(json.contains("\"type\":\"FOOTER\""))
        assertTrue(json.contains("\"startOffset\""))
        assertTrue(json.contains("\"endOffset\""))
        assertFalse(json.contains("DE89 3704"))
        assertFalse(json.contains("billing@example.com"))
        assertFalse(json.contains("30,00 EUR"))
        assertFalse(json.contains("Musterstrasse"))
    }

    @Test
    fun `segment returns body for plain text when no stronger structure is detected`() {
        val json = segmenter.segment(
            layout(
                block(0, "Short note"),
                block(1, "This document only contains a few plain paragraphs."),
                block(2, "No payment or table shape is present.")
            )
        )

        assertTrue(json.contains("\"type\":\"BODY\""))
        assertFalse(json.contains("\"type\":\"PAYMENT\""))
        assertFalse(json.contains("\"type\":\"TABLE_LIKE\""))
    }

    @Test
    fun `segmenter version is stable`() {
        assertEquals(1, OcrStructuralSegmenter.SEGMENTER_VERSION)
    }

    private fun layout(vararg blocks: CanonicalOcrBlock): CanonicalOcrLayout =
        CanonicalOcrLayout(
            layoutVersion = CanonicalOcrLayoutContract.LAYOUT_VERSION,
            readingOrderVersion = CanonicalOcrLayoutContract.READING_ORDER_VERSION,
            pages = listOf(
                CanonicalOcrPage(
                    pageIndex = 0,
                    width = null,
                    height = null,
                    coordUnit = CanonicalOcrLayoutContract.COORD_UNIT_UNKNOWN,
                    source = "OCR",
                    blocks = blocks.toList()
                )
            )
        )

    private fun block(index: Int, vararg lines: String): CanonicalOcrBlock =
        CanonicalOcrBlock(
            id = "p0_b$index",
            text = lines.joinToString(separator = "\n"),
            bbox = null,
            corners = emptyList(),
            angleDeg = null,
            readingOrderIndex = index,
            source = "OCR",
            lines = lines.mapIndexed { lineIndex, text ->
                CanonicalOcrLine(
                    id = "p0_b${index}_l$lineIndex",
                    text = text,
                    bbox = null,
                    corners = emptyList(),
                    angleDeg = null,
                    readingOrderIndex = lineIndex,
                    source = "OCR"
                )
            }
        )
}
