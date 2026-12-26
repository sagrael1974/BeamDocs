package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fill and Sign R6b: while the keyboard narrows the page's box, the page is drawn larger by as
 * much, so the element being typed keeps its size on screen (O6, within 1%) and its place in
 * the window, moving only as far as it takes to show it above the keyboard.
 *
 * The geometry is A065's in round numbers: the page box shrinks from 1000 x 1400 at (0, 400)
 * to 600 x 840 at (200, 300) when the keyboard opens.
 */
class DocumentPageCompensationTest {

    private val resting = IntSize(1000, 1400)
    private val restingAt = Offset(0f, 400f)
    private val keyboard = IntSize(600, 840)
    private val keyboardAt = Offset(200f, 300f)
    private val middle = Rect(0.45f, 0.40f, 0.60f, 0.44f)

    @Test
    fun theTypedElementKeepsItsWidthOnScreenAtOneTwoAndFourTimes() {
        for (zoom in listOf(1f, 2f, 4f)) {
            val state = placedAtRest(zoom)
            val before = state.drawn(middle, resting, restingAt)

            state.place(keyboard, keyboardAt, compensate = true, focus = middle)

            val after = state.drawn(middle, keyboard, keyboardAt)
            assertEquals("${zoom}x", before.width, after.width, before.width * WidthTolerance)
            assertEquals("${zoom}x scale", zoom, state.scale)
        }
    }

    /**
     * wypelnij-b A: the window keeps the tray's room while typing (R6c). A page that was as wide as the
     * room covers all of it, so the shadow and the corner pills stay at the window's edges; a page that
     * was narrower keeps its own width, and they stay at the paper's.
     */
    @Test
    fun thePaperShownInTheWindowKeepsTheWidthItHadAtRest() {
        val ratio = 0.7071f
        val typing = IntSize(1000, 800)
        mapOf(IntSize(1000, 1500) to 1000f, IntSize(1000, 1100) to 778f).forEach { (rest, width) ->
            val state = DocumentPageTransformState()
            state.onViewportPlaced(rest, restingAt, compensate = false, focus = null, contentAspectRatio = ratio)
            state.onViewportPlaced(typing, restingAt, compensate = true, focus = middle, contentAspectRatio = ratio)

            val paper = state.paperInWindow(typing, ratio)
            assertEquals("$rest width", width, paper.width, 1.5f)
            assertEquals("$rest centred", typing.width / 2f, paper.center.x, 1f)
            assertEquals("$rest height", typing.height.toFloat(), paper.height, Pixel)
        }
    }

    @Test
    fun anElementThatStaysInViewKeepsItsPlaceInTheWindow() {
        val state = placedAtRest(zoom = 2f)
        val before = state.drawn(middle, resting, restingAt)

        state.place(keyboard, keyboardAt, compensate = true, focus = middle)

        assertRect(before, state.drawn(middle, keyboard, keyboardAt))
    }

    @Test
    fun atFourTimesAnElementWiderThanTheWindowMovesOnlyUntilItCoversIt() {
        val state = placedAtRest(zoom = 4f)
        val before = state.drawn(middle, resting, restingAt)

        state.place(keyboard, keyboardAt, compensate = true, focus = middle)

        // 600 px wide at 4x, at 300..900 of a window from 200 to 800: it moves left until it
        // reaches the window's left margin, and not at all upright, where it is in view.
        val after = state.drawn(middle, keyboard, keyboardAt)
        assertEquals(before.width, after.width, before.width * WidthTolerance)
        assertEquals(keyboardAt.x + Margin, after.left, Pixel)
        assertEquals(before.top, after.top, Pixel)
    }

    @Test
    fun anElementTheKeyboardWouldCoverMovesUpOnlyUntilItShowsAboveIt() {
        val nearTheBottom = Rect(0.35f, 0.90f, 0.65f, 0.94f)
        val state = placedAtRest(zoom = 1f)

        state.place(keyboard, keyboardAt, compensate = true, focus = nearTheBottom)

        val window = Rect(keyboardAt, keyboard.toSize())
        val after = state.drawn(nearTheBottom, keyboard, keyboardAt)
        assertEquals(window.bottom - Margin, after.bottom, Pixel)
        assertEquals(300f, after.width, 300f * WidthTolerance)
    }

