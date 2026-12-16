package com.rafaelpaula.beamdocs.pdf.ui.viewer

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderError
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionError
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreen
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTheme
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Reading Detail's page in Redesign B (podglad-b P5): the board's paper frame without a peek
 * (P5-AC1), the opening placeholder at the loaded page's bounds (P5-AC1), the dark counter pill on the
 * page's top-right corner that follows a swipe and keeps "1 z 1" on one page (P5-AC3), and the
 * board's failed page and failed session (P5-AC4). Since Rafael's 2026-12-16 fixes ("Tak, popraw 1 i
 * 2") the page sits at the top of its budget and the tray around it is invisible on the host.
 */
@RunWith(AndroidJUnit4::class)
class PdfWorkspaceDetailBoardInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val appearance = PdfWorkspaceAppearance.DetailBoard

    /** A short budget leaves room beside the page, where a peek would show; Detail draws none (D4). */
    @Test
    fun thePageLiesOnTheBoardPaperWithItsCornersClippedAndNoPeek() {
        val requestedWidths = mutableListOf<Int>()
        setDetail(budgetHeight = TightHeight) {
            Workspace(
                uiState = PdfViewerUiState(
                    pageCount = 4,
                    visiblePage = 0,
                    slots = mapOf(0 to PdfViewerPageSlot.Ready(page(AndroidColor.WHITE)), 1 to PdfViewerPageSlot.Ready(page(Green)))
                ),
                callbacks = PdfWorkspaceCallbacks(onVisiblePageChanged = { _, width -> requestedWidths += width }),
                chromeAlpha = 0f
            )
        }

        val image = composeRule.onNodeWithTag(TrayTag).captureToImage().asAndroidBitmap()
        val page = pageRectPx()
        assertEquals(
            "render request for a ${image.width} x ${image.height} px tray",
            pdfWorkspaceTargetWidthPx(PdfWorkspacePageLayout.Horizontal, image.width, image.height, appearance.pagePaddingPx(composeRule.density)),
            requestedWidths.lastOrNull()
        )
        assertTrue("the host does not show above the page", close(image.getPixel(image.width / 2, 1), HostBackground.toArgb(), TrayTolerance))
        assertTrue("the page corner is not clipped", !close(image.getPixel(page.left, page.top), AndroidColor.WHITE, PaperTolerance))
        assertTrue("the page is not white inside", close(image.getPixel(page.centerX(), page.centerY()), AndroidColor.WHITE, PaperTolerance))
        assertTrue("there is no room beside the page for this check", image.width - page.right > 40)
        var green = 0
        for (x in page.right until image.width) for (y in 0 until image.height) if (greenish(image.getPixel(x, y))) green++
        assertEquals("the next page peeks beside Detail's page", 0, green)
    }

    @Test
    fun theOpeningPlaceholderHasTheLoadedPagesBounds() {
        var loaded by mutableStateOf(false)
        setDetail(budgetHeight = RoomyHeight) {
            if (loaded) {
                Workspace(PdfViewerUiState(pageCount = 4, visiblePage = 0, slots = mapOf(0 to PdfViewerPageSlot.Ready(page(AndroidColor.WHITE)))))
            } else {
                PdfWorkspaceOpeningPage(thumbnailUri = "file:///synthetic-missing-thumbnail.png", appearance = appearance, modifier = Modifier.testTag(TrayTag))
            }
        }
        val opening = pageBounds()
        assertEquals("the placeholder is not at the top of its budget", appearance.pageInsets.top.value, opening.top, 1f)
        loaded = true
        composeRule.waitForIdle()
        val page = pageBounds()
        assertEquals(page.left, opening.left, 1f)
        assertEquals(page.top, opening.top, 1f)
        assertEquals(page.right, opening.right, 1f)
        assertEquals(page.bottom, opening.bottom, 1f)
    }

    /** Fix 2 (2026-12-16): no container around Detail's page; the host's background shows through. */
    @Test
    fun theTrayAroundThePageIsInvisibleOnTheHostInLight() = assertInvisibleTray(dark = false)

    @Test
    fun theTrayAroundThePageIsInvisibleOnTheHostInDark() = assertInvisibleTray(dark = true)

    private fun assertInvisibleTray(dark: Boolean) {
        setDetail(budgetHeight = RoomyHeight, dark = dark) {
            Workspace(PdfViewerUiState(pageCount = 4, visiblePage = 0, slots = mapOf(0 to PdfViewerPageSlot.Ready(page(AndroidColor.WHITE)))))
        }
        val image = composeRule.onNodeWithTag(TrayTag).captureToImage().asAndroidBitmap()
        val page = pageRectPx()
        val host = HostBackground.toArgb()
        // The tray's corner, its top edge and its left inset beside the page's middle: never the page or its shadow.
        listOf(1 to 1, image.width / 2 to 1, image.width - 2 to 1, page.left / 2 to page.centerY()).forEach { (x, y) ->
            val pixel = image.getPixel(x, y)
            assertTrue("tray pixel ($x, $y) ${Integer.toHexString(pixel)} is not the host's", close(pixel, host, TrayTolerance))
        }
    }

    /** Fix 1 (2026-12-16): the loaded page, the failed session and the placeholder all sit at the top. */
    @Test
    fun theFailedSessionHasTheLoadedPagesBoundsAtTheTopOfTheBudget() {
        var failed by mutableStateOf(true)
        setDetail(budgetHeight = RoomyHeight) {
            Workspace(
                if (failed) {
                    PdfViewerUiState(pageCount = 4, visiblePage = 0, viewerError = PdfViewerSessionError.OPEN_FAILED)
                } else {
                    PdfViewerUiState(pageCount = 4, visiblePage = 0, slots = mapOf(0 to PdfViewerPageSlot.Ready(page(AndroidColor.WHITE))))
                }
            )
        }
        val error = paintedBoundsPx()
        failed = false
        composeRule.waitForIdle()
        val page = paintedBoundsPx()
        listOf(page.left to error.left, page.top to error.top, page.right to error.right, page.bottom to error.bottom).forEach { (expected, actual) ->
            assertEquals("failed session $error vs page $page", expected.toFloat(), actual.toFloat(), 2f)
        }
        val loaded = pageRectPx()
        val insetPx = with(composeRule.density) { appearance.pageInsets.top.toPx() }
        assertEquals("the page is not at the top of its budget", insetPx, loaded.top.toFloat(), 2f)
        assertEquals("the tray is not at the top of its budget", 0f, composeRule.onNodeWithTag(TrayTag).getUnclippedBoundsInRoot().top.value, 1f)
    }

    /**
     * A tray taller than the page (no tray box): the page window is centred in it, and the pill still
     * follows the page, 12 dp inside its corner - the vertical term of [pageIndicatorPadding].
     */
    @Test
    fun thePillStaysOnThePageInATrayTallerThanThePage() {
        setDetail(budgetHeight = RoomyHeight, trayBox = false) {
            Workspace(PdfViewerUiState(pageCount = 4, visiblePage = 0, slots = mapOf(0 to PdfViewerPageSlot.Ready(page(AndroidColor.WHITE)))))
        }
        val pill = composeRule.onNodeWithContentDescription(spoken(1, 4)).getUnclippedBoundsInRoot()
        val page = pageBounds()
        assertEquals("pill's distance from the page's top", BeamUi.space12.value, pill.top.value - page.top, 1.5f)
        assertEquals("pill's distance from the page's right edge", BeamUi.space12.value, page.right - pill.right.value, 1.5f)
    }

    @Test
    fun theCounterIsADarkPillOnThePagesTopRightThatFollowsASwipeInLightUnderAShortTray() = assertCounter(dark = false, budgetHeight = TightHeight)

    @Test
    fun theCounterIsADarkPillOnThePagesTopRightThatFollowsASwipeInDark() = assertCounter(dark = true, budgetHeight = RoomyHeight)

    /** A short tray caps the page by height and centres it, so the pill must follow the page, not the tray. */
    private fun assertCounter(dark: Boolean, budgetHeight: Dp) {
        var visiblePage by mutableStateOf(0)
        var pillColor = 0
        setDetail(budgetHeight = budgetHeight, dark = dark) {
            pillColor = pdfPageCounterColors(appearance).container.toArgb()
            Workspace(
                uiState = PdfViewerUiState(
                    pageCount = 4,
                    visiblePage = visiblePage,
                    slots = (0 until 4).associateWith { PdfViewerPageSlot.Ready(page(AndroidColor.WHITE)) }
                ),
                callbacks = PdfWorkspaceCallbacks(onVisiblePageChanged = { index, _ -> visiblePage = index })
            )
        }
        val expected = if (dark) DarkPill else LightPill
        assertEquals("pill colour", Integer.toHexString(expected), Integer.toHexString(pillColor))

        val counter = composeRule.onNodeWithContentDescription(spoken(1, 4))
        val pill = counter.getUnclippedBoundsInRoot()
        val page = pageBounds()
        val inset = BeamUi.space12
        assertEquals("pill's distance from the page's right edge", inset.value, page.right - pill.right.value, 1.5f)
        assertEquals("pill's distance from the page's top", inset.value, pill.top.value - page.top, 1.5f)
        val image = counter.captureToImage().asAndroidBitmap()
        assertTrue("pill is not painted ${Integer.toHexString(expected)}", close(image.getPixel(image.width / 2, 2), expected))

        composeRule.onNodeWithTag(TrayTag).performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription(spoken(2, 4)).assertExists()
    }

    /**
     * The paper window is A4-shaped for every page and the bitmap is fitted inside it, so a landscape
     * page keeps the pill on its paper, at the same place as a portrait page's (coordinator review).
     */
    @Test
    fun aLandscapePageKeepsThePillOnItsPaperWhereAPortraitPageHasIt() {
        var visiblePage by mutableStateOf(0)
        setDetail(budgetHeight = RoomyHeight) {
            Workspace(
                uiState = PdfViewerUiState(
                    pageCount = 2,
                    visiblePage = visiblePage,
                    slots = mapOf(0 to PdfViewerPageSlot.Ready(landscape(Green)), 1 to PdfViewerPageSlot.Ready(page(Green)))
                ),
                callbacks = PdfWorkspaceCallbacks(onVisiblePageChanged = { index, _ -> visiblePage = index })
            )
        }
        val tray = composeRule.onNodeWithTag(TrayTag).getUnclippedBoundsInRoot()
        val landscapePill = composeRule.onNodeWithContentDescription(spoken(1, 2)).getUnclippedBoundsInRoot()
        val image = composeRule.onNodeWithTag(TrayTag).captureToImage().asAndroidBitmap()
        fun px(value: Dp) = with(composeRule.density) { value.toPx() }.roundToInt()
        val besidePill = image.getPixel(px(landscapePill.right - tray.left + BeamUi.space4), px(landscapePill.top - tray.top - BeamUi.space4))
        assertTrue("the pill is not on the landscape page's paper", close(besidePill, AndroidColor.WHITE, PaperTolerance))

        composeRule.onNodeWithTag(TrayTag).performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        val portraitPill = composeRule.onNodeWithContentDescription(spoken(2, 2)).getUnclippedBoundsInRoot()
        assertEquals("pill's top moved between a landscape and a portrait page", landscapePill.top.value, portraitPill.top.value, 0.5f)
        assertEquals("pill's right moved between a landscape and a portrait page", landscapePill.right.value, portraitPill.right.value, 0.5f)
    }

    @Test
    fun onePageKeepsItsOneOfOneCounter() {
        setDetail(budgetHeight = RoomyHeight) {
            Workspace(PdfViewerUiState(pageCount = 1, visiblePage = 0, slots = mapOf(0 to PdfViewerPageSlot.Ready(page(AndroidColor.WHITE)))))
        }
        composeRule.onNodeWithContentDescription(spoken(1, 1)).assertExists()
    }

    @Test
    fun aSessionErrorShowsTheTypedMessageWithoutRetryOrCounter() {
        setDetail(budgetHeight = RoomyHeight) {
            Workspace(PdfViewerUiState(pageCount = 4, visiblePage = 0, viewerError = PdfViewerSessionError.OPEN_FAILED))
        }
        composeRule.onNodeWithText(string(R.string.pdf_preview_error_open_failed)).assertExists()
        assertEquals(0, composeRule.onAllNodesWithText(string(R.string.retry)).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithContentDescription(spoken(1, 4)).fetchSemanticsNodes().size)
    }

    /** P5-AC4: Retry asks for that page once; success replaces it; a second failure offers Retry again. */
    @Test
    fun retryRequestsThatPageOnceAndASecondFailureOffersItAgain() {
        val retries = mutableListOf<Pair<Int, Int>>()
        val failed = PdfViewerPageSlot.Error(PdfViewerPageRenderError.RENDER_FAILED)
        var slot by mutableStateOf<PdfViewerPageSlot>(failed)
        var targetWidth = 0
        setDetail(budgetHeight = RoomyHeight) {
            Workspace(
                uiState = PdfViewerUiState(pageCount = 4, visiblePage = 2, slots = mapOf(2 to slot)),
                callbacks = PdfWorkspaceCallbacks(
                    onVisiblePageChanged = { _, width -> targetWidth = width },
                    onPageNeedsRender = { _, _ -> },
                    onRetryPage = { index, width -> retries += index to width }
                )
            )
        }
        composeRule.onNodeWithText(string(R.string.pdf_preview_error_corrupted)).assertExists()
        composeRule.onNodeWithText(string(R.string.retry)).performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(2 to targetWidth), retries)

        slot = PdfViewerPageSlot.Ready(page(AndroidColor.WHITE))
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodesWithText(string(R.string.retry)).fetchSemanticsNodes().size)
        composeRule.onNodeWithContentDescription(string(R.string.cd_document_thumbnail)).assertExists()

        slot = failed
        composeRule.waitForIdle()
        composeRule.onNodeWithText(string(R.string.retry)).assertExists()
        assertEquals("a failure retried on its own", 1, retries.size)
    }

    /**
     * Detail's tray does not clip (2026-12-16 follow-up of fix 2): its rounded clip cut the page's
     * shadow 10 dp out, so a rounded outline of the invisible tray showed in light. Across the old
     * clip line - the bottom edge and the bottom-left arc - the shadow changes no more than it does
     * just inside it, and further out the host shows untouched.
     */
    @Test
    fun theShadowFallsOffPastTheOldTrayEdgeWithoutAStepInLight() {
        setDetail(budgetHeight = RoomyHeight, host = LightHost) {
            Workspace(PdfViewerUiState(pageCount = 4, visiblePage = 0, slots = mapOf(0 to PdfViewerPageSlot.Ready(page(AndroidColor.WHITE)))))
        }
        val image = composeRule.onNodeWithTag(HostTag).captureToImage().asAndroidBitmap()
        val tray = trayRectInHostPx()
        val dp = composeRule.density.density
        val radius = appearance.trayCornerRadius.value * dp
        val diagonal = 1f / sqrt(2f)
        val arcCentre = Offset(tray.left + radius, tray.bottom - radius)
        listOf(
            "bottom edge" to (Offset(tray.centerX().toFloat(), tray.bottom.toFloat()) to Offset(0f, dp)),
            "bottom-left arc" to (arcCentre + Offset(-radius * diagonal, radius * diagonal) to Offset(-dp * diagonal, dp * diagonal))
        ).forEach { (where, probe) ->
            val (edge, outward) = probe
            fun lumaAt(steps: Float): Int = luma(image.getPixel((edge.x + outward.x * steps).roundToInt(), (edge.y + outward.y * steps).roundToInt()))
            val inner = lumaAt(-3f)
            val inside = lumaAt(-1f)
            val outside = lumaAt(1f)
            assertTrue(
                "$where: shadow steps at the old tray edge, luma $inner / $inside | $outside",
                abs(inside - outside) <= abs(inner - inside) + StepTolerance
            )
        }
        val bandY = (tray.bottom + ShadowReach.value * dp).roundToInt()
        assertTrue("no host below the tray for the band check", bandY < image.height)
        val host = LightHost.toArgb()
        for (x in tray.left until tray.right) {
            val pixel = image.getPixel(x, bandY)
            assertTrue("($x, $bandY) ${Integer.toHexString(pixel)} is not the host's", close(pixel, host, BandTolerance))
        }
    }

    /**
     * Without a tray clip a zoomed page is still held by its own window's clip, inside the tray. A
     * guard: it passed with the tray clip too, as the window's clip was already the one that held it.
     */
    @Test
    fun aZoomedPageNeverDrawsOutsideItsWindowInsideTheTray() {
        var drawnScale = 1f
        setDetail(budgetHeight = RoomyHeight, host = LightHost) {
            Workspace(
                uiState = PdfViewerUiState(pageCount = 4, visiblePage = 0, slots = mapOf(0 to PdfViewerPageSlot.Ready(page(Green)))),
                pageOverlay = { _, scale -> drawnScale = scale }
            )
        }
        // The window at rest: once zoomed, the bitmap's own bounds grow past it.
        val tray = trayRectInHostPx()
        val page = pageRectPx().apply { offset(tray.left, tray.top) }
        composeRule.onNodeWithTag(TrayTag).performTouchInput { pinchAboutCenter(60f, 240f) }
        composeRule.waitForIdle()
        assertTrue("zoomed to $drawnScale", composeRule.runOnIdle { drawnScale } > 1.5f)
        val image = composeRule.onNodeWithTag(HostTag).captureToImage().asAndroidBitmap()
        assertTrue("the page window $page is not inside the tray $tray", tray.contains(page))
        // One pixel of slack for the window's anti-aliased edge at a fractional pixel offset.
        val window = android.graphics.Rect(page).apply { inset(-1, -1) }
        var outside = 0
        for (y in 0 until image.height) for (x in 0 until image.width) {
            if (!window.contains(x, y) && greenish(image.getPixel(x, y))) outside++
        }
        assertEquals("green pixels of the zoomed page outside its window", 0, outside)
        assertTrue("the zoomed page does not fill its window", greenish(image.getPixel(page.left + 40, page.top + 40)))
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

    private fun trayRectInHostPx(): android.graphics.Rect {
        val host = composeRule.onNodeWithTag(HostTag).getUnclippedBoundsInRoot()
        val tray = composeRule.onNodeWithTag(TrayTag).getUnclippedBoundsInRoot()
        fun px(value: Dp) = with(composeRule.density) { value.toPx() }.roundToInt()
        return android.graphics.Rect(px(tray.left - host.left), px(tray.top - host.top), px(tray.right - host.left), px(tray.bottom - host.top))
    }

    private fun luma(pixel: Int): Int =
        (299 * AndroidColor.red(pixel) + 587 * AndroidColor.green(pixel) + 114 * AndroidColor.blue(pixel)) / 1000

    @Composable
    private fun Workspace(
        uiState: PdfViewerUiState,
        callbacks: PdfWorkspaceCallbacks = PdfWorkspaceCallbacks(onVisiblePageChanged = { _, _ -> }),
        chromeAlpha: Float = 1f,
        pageOverlay: @Composable BoxScope.(pageIndex: Int, scale: Float) -> Unit = NoPageOverlay
    ) {
        PdfWorkspaceContent(
            uiState = uiState,
            callbacks = callbacks,
            modifier = Modifier.fillMaxSize().testTag(TrayTag),
            config = PdfWorkspaceConfig(
                pageLayout = PdfWorkspacePageLayout.Horizontal,
                chromeAlpha = chromeAlpha,
                appearance = appearance,
                pageOverlay = pageOverlay
            )
        )
    }

    private fun setDetail(
        budgetHeight: Dp,
        dark: Boolean = false,
        trayBox: Boolean = true,
        host: Color = HostBackground,
        content: @Composable () -> Unit
    ) {
        composeRule.setContent {
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                BeamScreenTheme(BeamScreen.Detail) {
                    // A host background no theme role has, so a painted tray of any role shows.
                    Box(modifier = Modifier.size(BudgetWidth, budgetHeight).background(host).testTag(HostTag)) {
                        if (trayBox) {
                            PdfWorkspaceTrayBox(
                                pageLayout = PdfWorkspacePageLayout.Horizontal,
                                modifier = Modifier.fillMaxSize(),
                                appearance = appearance,
                                content = { content() }
                            )
                        } else {
                            content()
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun pageBounds(): Rect {
        val bounds = composeRule.onNodeWithContentDescription(string(R.string.cd_document_thumbnail)).getUnclippedBoundsInRoot()
        return Rect(bounds.left.value, bounds.top.value, bounds.right.value, bounds.bottom.value)
    }

    /** The extent, in tray pixels, of everything not the host's background: page, error and shadow. */
    private fun paintedBoundsPx(): android.graphics.Rect {
        val image = composeRule.onNodeWithTag(TrayTag).captureToImage().asAndroidBitmap()
        val host = HostBackground.toArgb()
        var left = image.width
        var top = image.height
        var right = -1
        var bottom = -1
        for (y in 0 until image.height) for (x in 0 until image.width) {
            if (!close(image.getPixel(x, y), host, TrayTolerance)) {
                left = minOf(left, x)
                top = minOf(top, y)
                right = maxOf(right, x)
                bottom = maxOf(bottom, y)
            }
        }
        return android.graphics.Rect(left, top, right, bottom)
    }

    private fun pageRectPx(): android.graphics.Rect {
        val tray = composeRule.onNodeWithTag(TrayTag).getUnclippedBoundsInRoot()
        val page = composeRule.onNodeWithContentDescription(string(R.string.cd_document_thumbnail)).getUnclippedBoundsInRoot()
        fun px(value: Dp) = with(composeRule.density) { value.toPx() }.roundToInt()
        return android.graphics.Rect(px(page.left - tray.left), px(page.top - tray.top), px(page.right - tray.left), px(page.bottom - tray.top))
    }

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun spoken(page: Int, count: Int): String = composeRule.activity.getString(R.string.pdf_viewer_page_indicator_a11y, page, count)

    private fun page(color: Int): Bitmap =
        Bitmap.createBitmap(PageShortPx, PageLongPx, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }

    private fun landscape(color: Int): Bitmap =
        Bitmap.createBitmap(PageLongPx, PageShortPx, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }

    /** A peek is translucent: the green page blended into the container still reads green-dominant. */
    private fun greenish(pixel: Int): Boolean =
        AndroidColor.green(pixel) - AndroidColor.red(pixel) > GreenMargin && AndroidColor.green(pixel) - AndroidColor.blue(pixel) > GreenMargin

    private fun close(a: Int, b: Int, tolerance: Int = ColorTolerance): Boolean =
        abs(AndroidColor.red(a) - AndroidColor.red(b)) +
            abs(AndroidColor.green(a) - AndroidColor.green(b)) +
            abs(AndroidColor.blue(a) - AndroidColor.blue(b)) <= tolerance

    private companion object {
        const val TrayTag = "pdf-workspace-detail-tray"
        const val HostTag = "pdf-workspace-detail-host"
        const val PinchSteps = 10

        /** Detail's light screen background, near `B-Podglad`'s, where a cut shadow shows most. */
        val LightHost = Color(0xFFE8ECF6)

        /** Luma levels the shadow may change across the old edge beyond its slope just inside it. */
        const val StepTolerance = 2

        /** How far past the tray's edge the page's 8 dp shadow has faded into the host. */
        val ShadowReach = 32.dp
        const val BandTolerance = 6
        val BudgetWidth = 372.dp
        val RoomyHeight = 700.dp
        val TightHeight = 300.dp
        const val PageShortPx = 707
        const val PageLongPx = 1000
        const val ColorTolerance = 60
        const val PaperTolerance = 12
        const val TrayTolerance = 24
        val HostBackground = Color(0xFF8A2BE2)
        const val GreenMargin = 60
        val Green = AndroidColor.rgb(0, 170, 0)

        /** `inverse-surface` light and `bottom-nav-container` dark of `redesignB` (D5). */
        val LightPill = 0xFF0B1640.toInt()
        val DarkPill = 0xFF121726.toInt()
    }
}
