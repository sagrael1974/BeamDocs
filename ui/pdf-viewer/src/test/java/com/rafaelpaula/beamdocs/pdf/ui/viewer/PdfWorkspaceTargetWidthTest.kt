package com.rafaelpaula.beamdocs.pdf.ui.viewer

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The render width has to follow the layout the pages actually get. A horizontal
 * page is fitted to the tray height, a vertical page fills the tray width; before
 * Slice 3b both consumers computed the fit-height width, so the full-screen
 * viewer rendered every page at a width its `fillMaxWidth` layout never used.
 */
class PdfWorkspaceTargetWidthTest {

    @Test
    fun `a vertical page renders at the tray width`() {
        val widthPx = pdfWorkspaceTargetWidthPx(
            pageLayout = PdfWorkspacePageLayout.Vertical,
            availableWidthPx = 1080,
            availableHeightPx = 800
        )

        assertEquals(1100, widthPx)
    }

    @Test
    fun `a horizontal page in a short tray renders at the fitted width, not the tray width`() {
        val widthPx = pdfWorkspaceTargetWidthPx(
            pageLayout = PdfWorkspacePageLayout.Horizontal,
            availableWidthPx = 1080,
            availableHeightPx = 800
        )

        // 800 * 0.707 = 565, below the floor the cache policy enforces.
        assertEquals(600, widthPx)
    }

    @Test
    fun `a horizontal page in a tall tray is capped by the tray width`() {
        val widthPx = pdfWorkspaceTargetWidthPx(
            pageLayout = PdfWorkspacePageLayout.Horizontal,
            availableWidthPx = 1080,
            availableHeightPx = 2400
        )

        assertEquals(1100, widthPx)
    }

    @Test
    fun `a tray narrower than the cache floor still renders at the floor`() {
        val widthPx = pdfWorkspaceTargetWidthPx(
            pageLayout = PdfWorkspacePageLayout.Vertical,
            availableWidthPx = 240,
            availableHeightPx = 400
        )

        assertEquals(600, widthPx)
    }
}
