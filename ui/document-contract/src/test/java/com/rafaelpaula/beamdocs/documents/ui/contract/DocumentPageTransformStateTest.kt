package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The page zoom as it behaves today, pinned before R6 adds the keyboard compensation: the
 * scale is a multiplier over the fitted page, the offset never lets the page leave its
 * viewport, and a smaller viewport keeps the scale (which is why the page shrinks under the
 * keyboard).
 */
class DocumentPageTransformStateTest {

    private val viewport = IntSize(1000, 1400)
    private val centre = Offset(500f, 700f)

    @Test
    fun aNewPageIsFittedAndNotZoomed() {
        val state = DocumentPageTransformState()

        assertEquals(1f, state.scale)
        assertEquals(Offset.Zero, state.offset)
        assertFalse(state.isZoomed)
    }

    @Test
    fun aPinchAboutTheCentreZoomsWithoutMovingThePage() {
        val state = DocumentPageTransformState()

        state.transform(centroid = centre, pan = Offset.Zero, zoom = 2f, viewportSize = viewport)

        assertEquals(2f, state.scale)
        assertEquals(Offset.Zero, state.offset)
        assertTrue(state.isZoomed)
    }

    @Test
    fun aPinchKeepsThePointUnderItsCentroidInPlace() {
        val state = DocumentPageTransformState()

        state.transform(centroid = Offset(750f, 700f), pan = Offset.Zero, zoom = 2f, viewportSize = viewport)

        assertOffset(Offset(-250f, 0f), state.offset)
    }

    @Test
    fun theZoomStopsAtFourTimes() {
        val state = DocumentPageTransformState()

        state.transform(centroid = centre, pan = Offset.Zero, zoom = 10f, viewportSize = viewport)

        assertEquals(DocumentPageZoomDefaults.MaxScale, state.scale)
    }

    @Test
    fun pinchingBelowOneTimesFitsThePageAgain() {
        val state = DocumentPageTransformState()
        state.transform(centroid = Offset(750f, 700f), pan = Offset.Zero, zoom = 2f, viewportSize = viewport)

        state.transform(centroid = centre, pan = Offset.Zero, zoom = 0.3f, viewportSize = viewport)

        assertEquals(1f, state.scale)
        assertEquals(Offset.Zero, state.offset)
    }

    @Test
    fun aFittedPageDoesNotPan() {
        val state = DocumentPageTransformState()

        state.pan(Offset(100f, 100f), viewport)

        assertEquals(Offset.Zero, state.offset)
    }

    @Test
    fun aZoomedPageStopsAtItsEdges() {
        val state = DocumentPageTransformState()
        state.transform(centroid = centre, pan = Offset.Zero, zoom = 2f, viewportSize = viewport)

        state.pan(Offset(800f, -900f), viewport)

        assertOffset(Offset(500f, -700f), state.offset)
    }

    @Test
    fun aDoubleTapZoomsTowardsTheTapAndASecondOneFitsAgain() {
        val state = DocumentPageTransformState()

        state.toggleZoom(Offset(250f, 350f), viewport)
        assertEquals(DocumentPageZoomDefaults.DoubleTapScale, state.scale)
        assertOffset(Offset(250f, 350f), state.offset)

        state.toggleZoom(Offset(250f, 350f), viewport)
        assertEquals(1f, state.scale)
        assertEquals(Offset.Zero, state.offset)
    }

    @Test
    fun aSmallerViewportKeepsTheScaleAndPullsThePageBackInside() {
        val state = DocumentPageTransformState()
        state.transform(centroid = centre, pan = Offset.Zero, zoom = 2f, viewportSize = viewport)
        state.pan(Offset(500f, 0f), viewport)

        // What ZoomableDocumentTransformBox does when its size changes (the keyboard).
        state.pan(Offset.Zero, IntSize(600, 840))

        assertEquals(2f, state.scale)
        assertOffset(Offset(300f, 0f), state.offset)
    }

    @Test
    fun theBoundsFollowTheFittedContentWhenItsAspectRatioIsKnown() {
        val state = DocumentPageTransformState()
        val square = IntSize(1000, 1000)
        state.transform(centroid = Offset(500f, 500f), pan = Offset.Zero, zoom = 2f, viewportSize = square, contentAspectRatio = 0.5f)

        state.pan(Offset(900f, 900f), square, contentAspectRatio = 0.5f)

        // Fitted 500 x 1000: at 2x it is exactly as wide as the viewport and 1000 px taller.
        assertOffset(Offset(0f, 500f), state.offset)
    }

    @Test
    fun rotatingAFittedPageTurnsItAQuarterAtATimeAndKeepsItCentred() {
        val state = DocumentPageTransformState()

        val turns = (1..4).map {
            state.rotateClockwise()
            state.rotationDegrees
        }

        assertEquals(listOf(90, 180, 270, 0), turns)
        assertEquals(Offset.Zero, state.offset)
    }

    @Test
    fun resetZoomFitsThePage() {
        val state = DocumentPageTransformState()
        state.transform(centroid = Offset(750f, 700f), pan = Offset.Zero, zoom = 3f, viewportSize = viewport)

        state.resetZoom()

        assertEquals(1f, state.scale)
        assertEquals(Offset.Zero, state.offset)
    }

    private fun assertOffset(expected: Offset, actual: Offset) {
        assertEquals("x", expected.x, actual.x, Tolerance)
        assertEquals("y", expected.y, actual.y, Tolerance)
    }

    private companion object {
        const val Tolerance = 0.01f
    }
}
