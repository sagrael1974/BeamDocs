package com.rafaelpaula.beamdocs.pdf.ui.viewer

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The render width has to follow the layout the pages actually get. A horizontal
 * page is fitted to the tray height, a vertical page fills the tray width; before
 * Slice 3b both consumers computed the fit-height width, so the full-screen
 * viewer rendered every page at a width its `fillMaxWidth` layout never used.
 * R6d: a page compensated for the keyboard keeps the width it had at rest.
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

    @Test
    fun `without compensation the render width follows every measure`() {
        val renderWidth = PdfWorkspaceRenderWidth()

        val widths = listOf(1000, 900, 600, 800, 1000).map {
            renderWidth.targetWidthPx(measuredWidthPx = it, keepsScreenSize = false)
        }

        assertEquals(listOf(1000, 900, 600, 800, 1000), widths)
    }

    @Test
    fun `a compensated page keeps the width it had at rest through the keyboard`() {
        val renderWidth = PdfWorkspaceRenderWidth()
        renderWidth.targetWidthPx(measuredWidthPx = 1000, keepsScreenSize = false)

        // As measured on A065: the tray animates down to 600 and back.
        val widths = listOf(900, 800, 700, 600, 700, 800, 900).map {
            renderWidth.targetWidthPx(measuredWidthPx = it, keepsScreenSize = true)
        } + renderWidth.targetWidthPx(measuredWidthPx = 1000, keepsScreenSize = false)

        assertEquals(List(8) { 1000 }, widths)
    }

    @Test
    fun `a page compensated before any rest takes the measured width until a rest is seen`() {
        val renderWidth = PdfWorkspaceRenderWidth()

        val first = renderWidth.targetWidthPx(measuredWidthPx = 600, keepsScreenSize = true)
        val stillCompensated = renderWidth.targetWidthPx(measuredWidthPx = 700, keepsScreenSize = true)
        val atRest = renderWidth.targetWidthPx(measuredWidthPx = 1000, keepsScreenSize = false)
        val compensatedAgain = renderWidth.targetWidthPx(measuredWidthPx = 600, keepsScreenSize = true)

        assertEquals(listOf(600, 600, 1000, 1000), listOf(first, stillCompensated, atRest, compensatedAgain))
    }
}
