package com.rafaelpaula.beamdocs.pdf.ui.viewer

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The PostScan board's frame as it is drawn (postscan-b P3, P3-AC1 / F08): the tray is measured at
 * the height the inset rule gives, the page lies far enough inside the 36 dp container that the arc
 * never reaches it, all four corners of the bitmap are on screen, and the render request asks for
 * the width of the inset page rather than of the container.
 *
 * The page bitmap carries one colour marker per corner, so a corner the arc clipped or the layout
 * pushed out of the tray is missing from the capture. Portrait and landscape bitmaps go through
 * the same portrait page window (`ContentScale.Fit`), under a tight and a roomy budget.
 */
@RunWith(AndroidJUnit4::class)
class PdfWorkspacePostScanFrameInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun aPortraitPageUnderARoomyBudget() = assertFrame(portrait = true, budgetHeight = RoomyHeight)

    @Test
    fun aPortraitPageUnderATightBudget() = assertFrame(portrait = true, budgetHeight = TightHeight)

    @Test
    fun aLandscapePageUnderARoomyBudget() = assertFrame(portrait = false, budgetHeight = RoomyHeight)

    @Test
    fun aLandscapePageUnderATightBudget() = assertFrame(portrait = false, budgetHeight = TightHeight)

    private fun assertFrame(portrait: Boolean, budgetHeight: Dp) {
        val appearance = PdfWorkspaceAppearance.PostScanBoard
        val requestedWidths = mutableListOf<Int>()
        var trayColor = 0
        composeRule.setContent {
            trayColor = BeamColors.current.surfaceLow.toArgb()
            Box(modifier = Modifier.size(BudgetWidth, budgetHeight)) {
                PdfWorkspaceTrayBox(
                    pageLayout = PdfWorkspacePageLayout.Horizontal,
                    modifier = Modifier.fillMaxSize(),
                    appearance = appearance
                ) {
                    PdfWorkspaceContent(
                        uiState = PdfViewerUiState(
                            pageCount = 1,
                            visiblePage = 0,
                            slots = mapOf(0 to PdfViewerPageSlot.Ready(markedPage(portrait)))
                        ),
                        callbacks = PdfWorkspaceCallbacks(onVisiblePageChanged = { _, width -> requestedWidths += width }),
                        modifier = Modifier.fillMaxSize().testTag(TrayTag),
                        // The counter is faded out: this test is about the frame and the page, and the
                        // counter's place and look are asserted on their own (P3-AC2).
                        config = PdfWorkspaceConfig(
                            pageLayout = PdfWorkspacePageLayout.Horizontal,
                            chromeAlpha = 0f,
                            appearance = appearance
                        )
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // The tray is the height the rule computes for the board's insets.
        val bounds = composeRule.onNodeWithTag(TrayTag).getUnclippedBoundsInRoot()
        val expectedHeight = pdfWorkspaceTrayHeight(BudgetWidth, budgetHeight, PdfWorkspacePageLayout.Horizontal, appearance)
        assertEquals(expectedHeight.value, bounds.height.value, 1f)
        assertEquals(BudgetWidth.value, bounds.width.value, 1f)

        val image = composeRule.onNodeWithTag(TrayTag).captureToImage().asAndroidBitmap()
        val density = composeRule.density

        // The render request asks for the inset page, not the container.
        val padding = appearance.pagePaddingPx(density)
        assertEquals(
            "render requests $requestedWidths for a ${image.width} x ${image.height} px tray",
            pdfWorkspaceTargetWidthPx(PdfWorkspacePageLayout.Horizontal, image.width, image.height, padding),
            requestedWidths.lastOrNull()
        )

        // The container: surfaceLow along its top edge, and its corner rounded away.
        assertColor("tray top edge", trayColor, image.getPixel(image.width / 2, 1))
        assertNotEquals("the 36 dp corner is not rounded", trayColor, image.getPixel(0, 0))

        val radiusPx = with(density) { appearance.trayCornerRadius.toPx() }
        Corner.entries.forEach { corner ->
            val marker = markerBounds(image, corner.color)
            assertTrue("$corner marker missing (portrait=$portrait, budget=$budgetHeight)", marker != null)
            val (left, top, right, bottom, filled) = checkNotNull(marker)
            val area = (right - left + 1) * (bottom - top + 1)
            assertTrue("$corner marker cut: $filled of $area px", filled >= area * MinMarkerFill)
            val width = right - left + 1
            val height = bottom - top + 1
            assertTrue("$corner marker not square: $width x $height", abs(width - height) <= maxOf(2, width / 8))
            // The page's outer corner lies inside the container's rounded rect: the arc passes outside it.
            val x = if (corner.right) image.width - 1 - right else left
            val y = if (corner.bottom) image.height - 1 - bottom else top
            assertTrue("$corner of the page sits inside the arc at ($x, $y) px, r = $radiusPx", outsideArc(x, y, radiusPx))
        }
    }

    /** Whether a point [x], [y] px in from a corner lies inside the rounded rect of [radius]. */
    private fun outsideArc(x: Int, y: Int, radius: Float): Boolean {
        if (x >= radius || y >= radius) return true
        val dx = radius - x
        val dy = radius - y
        return dx * dx + dy * dy <= radius * radius
    }

    private data class MarkerBounds(val left: Int, val top: Int, val right: Int, val bottom: Int, val filled: Int)

    private fun markerBounds(image: Bitmap, color: Int): MarkerBounds? {
        var left = Int.MAX_VALUE
        var top = Int.MAX_VALUE
        var right = -1
        var bottom = -1
        var filled = 0
        val pixels = IntArray(image.width * image.height)
        image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
        pixels.forEachIndexed { index, pixel ->
            if (close(pixel, color)) {
                val x = index % image.width
                val y = index / image.width
                left = minOf(left, x)
                top = minOf(top, y)
                right = maxOf(right, x)
                bottom = maxOf(bottom, y)
                filled++
            }
        }
        return if (filled == 0) null else MarkerBounds(left, top, right, bottom, filled)
    }

    private fun assertColor(what: String, expected: Int, actual: Int) =
        assertTrue("$what: expected #${Integer.toHexString(expected)}, was #${Integer.toHexString(actual)}", close(actual, expected))

    private fun close(a: Int, b: Int): Boolean =
        abs(AndroidColor.red(a) - AndroidColor.red(b)) +
            abs(AndroidColor.green(a) - AndroidColor.green(b)) +
            abs(AndroidColor.blue(a) - AndroidColor.blue(b)) <= ColorTolerance

    /** White paper with a solid square marker in each corner, as long as a tenth of the short side. */
    private fun markedPage(portrait: Boolean): Bitmap {
        val width = if (portrait) PageShortPx else PageLongPx
        val height = if (portrait) PageLongPx else PageShortPx
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(AndroidColor.WHITE)
        val side = (PageShortPx * MarkerFraction).roundToInt().toFloat()
        val paint = Paint()
        Corner.entries.forEach { corner ->
            paint.color = corner.color
            val left = if (corner.right) width - side else 0f
            val top = if (corner.bottom) height - side else 0f
            canvas.drawRect(left, top, left + side, top + side, paint)
        }
        return bitmap
    }

    private enum class Corner(val color: Int, val right: Boolean, val bottom: Boolean) {
        TopLeft(AndroidColor.rgb(230, 0, 0), right = false, bottom = false),
        TopRight(AndroidColor.rgb(0, 170, 0), right = true, bottom = false),
        BottomLeft(AndroidColor.rgb(0, 0, 230), right = false, bottom = true),
        BottomRight(AndroidColor.rgb(230, 0, 230), right = true, bottom = true)
    }

    private companion object {
        const val TrayTag = "pdf-workspace-postscan-tray"
        val BudgetWidth = 380.dp
        val RoomyHeight = 900.dp
        val TightHeight = 260.dp
        const val PageShortPx = 707
        const val PageLongPx = 1000
        const val MarkerFraction = 0.1f
        const val MinMarkerFill = 0.8f
        const val ColorTolerance = 60
    }
}
