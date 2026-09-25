package com.rafaelpaula.beamdocs.pdf.ui.viewer

import com.rafaelpaula.beamdocs.core.ui.R
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The compact counter is an opt-in for post-scan. Every other host keeps the
 * worded form without having to ask for it.
 */
class PdfViewerPageIndicatorFormatTest {

    @Test
    fun `workspace keeps the worded counter unless a host opts in`() {
        assertEquals(PdfViewerPageIndicatorFormat.Words, PdfWorkspaceConfig().pageIndicatorFormat)
    }

    @Test
    fun `each format shows its own short label`() {
        assertEquals(R.string.pdf_viewer_page_indicator, PdfViewerPageIndicatorFormat.Words.labelRes())
        assertEquals(
            R.string.pdf_viewer_page_indicator_compact,
            PdfViewerPageIndicatorFormat.Compact.labelRes()
        )
    }
}
