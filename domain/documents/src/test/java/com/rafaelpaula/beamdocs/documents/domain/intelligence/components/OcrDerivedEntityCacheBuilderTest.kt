package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrBlock
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayout
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutContract
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLine
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrDerivedEntityCacheBuilderTest {

    private val builder = OcrDerivedEntityCacheBuilder.default()

    @Test
    fun `build stores entity spans without raw values`() {
        val cache = builder.build(
            extractedTextSnapshot = """
                Invoice FV/2026/05/001
                IBAN PL61 1090 1014 0000 0712 1981 2874
                Email billing@example.com
                Total 1 234,56 EUR
                Date 2026-05-27
            """.trimIndent(),
            sourceLayoutHash = "layout-hash"
        )

        val json = requireNotNull(cache.entitiesJson)
        assertEquals("layout-hash", cache.sourceLayoutHash)
        assertEquals(OcrDerivedEntityCacheBuilder.ENTITY_EXTRACTOR_VERSION, cache.entityExtractorVersion)
        assertTrue(json.contains("\"containsRawValues\":false"))
        assertTrue(json.contains("\"type\":\"IBAN\""))
        assertTrue(json.contains("\"type\":\"EMAIL\""))
        assertTrue(json.contains("\"startOffset\""))
        assertFalse(json.contains("PL61 1090"))
        assertFalse(json.contains("billing@example.com"))
        assertFalse(json.contains("1 234,56 EUR"))
    }

    @Test
    fun `build stores structural segments when canonical layout is available`() {
        val cache = builder.build(
            extractedTextSnapshot = "Invoice\n\nTotal 123 PLN",
            sourceLayoutHash = "layout-hash",
            layout = layout(
                block(0, "Invoice"),
                block(1, "Total 123 PLN")
            )
        )

        val segmentsJson = requireNotNull(cache.segmentsJson)
        assertEquals(OcrStructuralSegmenter.SEGMENTER_VERSION, cache.segmenterVersion)
        assertNull(cache.smartSummaryJson)
        assertTrue(segmentsJson.contains("\"containsRawValues\":false"))
        assertTrue(segmentsJson.contains("\"type\":\"BODY\""))
        assertFalse(segmentsJson.contains("Invoice"))
        assertFalse(segmentsJson.contains("123 PLN"))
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

    private fun block(index: Int, text: String): CanonicalOcrBlock =
        CanonicalOcrBlock(
            id = "p0_b$index",
            text = text,
            bbox = null,
            corners = emptyList(),
            angleDeg = null,
            readingOrderIndex = index,
            source = "OCR",
            lines = listOf(
                CanonicalOcrLine(
                    id = "p0_b${index}_l0",
                    text = text,
                    bbox = null,
                    corners = emptyList(),
                    angleDeg = null,
                    readingOrderIndex = 0,
                    source = "OCR"
                )
            )
        )
}
