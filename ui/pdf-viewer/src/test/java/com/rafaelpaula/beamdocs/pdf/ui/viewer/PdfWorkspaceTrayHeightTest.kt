package com.rafaelpaula.beamdocs.pdf.ui.viewer

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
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

    /** Every host but post-scan keeps the frame it had: one 4 dp inset on all four sides. */
    @Test
    fun `the standard appearance keeps the old inset and adds nothing to the render width`() {
        val insets = PdfWorkspaceAppearance.Standard.pageInsets

        assertEquals(PdfWorkspacePageInsets(4.dp, 4.dp, 4.dp), insets)
        assertEquals(PdfWorkspaceMetrics.trayCornerRadius, PdfWorkspaceAppearance.Standard.trayCornerRadius)
        assertEquals(IntSize.Zero, PdfWorkspaceAppearance.Standard.pagePaddingPx(Density(2.625f)))
        assertEquals(
            pdfWorkspaceTrayHeight(328.dp, 900.dp, PdfWorkspacePageLayout.Horizontal),
            pdfWorkspaceTrayHeight(328.dp, 900.dp, PdfWorkspacePageLayout.Horizontal, PdfWorkspaceAppearance.Standard)
        )
    }

    /** The board's 36 dp container: its arc must pass outside the page on every side it clips. */
    @Test
    fun `the post-scan container corner never reaches even a square page corner`() {
        val appearance = PdfWorkspaceAppearance.PostScanBoard
        val radius = appearance.trayCornerRadius.value
        val arcInsetOnDiagonal = radius * (1f - 1f / sqrt(2f))
        val insets = appearance.pageInsets

        assertEquals(36f, radius)
        listOf(insets.horizontal, insets.top, insets.bottom).forEach { inset ->
            assertTrue("arc at $arcInsetOnDiagonal dp cuts a page inset by $inset", arcInsetOnDiagonal <= inset.value)
        }
    }

    /**
     * The counter pill lies wholly below the page (Rafael 2026-12-12): the bottom inset is the gap,
     * the 36 dp pill and its 14 dp to the container's edge - 62 dp, for every page count.
     */
    @Test
    fun `the post-scan bottom inset holds the counter pill below the page`() {
        val insets = PdfWorkspaceAppearance.PostScanBoard.pageInsets

        assertEquals(62.dp, insets.bottom)
        assertEquals(BoardCounterMetrics.pageToPill + BoardCounterMetrics.height + BoardCounterMetrics.bottomOffset, insets.bottom)
        assertTrue("gap ${BoardCounterMetrics.pageToPill} is not a spacing step", BoardCounterMetrics.pageToPill in listOf(8.dp, 12.dp))
        assertEquals(24.dp, insets.top)
        assertEquals(24.dp, insets.horizontal)
    }

    /** Roomy, portrait-shaped room: the tray is one inset page tall, the page as wide as the insets allow. */
    @Test
    fun `a roomy post-scan budget gives a tray as tall as the inset page`() {
        val insets = PdfWorkspaceAppearance.PostScanBoard.pageInsets
        val height = pdfWorkspaceTrayHeight(380.dp, 900.dp, PdfWorkspacePageLayout.Horizontal, PdfWorkspaceAppearance.PostScanBoard)

        val pageWidth = 380.dp - insets.totalHorizontal
        val expected = pageWidth / 0.707f + insets.totalVertical
        assertEquals(expected.value, height.value, 0.01f)
        // The page across the inset width is shorter than the room, so the tray stops at it.
        assertTrue(height < 900.dp)
        // Since the pill moved below the page the board's tray is taller than Detail's at the same
        // width, by exactly the extra inset less the narrower page: the page itself is smaller.
        val standard = pdfWorkspaceTrayHeight(380.dp, 900.dp, PdfWorkspacePageLayout.Horizontal)
        assertTrue(height - insets.totalVertical < standard - PdfWorkspaceMetrics.pageContentPadding * 2)
    }

    /** Tight, landscape-shaped room: the budget caps the tray and the page fits its inset height. */
    @Test
    fun `a tight post-scan budget caps the tray and the page fits the inset height`() {
        val insets = PdfWorkspaceAppearance.PostScanBoard.pageInsets
        val height = pdfWorkspaceTrayHeight(600.dp, 260.dp, PdfWorkspacePageLayout.Horizontal, PdfWorkspaceAppearance.PostScanBoard)

        assertEquals(260.dp, height)
        val pageHeight = height - insets.totalVertical
        val pageWidth = pageHeight * 0.707f
        assertTrue("page $pageWidth wide does not fit the inset width", pageWidth <= 600.dp - insets.totalHorizontal)
    }

    /** Room that cannot hold the board's own insets holds no page: the budget comes back unchanged. */
    @Test
    fun `a post-scan budget below its insets returns the budget`() {
        val insets = PdfWorkspaceAppearance.PostScanBoard.pageInsets

        assertEquals(
            900.dp,
            pdfWorkspaceTrayHeight(insets.totalHorizontal, 900.dp, PdfWorkspacePageLayout.Horizontal, PdfWorkspaceAppearance.PostScanBoard)
        )
        assertEquals(
            insets.totalVertical,
            pdfWorkspaceTrayHeight(380.dp, insets.totalVertical, PdfWorkspacePageLayout.Horizontal, PdfWorkspaceAppearance.PostScanBoard)
        )
    }

    /**
     * The bitmap follows the inset page, not the container: at 2.625 px/dp a 1080 x 1400 px tray
     * leaves 954 x 1174 px, a page 830 px wide at its aspect, which renders in the 900 bucket, where
     * the whole tray would ask for 1000.
     */
    @Test
    fun `the post-scan render width follows the inset page`() {
        val paddingPx = PdfWorkspaceAppearance.PostScanBoard.pagePaddingPx(Density(2.625f))

        assertEquals(IntSize(126, 226), paddingPx)
        assertEquals(900, pdfWorkspaceTargetWidthPx(PdfWorkspacePageLayout.Horizontal, 1080, 1400, paddingPx))
        assertEquals(1000, pdfWorkspaceTargetWidthPx(PdfWorkspacePageLayout.Horizontal, 1080, 1400))
    }

    /**
     * Tight room fits the page to its inset height: a 1080 x 900 px tray leaves a page 674 px tall
     * and 476 px wide, the 600 floor, where the whole tray would ask for 700.
     */
    @Test
    fun `a tight post-scan tray renders at the inset height`() {
        val paddingPx = PdfWorkspaceAppearance.PostScanBoard.pagePaddingPx(Density(2.625f))

        assertEquals(600, pdfWorkspaceTargetWidthPx(PdfWorkspacePageLayout.Horizontal, 1080, 900, paddingPx))
        assertEquals(700, pdfWorkspaceTargetWidthPx(PdfWorkspacePageLayout.Horizontal, 1080, 900))
    }
}