    @Test
    fun anElementAtThePagesBottomEdgeShowsAsFarAsThePageGoes() {
        val atTheEdge = Rect(0.35f, 0.96f, 0.65f, 1f)
        val state = placedAtRest(zoom = 1f)

        state.place(keyboard, keyboardAt, compensate = true, focus = atTheEdge)

        // The page may not leave its box, so the margin gives way: the edge meets the window's.
        val window = Rect(keyboardAt, keyboard.toSize())
        val after = state.drawn(atTheEdge, keyboard, keyboardAt)
        assertEquals(window.bottom, after.bottom, Pixel)
        assertTrue(after.top >= window.top)
    }

    @Test
    fun everyFrameOfTheKeyboardAnimationKeepsTheWidth() {
        val state = placedAtRest(zoom = 2f)
        val width = state.drawn(middle, resting, restingAt).width

        for (frame in 1..Frames) {
            val t = frame / Frames.toFloat()
            val size = IntSize(lerp(resting.width, keyboard.width, t), lerp(resting.height, keyboard.height, t))
            val at = Offset(lerp(restingAt.x, keyboardAt.x, t), lerp(restingAt.y, keyboardAt.y, t))
            state.place(size, at, compensate = true, focus = middle)

            assertEquals("frame $frame", width, state.drawn(middle, size, at).width, width * WidthTolerance)
        }
    }

    @Test
    fun closingTheKeyboardBringsThePageBackAsItWas() {
        for (zoom in listOf(1f, 2f)) {
            val state = placedAtRest(zoom)
            val before = state.drawn(middle, resting, restingAt)
            val offset = state.offset

            state.place(keyboard, keyboardAt, compensate = true, focus = middle)
            state.place(resting, restingAt, compensate = false, focus = null)

            assertEquals("${zoom}x", 1f, state.layoutCompensation)
            assertEquals("${zoom}x", zoom, state.scale)
            assertOffset(offset, state.offset)
            assertRect(before, state.drawn(middle, resting, restingAt))
        }
    }

    @Test
    fun typingAtTheSameSizeDoesNotMoveThePage() {
        val state = placedAtRest(zoom = 1f)
        state.place(keyboard, keyboardAt, compensate = true, focus = middle)
        val offset = state.offset

        state.place(keyboard, keyboardAt, compensate = true, focus = Rect(0.1f, 0.9f, 0.9f, 0.95f))

        assertOffset(offset, state.offset)
    }

    @Test
    fun aMoveAloneDoesNotMoveThePage() {
        val state = placedAtRest(zoom = 2f)
        val offset = state.offset

        state.place(resting, Offset(-1000f, 400f), compensate = false, focus = null)

        assertOffset(offset, state.offset)
        assertEquals(2f, state.scale)
    }

    @Test
    fun withoutCompensationANarrowerBoxKeepsTheScaleAndPullsThePageBackInsideAsBefore() {
        val state = DocumentPageTransformState()
        state.place(resting, restingAt, compensate = false, focus = null)
        state.transform(centroid = Offset(500f, 700f), pan = Offset.Zero, zoom = 2f, viewportSize = resting)
        state.pan(Offset(500f, 0f), resting)

        state.place(keyboard, keyboardAt, compensate = false, focus = middle)

        assertEquals(1f, state.layoutCompensation)
        assertEquals(2f, state.scale)
        assertOffset(Offset(300f, 0f), state.offset)
    }

    @Test
    fun aCompensatedPagePansAtOneTimesAndHoldsThePager() {
        val state = placedAtRest(zoom = 1f)
        state.place(keyboard, keyboardAt, compensate = true, focus = middle)
        val offset = state.offset

        state.pan(Offset(0f, -50f), keyboard)

        assertTrue(state.canPan)
        assertTrue(!state.isZoomed)
        assertOffset(offset + Offset(0f, -50f), state.offset)
    }

