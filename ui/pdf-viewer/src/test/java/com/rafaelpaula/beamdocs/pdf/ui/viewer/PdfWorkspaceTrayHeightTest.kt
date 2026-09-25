package com.rafaelpaula.beamdocs.pdf.ui.viewer

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

/**
 * How much of a host's room a page-shaped tray may use.
 *
 * This is the rule that stopped the two hosts from looking different while drawing the same
 * component: each used to size the tray by an unrelated rule of its own, and the surface painted
 * tray over everything it was given - including the part no page could ever reach.
 */
class PdfWorkspaceTrayHeightTest {

    @Test
    fun `the tray is as tall as a page across the width it was given`() {
        val height = pdfWorkspaceTrayHeight(
            availableWidth = 328.dp,
            availableHeight = 900.dp,
            pageLayout = PdfWorkspacePageLayout.Horizontal
        )

        // 328 - 2*4 of tray inset = 320 of page, at 1 : 0.707, plus the inset back again.
        val expected = 320.dp / 0.707f + 8.dp
        assertEquals(expected.value, height.value, 0.01f)
    }

    /** The host's room is a ceiling, never a target. */
    @Test
    fun `a budget smaller than the page caps the tray`() {
        val height = pdfWorkspaceTrayHeight(
            availableWidth = 328.dp,
            availableHeight = 240.dp,
            pageLayout = PdfWorkspacePageLayout.Horizontal
        )

        assertEquals(240.dp, height)
    }

    /**
     * The defect this rule exists for: Detail's column is much taller than a page across its
     * width, so the tray used to keep growing and paint background under nothing.
     */
    @Test
    fun `a tall budget does not stretch the tray`() {
        val tall = pdfWorkspaceTrayHeight(328.dp, 1_200.dp, PdfWorkspacePageLayout.Horizontal)
        val taller = pdfWorkspaceTrayHeight(328.dp, 2_000.dp, PdfWorkspacePageLayout.Horizontal)

        assertEquals(tall, taller)
        assertTrue(tall < 1_200.dp)
    }

    /** Two hosts with the same width get the same tray, whatever room each of them has. */
    @Test
    fun `the same width gives the same tray in both hosts`() {
        val detail = pdfWorkspaceTrayHeight(328.dp, 1_100.dp, PdfWorkspacePageLayout.Horizontal)
        val postScan = pdfWorkspaceTrayHeight(328.dp, 620.dp, PdfWorkspacePageLayout.Horizontal)

        assertEquals(detail, postScan)
    }

    /**
     * Different columns still give different trays, and that is correct - the two screens do not
     * have the same width to spend. The rule is one function, not one number.
     */
    @Test
    fun `a narrower column gives a shorter tray`() {
        val wide = pdfWorkspaceTrayHeight(360.dp, 1_100.dp, PdfWorkspacePageLayout.Horizontal)
        val narrow = pdfWorkspaceTrayHeight(320.dp, 1_100.dp, PdfWorkspacePageLayout.Horizontal)

        assertTrue(narrow < wide)
    }

    /** A vertical stack scrolls, so there the tray is the whole budget by definition. */
    @Test
    fun `a vertical stack uses the whole budget`() {
        val height = pdfWorkspaceTrayHeight(328.dp, 1_200.dp, PdfWorkspacePageLayout.Vertical)

        assertEquals(1_200.dp, height)
    }

    /**
     * The tray clips its content to its rounded corner, and the page inside is square-cornered.
     * The arc has to pass outside the page corner, or the frame cuts into the document: on the
     * diagonal the arc lies r * (1 - 1/sqrt 2) in from each edge, which must not exceed the inset.
     */
    @Test
    fun `the tray corner never clips the square page corner`() {
        val radius = PdfWorkspaceMetrics.trayCornerRadius.value
        val arcInsetOnDiagonal = radius * (1f - 1f / sqrt(2f))

        assertTrue(
            "arc at $arcInsetOnDiagonal dp cuts a page inset by ${PdfWorkspaceMetrics.pageContentPadding}",
            arcInsetOnDiagonal <= PdfWorkspaceMetrics.pageContentPadding.value
        )
        assertEquals(4.dp, PdfWorkspaceMetrics.pageContentPadding)
    }

    /** A budget that has run out is not a negative tray. */
    @Test
    fun `an exhausted budget gives no tray rather than a negative one`() {
        val height = pdfWorkspaceTrayHeight(328.dp, 0.dp, PdfWorkspacePageLayout.Horizontal)

        assertEquals(0.dp, height)
    }

    /**
     * A width narrower than its own inset holds no page, so the rule has nothing to say and hands
     * the budget back rather than inventing an inverted or zero tray.
     */
    @Test
    fun `a width below the tray inset returns the budget rather than an inverted tray`() {
        val height = pdfWorkspaceTrayHeight(4.dp, 900.dp, PdfWorkspacePageLayout.Horizontal)

        assertEquals(900.dp, height)
    }
}
