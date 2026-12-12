package com.rafaelpaula.beamdocs.pdf.ui.viewer

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderError
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The PostScan board's preview as it behaves (postscan-b P3, P3-AC2 and F11): the counter pill per
 * B3 with one spoken page description, paging, zoom and retry unchanged under the board, and the
 * peek of R6 - the next page rotated and translucent, blank paper before it is rendered, none on the
 * last page or on a still, never an accessibility node or a retry target - with the page's shadow
 * drawn outside its clip.
 *
 * The tray has the board's size at 412 dp (380 x 383 dp): the page is height-bound there, so the
 * peek has the container's right margin to show in.
 */
@RunWith(AndroidJUnit4::class)
class PdfWorkspacePostScanPreviewInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var state by mutableStateOf(PdfViewerUiState())
    private val renderRequests = mutableListOf<Int>()
    private val retries = mutableListOf<Int>()
    private val scales = mutableMapOf<Int, Float>()
    private var trayColor = 0
    private var paperColor = 0

    @Test
    fun onePageShowsNoPillAndKeepsTheSpokenCounterOnThePage() {
        show(pageCount = 1, slots = mapOf(0 to ready(AndroidColor.WHITE)))

        composeRule.onAllNodesWithContentDescription(description(1, 1)).assertCountEquals(1)
        // One TalkBack stop for the page: the counter and the page's own description merged.
        composeRule.onNodeWithContentDescription(description(1, 1)).assert(hasContentDescription(thumbnail()))
        composeRule.onAllNodesWithContentDescription(thumbnail()).assertCountEquals(1)
        assertSameBounds("the page node", pageBounds(), composeRule.onNodeWithContentDescription(description(1, 1)).getUnclippedBoundsInRoot())
        composeRule.onAllNodesWithTag(BoardCounterDotTag, useUnmergedTree = true).assertCountEquals(0)
        composeRule.onAllNodesWithText("1 / 1", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun twoAndSixPagesShowDotsAndSevenOnlyTheText() {
        show(pageCount = 2, slots = mapOf(0 to ready(AndroidColor.WHITE)))
        listOf(2, 6, 7).forEach { pageCount ->
            state = PdfViewerUiState(pageCount = pageCount, slots = mapOf(0 to ready(AndroidColor.WHITE)))
            composeRule.waitForIdle()

            composeRule.onAllNodesWithContentDescription(description(1, pageCount)).assertCountEquals(1)
            val text = composeRule.onNodeWithText("1 / $pageCount", useUnmergedTree = true)
            assertTrue("the visible text is hidden from TalkBack", SemanticsProperties.HideFromAccessibility in text.fetchSemanticsNode().config)
            assertEquals("dots at $pageCount pages", if (pageCount <= BoardCounterMaxDots) pageCount else 0, dotCount())
            if (pageCount <= BoardCounterMaxDots) assertEquals("selected dot at $pageCount pages", 0, selectedDot())

            // Bottom centre, 14 dp above the container's edge, 36 dp high.
            val tray = trayBounds()
            val pill = composeRule.onNodeWithContentDescription(description(1, pageCount)).getUnclippedBoundsInRoot()
            assertEquals("pill centre", ((tray.left + tray.right) / 2).value, ((pill.left + pill.right) / 2).value, 1f)
            assertEquals("pill above the edge", 14f, (tray.bottom - pill.bottom).value, 1f)
            assertTrue("pill height ${pill.bottom - pill.top}", (pill.bottom - pill.top).value >= 35.5f)
            assertPillBelowThePage(tray, pill)
        }
    }

    /**
     * The pill lies wholly below the page, inside the tray (Rafael 2026-12-12: "ta pigulka powinna
     * bic ponizej obrazu"): its top at least one gap under the page's bottom edge.
     */
    private fun assertPillBelowThePage(tray: DpRect, pill: DpRect) {
        val page = pageBounds()
        val gap = BoardCounterMetrics.pageToPill.value
        assertTrue("pill top ${pill.top} is not $gap dp below the page bottom ${page.bottom}", pill.top.value >= page.bottom.value + gap - 0.5f)
        assertTrue("pill $pill leaves the tray $tray", pill.left >= tray.left && pill.right <= tray.right && pill.top >= tray.top && pill.bottom <= tray.bottom)
    }

    @Test
    fun aSwipeMovesTheSelectedDotAndTheText() {
        show(pageCount = 3, slots = (0 until 3).associateWith { ready(AndroidColor.WHITE) })
        assertEquals(0, selectedDot())

        composeRule.onNodeWithTag(TrayTag).performTouchInput { swipeLeft() }
        composeRule.waitForIdle()

        assertEquals(1, state.visiblePage)
        assertEquals(1, selectedDot())
        composeRule.onAllNodesWithText("2 / 3", useUnmergedTree = true).assertCountEquals(1)
        composeRule.onAllNodesWithContentDescription(description(2, 3)).assertCountEquals(1)
    }

    @Test
    fun aPinchZoomsWithoutTurningThePageAndADoubleTapFitsAgain() {
        show(pageCount = 3, slots = mapOf(0 to ready(AndroidColor.WHITE), 1 to ready(Green), 2 to ready(AndroidColor.WHITE)))
        val (_, fitted) = captureWithPage()
        assertTrue("no peek before the pinch", greenBeside(fitted) > MinPeekPixels)

        composeRule.onNodeWithTag(TrayTag).performTouchInput { pinchAboutCenter(60f, 160f) }
        composeRule.waitForIdle()
        val zoomed = composeRule.runOnIdle { scales.getValue(0) }
        assertTrue("pinch scale $zoomed", zoomed > MinZoomed)
        assertEquals(0, state.visiblePage)
        assertEquals(0, selectedDot())
        // Paging is locked while the page is zoomed, so the next page does not peek.
        assertEquals("peek while zoomed", 0, greenBeside(fitted))

        composeRule.onNodeWithTag(TrayTag).performTouchInput { doubleClick(center) }
        composeRule.waitForIdle()
        assertEquals(1f, composeRule.runOnIdle { scales.getValue(0) }, Exact)
        assertEquals(0, state.visiblePage)
        assertTrue("no peek after fitting again", greenBeside(fitted) > MinPeekPixels)
    }

    /** Green (the next page's bitmap) beside the fitted page's rect, in a fresh capture. */
    private fun greenBeside(page: android.graphics.Rect): Int {
        val image = composeRule.onNodeWithTag(TrayTag).captureToImage().asAndroidBitmap()
        return pixelsRightOf(image, page, margin = 0.dp).count { (_, _, pixel) -> greenish(pixel) }
    }

    @Test
    fun aFailedPageOffersOneRetryThatRequestsThatPageOnce() {
        val failed = PdfViewerPageSlot.Error(PdfViewerPageRenderError.RENDER_FAILED)
        // The next page failed too: its peek must not offer a second retry.
        show(pageCount = 2, slots = mapOf(0 to failed, 1 to failed))
        val retry = composeRule.activity.getString(R.string.retry)

        composeRule.onAllNodesWithText(retry).assertCountEquals(1)
        composeRule.onNodeWithText(retry).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(0), retries)
    }

    @Test
    fun aRenderedNextPagePeeksRotatedAndTranslucentWithoutANode() {
        show(pageCount = 2, slots = mapOf(0 to ready(AndroidColor.WHITE), 1 to ready(Green)))

        // Only the page the user sees is a node: the peek's bitmap has none.
        composeRule.onAllNodesWithContentDescription(thumbnail()).assertCountEquals(1)
        val (image, page) = captureWithPage()
        val green = pixelsRightOf(image, page, margin = 0.dp).filter { (_, _, pixel) -> greenish(pixel) }
        assertTrue("no peek beside the page", green.size > MinPeekPixels)
        // Translucent: the paper's green over the tray, never the bitmap's own green.
        val blended = blend(Green, trayColor, PeekAlpha)
        assertTrue("the peek is opaque", green.none { (_, _, pixel) -> close(pixel, Green, OpaqueTolerance) })
        assertTrue("no pixel near the 75 % blend", green.any { (_, _, pixel) -> close(pixel, blended, ColorTolerance) })
        // Rotated clockwise: its left edge leans right towards the top. Two rows in the upper half,
        // where the edge stays clear of the page and its shadow.
        val upperRow = page.top + page.height() / 10
        val middleRow = page.centerY()
        fun leftEdge(row: Int) = green.filter { abs(it.second - row) <= 2 }.minOf { it.first }
        val lean = leftEdge(upperRow) - leftEdge(middleRow)
        assertTrue("left edge leans $lean px over ${middleRow - upperRow} px: not rotated", lean >= (middleRow - upperRow) * RotationSlopeFloor)
        // About nine tenths of the page, centred on it: one column inside the peek's left edge by more
        // than the edge's lean over half the peek (tan 3° of 0.45 page heights), so it crosses it whole.
        val column = leftEdge(middleRow) + (page.height() * PeekLeanFraction).roundToInt() + PeekColumnInsetPx
        val rows = (0 until image.height).filter { y -> greenish(image.getPixel(column, y)) }
        val span = rows.last() - rows.first() + 1
        assertEquals("peek height / page height", BoardPeekScale, span.toFloat() / page.height(), PeekScaleTolerance)
        assertEquals("peek centre", page.centerY().toFloat(), (rows.first() + rows.last()) / 2f, page.height() * PeekScaleTolerance)
    }

    @Test
    fun anUnrenderedNextPagePeeksAsBlankPaperAndAsksForNothing() {
        show(pageCount = 2, slots = mapOf(0 to ready(AndroidColor.WHITE)))

        val (image, page) = captureWithPage()
        val blended = blend(paperColor, trayColor, PeekAlpha)
        val beside = pixelsRightOf(image, page)
        assertTrue("no blank paper beside the page", beside.count { (_, _, pixel) -> close(pixel, blended, ColorTolerance) } > MinPeekPixels)
        assertTrue("the peek asked for a render: $renderRequests", 1 !in renderRequests)
        composeRule.onAllNodesWithText(composeRule.activity.getString(R.string.retry)).assertCountEquals(0)
    }

    @Test
    fun theLastPageHasNoPeek() {
        show(pageCount = 2, visiblePage = 1, slots = mapOf(0 to ready(Green), 1 to ready(AndroidColor.WHITE)))
        assertEquals(1, selectedDot())
        assertOnlyTrayBeside()
    }

    @Test
    fun aStillHasNoPeek() {
        show(pageCount = 2, slots = mapOf(0 to ready(AndroidColor.WHITE), 1 to ready(Green)), interactive = false)
        assertOnlyTrayBeside()
    }

    @Test
    fun thePageCastsAShadowOutsideItsClip() {
        show(pageCount = 1, slots = mapOf(0 to ready(AndroidColor.WHITE)))

        val (image, page) = captureWithPage()
        val below = image.getPixel(page.centerX(), page.bottom + ShadowProbePx)
        assertTrue(
            "below the page #${Integer.toHexString(below)} is not darker than the tray #${Integer.toHexString(trayColor)}",
            luminance(below) < luminance(trayColor) - MinShadowDrop
        )
    }

    /**
     * Dark paper is `document-paper` (Rafael 2026-12-12: "popraw"): a white rendered page reads as
     * that paper, multiplied, and the blank peek beside it is the same paper.
     */
    @Test
    fun theDarkPageLiesOnDocumentPaper() {
        show(pageCount = 2, slots = mapOf(0 to ready(AndroidColor.WHITE)), dark = true)

        val (image, page) = captureWithPage()
        assertTrue("not the dark theme's paper: #${Integer.toHexString(paperColor)}", !close(paperColor, AndroidColor.WHITE, OpaqueTolerance))
        val centre = image.getPixel(page.centerX(), page.centerY())
        assertTrue("page centre #${Integer.toHexString(centre)} is not document-paper #${Integer.toHexString(paperColor)}", close(centre, paperColor, TrayTolerance))
        val blended = blend(paperColor, trayColor, PeekAlpha)
        assertTrue("no dark paper peek beside the page", pixelsRightOf(image, page).count { (_, _, pixel) -> close(pixel, blended, ColorTolerance) } > MinPeekPixels)
    }

    /** On the light dark-theme paper the loading page's icon and spinner take dark, on-paper ink. */
    @Test
    fun aDarkLoadingPageDrawsItsPlaceholderInInkThatReadsOnThePaper() {
        show(pageCount = 1, slots = emptyMap(), dark = true)

        val image = composeRule.onNodeWithTag(TrayTag).captureToImage().asAndroidBitmap()
        val tray = trayBounds()
        val page = composeRule.onNodeWithContentDescription(description(1, 1)).getUnclippedBoundsInRoot()
        val density = composeRule.density.density
        fun px(value: Float) = (value * density).roundToInt()
        // The middle half of the page, where the icon and spinner sit, clear of the corners' arcs.
        val left = px((page.left - tray.left).value + page.width.value / 4)
        val top = px((page.top - tray.top).value + page.height.value / 4)
        val ink = (top until top + px(page.height.value / 2) step 2).sumOf { y ->
            (left until left + px(page.width.value / 2) step 2).count { x ->
                luminance(image.getPixel(x, y)) < luminance(paperColor) - MinInkDrop
            }
        }
        assertTrue("only $ink px of ink on the dark-theme paper", ink > MinInkPixels)
    }

    private fun show(
        pageCount: Int,
        slots: Map<Int, PdfViewerPageSlot>,
        visiblePage: Int = 0,
        interactive: Boolean = true,
        dark: Boolean = false
    ) {
        state = PdfViewerUiState(pageCount = pageCount, visiblePage = visiblePage, slots = slots)
        composeRule.setContent {
            if (dark) MaterialTheme(colorScheme = darkColorScheme()) { Preview(interactive) } else Preview(interactive)
        }
        composeRule.waitForIdle()
    }

    @androidx.compose.runtime.Composable
    private fun Preview(interactive: Boolean) {
        trayColor = BeamColors.current.surfaceLow.toArgb()
        paperColor = pdfPageSurfaceColor(PdfWorkspaceAppearance.PostScanBoard).toArgb()
        Box(modifier = Modifier.requiredSize(TrayWidth, TrayHeight)) {
            PdfWorkspaceContent(
                uiState = state,
                callbacks = PdfWorkspaceCallbacks(
                    onVisiblePageChanged = { page, _ -> state = state.copy(visiblePage = page) },
                    onPageNeedsRender = { page, _ -> renderRequests += page },
                    onRetryPage = { page, _ -> retries += page }
                ),
                modifier = Modifier.fillMaxSize().testTag(TrayTag),
                config = PdfWorkspaceConfig(
                    pageLayout = PdfWorkspacePageLayout.Horizontal,
                    pagingEnabled = interactive,
                    pageIndicatorFormat = PdfViewerPageIndicatorFormat.Compact,
                    pageOverlay = ScaleProbe,
                    appearance = PdfWorkspaceAppearance.PostScanBoard
                )
            )
        }
    }

    private val ScaleProbe: @androidx.compose.runtime.Composable androidx.compose.foundation.layout.BoxScope.(Int, Float) -> Unit =
        { page, scale -> SideEffect { scales[page] = scale } }

    /** Columns beside the page, past its shadow, to the tray's right edge; any colour but the tray is a peek. */
    private fun assertOnlyTrayBeside() {
        val (image, page) = captureWithPage()
        val foreign = pixelsRightOf(image, page).filterNot { (_, _, pixel) -> close(pixel, trayColor, TrayTolerance) }
        assertTrue("${foreign.size} px beside the last page are not tray, e.g. ${foreign.take(3)}", foreign.size <= StrayPixels)
    }

    private fun pixelsRightOf(
        image: Bitmap,
        page: android.graphics.Rect,
        margin: androidx.compose.ui.unit.Dp = ShadowMargin
    ): List<Triple<Int, Int, Int>> {
        val from = page.right + 1 + with(composeRule.density) { margin.roundToPx() }
        return (page.top until page.bottom step 2).flatMap { y ->
            // Short of the right edge: near the page's top the container's 36 dp arc cuts a few px off.
            (from until image.width - ArcEdgePx).map { x -> Triple(x, y, image.getPixel(x, y)) }
        }
    }

    private fun captureWithPage(): Pair<Bitmap, android.graphics.Rect> {
        val image = composeRule.onNodeWithTag(TrayTag).captureToImage().asAndroidBitmap()
        val tray = trayBounds()
        val page = pageBounds()
        val density = composeRule.density.density
        fun px(value: Float) = (value * density).roundToInt()
        return image to android.graphics.Rect(
            px((page.left - tray.left).value),
            px((page.top - tray.top).value),
            px((page.right - tray.left).value),
            px((page.bottom - tray.top).value)
        )
    }

    private fun trayBounds(): DpRect = composeRule.onNodeWithTag(TrayTag).getUnclippedBoundsInRoot()

    /** The page's window: the bitmap fills it ([ContentScale.Fit] of a page-shaped bitmap). */
    private fun pageBounds(): DpRect = composeRule.onNodeWithContentDescription(thumbnail()).getUnclippedBoundsInRoot()

    private fun dotCount(): Int =
        composeRule.onAllNodesWithTag(BoardCounterDotTag, useUnmergedTree = true).fetchSemanticsNodes().size

    private fun selectedDot(): Int =
        composeRule.onAllNodesWithTag(BoardCounterDotTag, useUnmergedTree = true).fetchSemanticsNodes()
            .indexOfFirst { it.config.getOrElse(SemanticsProperties.Selected) { false } }

    private fun description(page: Int, count: Int) =
        composeRule.activity.getString(R.string.pdf_viewer_page_indicator_a11y, page, count)

    private fun thumbnail() = composeRule.activity.getString(R.string.cd_document_thumbnail)

    private fun assertSameBounds(what: String, expected: DpRect, actual: DpRect) {
        assertEquals("$what left", expected.left.value, actual.left.value, 1f)
        assertEquals("$what top", expected.top.value, actual.top.value, 1f)
        assertEquals("$what right", expected.right.value, actual.right.value, 1f)
        assertEquals("$what bottom", expected.bottom.value, actual.bottom.value, 1f)
    }

    private fun TouchInjectionScope.pinchAboutCenter(fromHalfSpan: Float, toHalfSpan: Float) {
        val c = center
        down(0, c + Offset(-fromHalfSpan, 0f))
        down(1, c + Offset(fromHalfSpan, 0f))
        repeat(PinchSteps) { step ->
            val half = fromHalfSpan + (toHalfSpan - fromHalfSpan) * (step + 1) / PinchSteps
            moveTo(0, c + Offset(-half, 0f))
            moveTo(1, c + Offset(half, 0f))
        }
        up(1)
        up(0)
    }

    private fun ready(color: Int): PdfViewerPageSlot.Ready {
        val bitmap = Bitmap.createBitmap(PageWidthPx, PageHeightPx, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)
        return PdfViewerPageSlot.Ready(bitmap)
    }

    private fun greenish(pixel: Int): Boolean =
        AndroidColor.green(pixel) > AndroidColor.red(pixel) + GreenMargin &&
            AndroidColor.green(pixel) > AndroidColor.blue(pixel) + GreenMargin

    private fun blend(top: Int, under: Int, alpha: Float): Int = AndroidColor.rgb(
        (AndroidColor.red(top) * alpha + AndroidColor.red(under) * (1 - alpha)).roundToInt(),
        (AndroidColor.green(top) * alpha + AndroidColor.green(under) * (1 - alpha)).roundToInt(),
        (AndroidColor.blue(top) * alpha + AndroidColor.blue(under) * (1 - alpha)).roundToInt()
    )

    private fun close(a: Int, b: Int, tolerance: Int): Boolean =
        abs(AndroidColor.red(a) - AndroidColor.red(b)) +
            abs(AndroidColor.green(a) - AndroidColor.green(b)) +
            abs(AndroidColor.blue(a) - AndroidColor.blue(b)) <= tolerance

    private fun luminance(pixel: Int): Int = AndroidColor.red(pixel) + AndroidColor.green(pixel) + AndroidColor.blue(pixel)

    private companion object {
        const val TrayTag = "pdf-workspace-postscan-preview"
        val TrayWidth = 380.dp
        val TrayHeight = 383.dp

        /** Past the page's shadow, where only the tray or a peek can be. */
        val ShadowMargin = 16.dp
        const val ShadowProbePx = 3
        const val ArcEdgePx = 8
        const val MinShadowDrop = 6
        const val PageWidthPx = 707
        const val PageHeightPx = 1000
        val Green = AndroidColor.rgb(0, 170, 0)
        const val GreenMargin = 40
        const val MinPeekPixels = 200
        const val StrayPixels = 0
        const val ColorTolerance = 30
        const val TrayTolerance = 12
        const val OpaqueTolerance = 20
        const val PinchSteps = 10
        const val MinZoomed = 1.05f
        const val Exact = 0.01f

        /** tan 3° is 0.052; half of it leaves room for antialiasing at the edge. */
        const val RotationSlopeFloor = 0.026f
        const val PeekColumnInsetPx = 6
        const val MinInkDrop = 240
        const val MinInkPixels = 100
        const val PeekLeanFraction = 0.05f

        /** The board draws the next page at about nine tenths of the current one. */
        const val BoardPeekScale = 0.9f
        const val PeekScaleTolerance = 0.03f
    }
}
