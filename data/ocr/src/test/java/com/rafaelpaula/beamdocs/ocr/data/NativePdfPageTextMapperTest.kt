package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrBox
import com.rafaelpaula.beamdocs.core.ocr.CanonicalOcrLayoutContract
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NativePdfPageTextMapperTest {

    @Test
    fun `a single-line fragment lends its bounds to that one line`() {
        val bounds = CanonicalOcrBox(left = 50f, top = 760f, right = 300f, bottom = 774f)

        val page = mapPage(NativeTextFragment(text = "Rechnung Nr. 2026-17", bounds = bounds))

        val block = page.blocks.single()
        assertEquals(bounds, block.bounds)
        assertEquals(bounds, block.lines.single().bounds)
    }

    @Test
    fun `a multi-line fragment keeps its own bounds and gives its lines none`() {
        val bounds = CanonicalOcrBox(left = 50f, top = 700f, right = 300f, bottom = 774f)

        val page = mapPage(
            NativeTextFragment(text = "Rechnung Nr. 2026-17\nKundennummer 4711", bounds = bounds)
        )

        val block = page.blocks.single()
        assertEquals(bounds, block.bounds)
        assertEquals(listOf(null, null), block.lines.map { it.bounds })
        assertEquals(listOf("Rechnung Nr. 2026-17", "Kundennummer 4711"), block.lines.map { it.text })
    }

    @Test
    fun `a page whose fragments have no bounds reports no coordinate space`() {
        val page = mapPage(
            NativeTextFragment(text = "Rechnung Nr. 2026-17", bounds = null),
            NativeTextFragment(text = "Betrag 12,50 EUR", bounds = null)
        )

        assertNull(page.geometry)
        assertEquals(listOf(null, null), page.blocks.map { it.bounds })
        assertEquals("Rechnung Nr. 2026-17\nBetrag 12,50 EUR", page.text)
    }

    @Test
    fun `one bounded fragment is enough for the page to report its coordinate space`() {
        val page = mapPage(
            NativeTextFragment(text = "Rechnung Nr. 2026-17", bounds = null),
            NativeTextFragment(
                text = "Betrag 12,50 EUR",
                bounds = CanonicalOcrBox(left = 50f, top = 700f, right = 200f, bottom = 714f)
            )
        )

        assertEquals(
            CanonicalOcrLayoutContract.COORD_UNIT_PDF_POINTS,
            requireNotNull(page.geometry).coordUnit
        )
        assertEquals(595, requireNotNull(page.geometry).width)
        assertEquals(842, requireNotNull(page.geometry).height)
    }

    @Test
    fun `blank fragments are dropped and the remaining blocks stay in source order`() {
        val page = mapPage(
            NativeTextFragment(text = "   ", bounds = null),
            NativeTextFragment(text = " Rechnung Nr. 2026-17 ", bounds = null),
            NativeTextFragment(text = "\n", bounds = null),
            NativeTextFragment(text = "Betrag 12,50 EUR", bounds = null)
        )

        assertEquals(listOf(0, 1), page.blocks.map { it.blockIndex })
        assertEquals(
            listOf("Rechnung Nr. 2026-17", "Betrag 12,50 EUR"),
            page.blocks.map { block -> block.lines.joinToString("\n") { it.text } }
        )
    }

    private fun mapPage(vararg fragments: NativeTextFragment) =
        NativePdfPageTextMapper.toPageText(
            fragments = fragments.toList(),
            pageIndex = 0,
            pageWidth = 595,
            pageHeight = 842
        )
}
