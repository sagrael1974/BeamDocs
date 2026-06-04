package com.rafaelpaula.beamdocs.documents.domain.ocr.formatting

import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrBlock
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayout
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutContract
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLine
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrPage
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CanonicalOcrTextLayoutMapperTest {

    @Test
    fun mapsCanonicalBlocksToLayoutWithStableOffsets() {
        val canonical = layout(
            block(0, "PAIR Finance", "kundenservice@pairfinance.de"),
            block(1, "Empfaenger PAIR Finance GmbH", "IBAN DE30160400000101451301"),
            block(2, "Referenz 149593734846")
        )

        val mapped = CanonicalOcrTextLayoutMapper.toLayout(canonical)

        assertEquals(
            "PAIR Finance\nkundenservice@pairfinance.de\n\n" +
                "Empfaenger PAIR Finance GmbH\nIBAN DE30160400000101451301\n\n" +
                "Referenz 149593734846",
            mapped.plainText
        )
        assertEquals(3, mapped.blocks.size)
        mapped.blocks.forEach { block ->
            assertTrue(block.startOffset < block.endOffset)
            assertEquals(
                block.lines.joinToString("\n") { it.text },
                mapped.plainText.substring(block.startOffset, block.endOffset)
            )
        }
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
                    source = OcrExtractionSource.OCR.name,
                    blocks = blocks.toList()
                )
            )
        )

    private fun block(index: Int, vararg lines: String): CanonicalOcrBlock =
        CanonicalOcrBlock(
            id = "p0_b$index",
            text = lines.joinToString("\n"),
            bbox = null,
            corners = emptyList(),
            angleDeg = null,
            readingOrderIndex = index,
            source = OcrExtractionSource.OCR.name,
            lines = lines.mapIndexed { lineIndex, text ->
                CanonicalOcrLine(
                    id = "p0_b${index}_l$lineIndex",
                    text = text,
                    bbox = null,
                    corners = emptyList(),
                    angleDeg = null,
                    readingOrderIndex = lineIndex,
                    source = OcrExtractionSource.OCR.name
                )
            }
        )
}
