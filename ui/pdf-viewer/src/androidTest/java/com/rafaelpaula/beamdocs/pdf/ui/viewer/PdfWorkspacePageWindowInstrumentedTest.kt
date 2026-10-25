package com.rafaelpaula.beamdocs.pdf.ui.viewer

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Fill and Sign R6c. Without compensation - PostScan, the plain viewer, Detail outside typing - a
 * page's window and paper are where `aspectRatio` laid the page out before R6c, to the pixel,
 * zoomed or not, in both page layouts: the reference beside each case is the pre-R6c layout
 * itself. With the keyboard, the window is as wide as the tray and a 30% element at 2x shows
 * whole; that scene is also saved as a screenshot (synthetic content only) under [LogTag].
 * R6d: through a keyboard cycle a compensated page asks for no render at another width, while
 * an uncompensated one asks for the narrowed width and back, as before.
 */
@RunWith(AndroidJUnit4::class)
class PdfWorkspacePageWindowInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var room by mutableStateOf(IntSize(1, 1))
    private var layout by mutableStateOf(PdfWorkspacePageLayout.Horizontal)
    private var showsReference by mutableStateOf(false)
    private var keyboard by mutableStateOf(false)
    private var paper: LayoutCoordinates? = null
    private var element: LayoutCoordinates? = null
    private var reference: LayoutCoordinates? = null
    private val renderWidths = mutableListOf<Int>()

    @Test
    fun withoutCompensationAPagerPageIsWhereItWasBeforeR6c() =
        characterize(PdfWorkspacePageLayout.Horizontal, HorizontalRooms)

    @Test
    fun withoutCompensationAListPageIsWhereItWasBeforeR6c() =
        characterize(PdfWorkspacePageLayout.Vertical, VerticalRooms)

    @Test
    fun withTheKeyboardTheWindowIsAsWideAsTheTrayAndATwoTimesElementShowsWhole() {
        room = RestingRoom
        setScene()
        doubleTapThePaper()
        composeRule.runOnIdle {
            keyboard = true
            room = KeyboardRoom
        }
        composeRule.waitForIdle()
        saveScreenshot("r6c-keyboard-2x")

        val (window, drawn) = composeRule.runOnIdle {
            checkNotNull(paper).boundsInRoot() to checkNotNull(element).drawnInRoot()
        }
        Log.i(LogTag, "keyboard 2x: window $window element $drawn")
        val padding = with(composeRule.density) { PdfWorkspaceMetrics.pageContentPadding.toPx() }
        val margin = with(composeRule.density) { BeamUi.space16.toPx() }
        assertTrue("window $window", window.width >= KeyboardRoom.width - 2 * padding - Pixel)
        assertTrue("left: $drawn in $window", drawn.left >= window.left + margin - Pixel)
        assertTrue("right: $drawn in $window", drawn.right <= window.right - margin + Pixel)
        assertTrue("top: $drawn in $window", drawn.top >= window.top + margin - Pixel)
        assertTrue("bottom: $drawn in $window", drawn.bottom <= window.bottom - margin + Pixel)
    }

    @Test
    fun throughTheKeyboardACompensatedPageAsksForNoOtherRenderWidth() {
        assertEquals(listOf(RestingRenderWidth), keyboardCycle(compensated = true))
    }

    @Test
    fun throughTheKeyboardAnUncompensatedPageRendersAtTheNarrowedWidthAsBefore() {
        assertEquals(
            listOf(RestingRenderWidth, KeyboardRenderWidth, RestingRenderWidth),
            keyboardCycle(compensated = false)
        )
    }

    /** The render widths the page asks for: at rest, with the keyboard, and at rest again. */
    private fun keyboardCycle(compensated: Boolean): List<Int> {
        room = RestingRoom
        setScene()
        composeRule.runOnIdle {
            keyboard = compensated
            room = KeyboardRoom
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            keyboard = false
            room = RestingRoom
        }
        composeRule.waitForIdle()
        val widths = composeRule.runOnIdle { renderWidths.toList() }
        Log.i(LogTag, "keyboard cycle, compensated $compensated: render widths $widths")
        return widths
    }

    private fun characterize(pageLayout: PdfWorkspacePageLayout, rooms: List<IntSize>) {
        layout = pageLayout
        room = rooms.first()
        setScene()
        for (next in rooms) {
            composeRule.runOnIdle {
                room = next
                showsReference = true
            }
            val expected = composeRule.runOnIdle { checkNotNull(reference).boundsInRoot() }
            composeRule.runOnIdle { showsReference = false }
            val page = composeRule.runOnIdle { checkNotNull(paper).drawnInRoot() }
            assertRect("$pageLayout $next page", expected, page)

            // Zoomed, the paper shows exactly through the window: the clip is the old page's.
            doubleTapThePaper()
            val window = composeRule.runOnIdle { checkNotNull(paper).boundsInRoot() }
            Log.i(LogTag, "$pageLayout $next: page $page, zoomed window $window, before R6c $expected")
            assertRect("$pageLayout $next zoomed window", expected, window)
            doubleTapThePaper()
        }
    }

    private fun setScene() {
        val pageBitmap = syntheticPage()
        composeRule.setContent {
            val density = composeRule.density
            Box(
                modifier = Modifier
                    .requiredSize(with(density) { room.width.toDp() }, with(density) { room.height.toDp() })
                    .testTag(ContainerTag)
            ) {
                if (showsReference) ReferenceBeforeR6c(layout) else Workspace(pageBitmap)
            }
        }
        composeRule.waitForIdle()
    }

    @Composable
    private fun Workspace(pageBitmap: Bitmap) {
        PdfWorkspaceContent(
            uiState = PdfViewerUiState(pageCount = 1, slots = mapOf(0 to PdfViewerPageSlot.Ready(pageBitmap))),
            callbacks = PdfWorkspaceCallbacks(onVisiblePageChanged = { _, width -> renderWidths += width }),
            modifier = Modifier.fillMaxSize(),
            config = PdfWorkspaceConfig(
                pageLayout = layout,
                pageOverlay = { _, _ -> ProbeOverlay() },
                keepPageScreenSize = { keyboard },
                pageFocus = { if (keyboard) ElementRect else null }
            )
        )
    }

    @Composable
    private fun BoxScope.ProbeOverlay() {
        Box(Modifier.fillMaxSize().onGloballyPositioned { paper = it }) {
            for (i in 1 until 10) {
                Box(Modifier.fractionalRect(Rect(i / 10f, 0f, i / 10f + 0.003f, 1f)).background(GridColor))
                Box(Modifier.fractionalRect(Rect(0f, i / 10f, 1f, i / 10f + 0.002f)).background(GridColor))
            }
            Box(
                Modifier
                    .fractionalRect(ElementRect)
                    .background(Color(0x553D7A5C))
                    .border(2.dp, Color(0xFF3D7A5C))
                    .onGloballyPositioned { element = it }
            )
        }
    }

    /** The page as `PdfWorkspaceContent` laid it out before R6c, verbatim. */
    @Composable
    private fun ReferenceBeforeR6c(pageLayout: PdfWorkspacePageLayout) {
        val probe = Modifier.onGloballyPositioned { reference = it }
        when (pageLayout) {
            PdfWorkspacePageLayout.Horizontal -> HorizontalPager(
                state = rememberPagerState { 1 },
                modifier = Modifier.fillMaxSize(),
                pageSpacing = PdfWorkspaceMetrics.pageSpacing
            ) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(PdfWorkspaceMetrics.pageContentPadding),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.fillMaxHeight().aspectRatio(DefaultPdfPageAspectRatio).then(probe))
                }
            }

            PdfWorkspacePageLayout.Vertical -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(PdfWorkspaceMetrics.pageContentPadding)
            ) {
                item { Box(Modifier.fillMaxWidth().aspectRatio(DefaultPdfPageAspectRatio).then(probe)) }
            }
        }
    }

    private fun doubleTapThePaper() {
        val container = composeRule.onNodeWithTag(ContainerTag).fetchSemanticsNode().boundsInRoot
        val target = composeRule.runOnIdle { checkNotNull(paper).boundsInRoot().center - container.topLeft }
        composeRule.onNodeWithTag(ContainerTag).performTouchInput { doubleClick(target) }
        composeRule.waitForIdle()
    }

    private fun saveScreenshot(name: String) {
        val image = composeRule.onNodeWithTag(ContainerTag).captureToImage().asAndroidBitmap()
        val file = File(composeRule.activity.getExternalFilesDir(null), "$name.png")
        file.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Log.i(LogTag, "screenshot ${file.absolutePath}")
    }

    /** Lines and blocks on white, so a screenshot shows how the paper is drawn; no document. */
    private fun syntheticPage(): Bitmap {
        val bitmap = Bitmap.createBitmap(PageWidthPx, PageHeightPx, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.WHITE)
        val canvas = Canvas(bitmap)
        val ink = Paint().apply { color = android.graphics.Color.rgb(0x60, 0x60, 0x70) }
        for (line in 0 until 30) {
            val top = 80f + line * 25f
            canvas.drawRect(60f, top, PageWidthPx - 60f - (line % 4) * 70f, top + 8f, ink)
        }
        return bitmap
    }

    private fun LayoutCoordinates.drawnInRoot(): Rect =
        Rect(localToRoot(Offset.Zero), localToRoot(Offset(size.width.toFloat(), size.height.toFloat())))

    private fun assertRect(label: String, expected: Rect, actual: Rect) {
        assertEquals("$label left", expected.left, actual.left, Exact)
        assertEquals("$label top", expected.top, actual.top, Exact)
        assertEquals("$label right", expected.right, actual.right, Exact)
        assertEquals("$label bottom", expected.bottom, actual.bottom, Exact)
    }

    private companion object {
        const val LogTag = "R6c"
        const val ContainerTag = "page-window-container"
        const val PageWidthPx = 600
        const val PageHeightPx = 848
        const val Pixel = 1f
        const val Exact = 0.01f
        val GridColor = Color(0x33000000)
        val ElementRect = Rect(0.35f, 0.48f, 0.65f, 0.52f)

        // In pixels, so the rounding cases are the device's own: A065's tray at rest and with
        // the keyboard, a room too wide for the page, one too narrow, and odd sizes either way.
        val RestingRoom = IntSize(968, 1361)
        val KeyboardRoom = IntSize(968, 814)
        // The fit-height widths of those rooms, rounded up to the cache's 100 px buckets.
        const val RestingRenderWidth = 1000
        const val KeyboardRenderWidth = 600
        val HorizontalRooms = listOf(
            RestingRoom,
            KeyboardRoom,
            IntSize(1040, 1470),
            IntSize(777, 1093),
            IntSize(640, 905),
            IntSize(1040, 700),
            IntSize(500, 1200),
            IntSize(1000, 1415),
            IntSize(1001, 1414)
        )
        val VerticalRooms = listOf(IntSize(968, 1500), IntSize(777, 1800), IntSize(641, 900))
    }
}

/** A box at [fractions] of its parent's size. */
private fun Modifier.fractionalRect(fractions: Rect): Modifier = layout { measurable, constraints ->
    val width = (constraints.maxWidth * fractions.width).toInt()
    val height = (constraints.maxHeight * fractions.height).toInt()
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width, minHeight = height, maxHeight = height))
    layout(constraints.maxWidth, constraints.maxHeight) {
        placeable.place((constraints.maxWidth * fractions.left).toInt(), (constraints.maxHeight * fractions.top).toInt())
    }
}
