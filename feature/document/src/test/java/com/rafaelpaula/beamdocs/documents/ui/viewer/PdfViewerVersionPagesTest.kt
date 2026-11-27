package com.rafaelpaula.beamdocs.documents.ui.viewer

import com.rafaelpaula.beamdocs.documents.domain.model.PageLayout
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerVersion.CURRENT
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerVersion.EDITING_BASE
import com.rafaelpaula.beamdocs.documents.ui.viewer.PdfViewerVersion.ORIGINAL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Page tools R3a, AC12 (K3 inventory row 3): one mapping for every version switch. */
class PdfViewerVersionPagesTest {

    /** Display order 3-1-2: displayed page k shows source page displayOrder[k]. */
    private val layout = requireNotNull(PageLayout.of(listOf(2, 0, 1), listOf(0, 90, 0)))

    @Test
    fun `a displayed page opens the original at its source index and comes back`() {
        for (display in 0 until 3) {
            val source = PdfViewerVersionPages.map(display, CURRENT, ORIGINAL, layout)
            assertEquals(layout.sourceIndexOf(display), source)
            assertEquals(display, PdfViewerVersionPages.map(source, ORIGINAL, CURRENT, layout))
        }
        assertEquals(listOf(2, 0, 1), (0 until 3).map { PdfViewerVersionPages.map(it, CURRENT, ORIGINAL, layout) })
    }

    @Test
    fun `the editing base maps to the original like the current file`() {
        for (display in 0 until 3) {
            assertEquals(layout.sourceIndexOf(display), PdfViewerVersionPages.map(display, EDITING_BASE, ORIGINAL, layout))
            assertEquals(layout.displayIndexOf(display), PdfViewerVersionPages.map(display, ORIGINAL, EDITING_BASE, layout))
        }
    }

    @Test
    fun `current and editing base share the display order and keep the page`() {
        assertFalse(PdfViewerVersionPages.needsLayout(CURRENT, EDITING_BASE))
        assertFalse(PdfViewerVersionPages.needsLayout(EDITING_BASE, CURRENT))
        assertTrue(PdfViewerVersionPages.needsLayout(CURRENT, ORIGINAL))
        for (page in 0 until 3) {
            assertEquals(page, PdfViewerVersionPages.map(page, CURRENT, EDITING_BASE, layout))
            assertEquals(page, PdfViewerVersionPages.map(page, EDITING_BASE, CURRENT, layout))
        }
    }

    @Test
    fun `an index out of range is clamped before it maps`() {
        assertEquals(layout.sourceIndexOf(2), PdfViewerVersionPages.map(7, CURRENT, ORIGINAL, layout))
        assertEquals(layout.sourceIndexOf(0), PdfViewerVersionPages.map(-1, CURRENT, ORIGINAL, layout))
        assertEquals(layout.displayIndexOf(2), PdfViewerVersionPages.map(9, ORIGINAL, EDITING_BASE, layout))
    }

    @Test
    fun `without a layout the page is the same in every version`() {
        assertEquals(4, PdfViewerVersionPages.map(4, CURRENT, ORIGINAL, null))
        assertEquals(4, PdfViewerVersionPages.map(4, ORIGINAL, EDITING_BASE, null))
    }
}