    @Test
    fun pinchingOrResettingBelowOneTimesKeepsTheCompensation() {
        val state = placedAtRest(zoom = 2f)
        state.place(keyboard, keyboardAt, compensate = true, focus = middle)
        val compensation = state.layoutCompensation

        state.transform(centroid = Offset(300f, 420f), pan = Offset.Zero, zoom = 0.3f, viewportSize = keyboard)
        assertEquals(1f, state.scale)
        assertEquals(compensation, state.layoutCompensation)
        assertInside(state)

        state.transform(centroid = Offset(300f, 420f), pan = Offset.Zero, zoom = 3f, viewportSize = keyboard)
        state.resetZoom()
        assertEquals(1f, state.scale)
        assertEquals(compensation, state.layoutCompensation)
        assertInside(state)
    }

    @Test
    fun aWiderBoxNeverDrawsThePageSmaller() {
        val state = placedAtRest(zoom = 1f)

        state.place(IntSize(1400, 1000), Offset.Zero, compensate = true, focus = middle)

        assertEquals(1f, state.layoutCompensation)
    }

    @Test
    fun aRectThatFitsMovesOnlyUntilItIsInsideTheMargin() {
        val box = IntSize(600, 800)

        assertEquals(Offset.Zero, revealShift(Rect(100f, 100f, 200f, 150f), box, Margin))
        assertEquals(Offset(Margin - 10f, 0f), revealShift(Rect(10f, 100f, 110f, 150f), box, Margin))
        assertEquals(Offset(0f, 800f - Margin - 900f), revealShift(Rect(100f, 850f, 200f, 900f), box, Margin))
    }

    @Test
    fun aRectLargerThanTheWindowMovesOnlyUntilItCoversIt() {
        val box = IntSize(600, 800)

        assertEquals(Offset.Zero, revealShift(Rect(0f, 100f, 700f, 150f), box, Margin))
        assertEquals(Offset(Margin - 100f, 0f), revealShift(Rect(100f, 100f, 800f, 150f), box, Margin))
        assertEquals(Offset(600f - Margin - 500f, 0f), revealShift(Rect(-300f, 100f, 500f, 150f), box, Margin))
    }

    private fun placedAtRest(zoom: Float): DocumentPageTransformState {
        val state = DocumentPageTransformState()
        state.place(resting, restingAt, compensate = false, focus = null)
        if (zoom > 1f) {
            state.transform(centroid = Offset(500f, 700f), pan = Offset.Zero, zoom = zoom, viewportSize = resting)
        }
        return state
    }

    private fun DocumentPageTransformState.place(size: IntSize, at: Offset, compensate: Boolean, focus: Rect?) =
        onViewportPlaced(size, at, compensate, focus, contentAspectRatio = null, margin = Margin)

    /** Where [bounds] of the page is in the window, the box being [size] at [at]. */
    private fun DocumentPageTransformState.drawn(bounds: Rect, size: IntSize, at: Offset): Rect =
        pageRectOnScreen(bounds, size, null, effectiveScale, offset).translate(at)

    private fun assertInside(state: DocumentPageTransformState) =
        assertOffset(state.offset.coerceToBounds(keyboard, state.effectiveScale, null), state.offset)

    private fun assertRect(expected: Rect, actual: Rect) {
        assertEquals("left", expected.left, actual.left, Pixel)
        assertEquals("top", expected.top, actual.top, Pixel)
        assertEquals("right", expected.right, actual.right, Pixel)
        assertEquals("bottom", expected.bottom, actual.bottom, Pixel)
    }

    private fun assertOffset(expected: Offset, actual: Offset) {
        assertEquals("x", expected.x, actual.x, Pixel)
        assertEquals("y", expected.y, actual.y, Pixel)
    }

    private fun IntSize.toSize() = androidx.compose.ui.geometry.Size(width.toFloat(), height.toFloat())

    private fun lerp(from: Int, to: Int, t: Float): Int = (from + (to - from) * t).toInt()

    private fun lerp(from: Float, to: Float, t: Float): Float = from + (to - from) * t

    private companion object {
        const val Margin = 40f
        const val WidthTolerance = 0.01f
        const val Pixel = 0.5f
        const val Frames = 15
    }
}
