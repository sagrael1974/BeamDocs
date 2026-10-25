package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fill and Sign R6c: the window a page is seen through and the paper in it. Without
 * compensation they are one rect, as `aspectRatio` laid the page out before; while the keyboard
 * is open the window keeps the tray's width and the paper is fitted into it.
 *
 * The keyboard geometry is A065's: a 952 px wide tray, 1346 px of page at rest and 798 px with
 * the keyboard, where R6b's window was the 564 px wide paper.
 */
class DocumentPageWindowTest {

    @Test
    fun aPageTakesTheFullHeightWhenItsWidthFits() {
        assertEquals(IntSize(564, 798), fittedPageSize(952, 798, A4))
        assertEquals(IntSize(952, 1346), fittedPageSize(952, 1346, A4))
    }

    @Test
    fun aPageTooWideForTheHeightTakesTheFullWidth() {
        assertEquals(IntSize(500, 707), fittedPageSize(500, 1200, A4))
    }

    @Test
    fun anUnboundedHeightTakesTheFullWidth() {
        assertEquals(IntSize(968, 1369), fittedPageSize(968, Constraints.Infinity, A4))
    }

    /** What lets the paper be the window, pixel for pixel, whenever the window is the paper. */
    @Test
    fun aPageFittedIntoAFittedWindowIsThatWindow() {
        for (width in 100..1400 step 7) {
            for (height in 100..2200 step 11) {
                val window = fittedPageSize(width, height, A4)
                assertEquals("$width x $height", window, fittedPageSize(window.width, window.height, A4))
            }
            val listWindow = fittedPageSize(width, Constraints.Infinity, A4)
            assertEquals("$width x unbounded", listWindow, fittedPageSize(listWindow.width, listWindow.height, A4))
        }
    }

    /** So a host's page keeps the zoom bounds it had without a ratio: the paper is the box. */
    @Test
    fun withoutCompensationTheZoomBoundsAreTheWindowsOwn() {
        for (width in 100..1400 step 13) {
            val window = fittedPageSize(width, width * 2, A4)
            val far = Offset(5_000f, 5_000f)
            for (scale in listOf(1.5f, 2f, 4f)) {
                assertEquals(
                    "$window at $scale",
                    far.coerceToBounds(window, scale, contentAspectRatio = null),
                    far.coerceToBounds(window, scale, A4)
                )
            }
        }
    }

    @Test
    fun withTheKeyboardThePaperIsDrawnAsWideAsTheTray() {
        val state = placedAtRest(zoom = 1f)

        state.place(keyboard, keyboardAt, compensate = true, focus = element)

        assertEquals(TrayWidth / 564f, state.layoutCompensation, 0.001f)
        val page = state.drawn(WholePage, keyboard, keyboardAt)
        assertEquals("left", keyboardAt.x, page.left, Pixel)
        assertEquals("right", keyboardAt.x + TrayWidth, page.right, Pixel)
    }

    /** The case R6c is for: in R6b's 564 px window this element at 2x showed only in part. */
    @Test
    fun atTwoTimesAThirtyPercentElementShowsWholeAboveTheKeyboard() {
        val state = placedAtRest(zoom = 2f)
        val before = state.drawn(element, resting, restingAt)

        state.place(keyboard, keyboardAt, compensate = true, focus = element)

        val after = state.drawn(element, keyboard, keyboardAt)
        assertEquals(before.width, after.width, before.width * WidthTolerance)
        assertTrue("left: $after", after.left >= keyboardAt.x + Margin - Pixel)
        assertTrue("right: $after", after.right <= keyboardAt.x + TrayWidth - Margin + Pixel)
        assertTrue("top: $after", after.top >= keyboardAt.y + Margin - Pixel)
        assertTrue("bottom: $after", after.bottom <= keyboardAt.y + keyboard.height - Margin + Pixel)
    }

    @Test
    fun afterTheKeyboardThePaperIsTheWindowAgain() {
        val state = placedAtRest(zoom = 1f)
        state.place(keyboard, keyboardAt, compensate = true, focus = element)

        state.place(resting, restingAt, compensate = false, focus = null)

        assertEquals(1f, state.layoutCompensation)
        assertEquals(Offset.Zero, state.offset)
    }

    private val resting = IntSize(TrayWidth.toInt(), 1346)
    private val restingAt = Offset(64f, 400f)
    private val keyboard = IntSize(TrayWidth.toInt(), 798)
    private val keyboardAt = Offset(64f, 305f)
    private val element = Rect(0.35f, 0.48f, 0.65f, 0.52f)

    private fun placedAtRest(zoom: Float): DocumentPageTransformState {
        val state = DocumentPageTransformState()
        state.place(resting, restingAt, compensate = false, focus = null)
        if (zoom > 1f) {
            state.transform(
                centroid = Offset(resting.width / 2f, resting.height / 2f),
                pan = Offset.Zero,
                zoom = zoom,
                viewportSize = resting,
                contentAspectRatio = A4
            )
        }
        return state
    }

    private fun DocumentPageTransformState.place(size: IntSize, at: Offset, compensate: Boolean, focus: Rect?) =
        onViewportPlaced(size, at, compensate, focus, contentAspectRatio = A4, margin = Margin)

    private fun DocumentPageTransformState.drawn(bounds: Rect, size: IntSize, at: Offset): Rect =
        pageRectOnScreen(bounds, size, A4, effectiveScale, offset).translate(at)

    private companion object {
        const val A4 = 0.707f
        const val TrayWidth = 952f
        const val Margin = 44f
        const val WidthTolerance = 0.01f
        const val Pixel = 0.5f
        val WholePage = Rect(0f, 0f, 1f, 1f)
    }
}
