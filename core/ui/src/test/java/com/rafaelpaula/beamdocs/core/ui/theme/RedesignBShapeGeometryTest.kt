package com.rafaelpaula.beamdocs.core.ui.theme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Holds the Redesign B shapes equal to the design canvas (AC2, AC3). The sunny test runs on the
 * production `RedesignBSunnyShape.outlinePoints` (the `Outline.Generic` wrapper needs
 * `android.graphics.Path`, which `:core:ui` cannot run on the JVM; its first render is the F4 token
 * sheet); the squircle test runs the production shape's `createOutline`.
 */
class RedesignBShapeGeometryTest {

    private fun points(width: Float, height: Float = width) = RedesignBSunnyShape.outlinePoints(Size(width, height))

    @Test
    fun sunnyHas360PointsStartsAtTheTopAndRunsClockwise() {
        val p = points(100f)
        assertEquals(360, p.size)
        assertEquals(50f, p[0].x, 1e-3f)
        assertEquals(0f, p[0].y, 1e-3f)
        assertTrue("second point must be right of the first (clockwise): ${p[1]}", p[1].x > 50f)
    }

    @Test
    fun sunnyHasTwelveArmsOnTheRadiusAndTwelveValleysAtNinetyPercent() {
        val p = points(100f)
        val tolerance = 0.001f * 50f
        for (k in 0 until 12) {
            assertEquals("arm $k", 50f, radius(p[k * 30]), tolerance)
            assertEquals("valley $k", 45f, radius(p[k * 30 + 15]), tolerance)
        }
        p.forEachIndexed { i, point ->
            val r = radius(point)
            assertTrue("point $i outside 0.9R..R: $r", r in 45f - tolerance..50f + tolerance)
        }
    }

    @Test
    fun everyCanvasPointLiesOnTheGeneratedPolyline() {
        val p = points(100f)
        CANVAS_POINTS.forEachIndexed { i, (x, y) ->
            val distance = p.indices.minOf { segmentDistance(x, y, p[it], p[(it + 1) % p.size]) }
            assertTrue("canvas point $i ($x, $y) is $distance from the polyline", distance <= 0.15f)
        }
    }

    @Test
    fun polylineStaysWithinFiveHundredthsOfAPixelOfTheCurveAt3xScale() {
        val side = 288f
        val r = side / 2.0
        val p = points(side)
        var worst = 0.0
        for (i in p.indices) {
            val a = p[i]
            val b = p[(i + 1) % p.size]
            val mx = (a.x + b.x) / 2.0 - r
            val my = (a.y + b.y) / 2.0 - r
            val theta = atan2(mx, -my)
            val curve = r * (0.95 + 0.05 * cos(12 * theta))
            worst = max(worst, abs(hypot(mx, my) - curve))
        }
        assertTrue("largest midpoint deviation $worst px", worst <= 0.05)
    }

    @Test
    fun sunnyFillsTheCentredSquareOfTheShorterSide() {
        assertBounds(points(100f), 0f, 100f, 0f, 100f)
        assertBounds(points(120f, 80f), 20f, 100f, 0f, 80f)
        assertBounds(points(80f, 120f), 0f, 80f, 20f, 100f)
    }

    @Test
    fun anEmptyFieldGivesAnEmptyOutline() {
        assertTrue(points(0f, 100f).isEmpty())
        assertTrue(points(100f, 0f).isEmpty())
    }

    @Test
    fun squircleCornersAreTwentyNinePercentOfTheSide() {
        listOf(24f, 40f, 48f, 56f).forEach { side ->
            val outline = RedesignBFolderIconShape.createOutline(Size(side, side), LayoutDirection.Ltr, Density(1f))
            assertTrue("side $side: $outline", outline is Outline.Rounded)
            val r = (outline as Outline.Rounded).roundRect
            listOf(r.topLeftCornerRadius, r.topRightCornerRadius, r.bottomLeftCornerRadius, r.bottomRightCornerRadius).forEach {
                assertEquals("side $side", 0.29f * side, it.x, 1e-3f)
                assertEquals("side $side", 0.29f * side, it.y, 1e-3f)
            }
        }
    }

    /** Extremes of [p] and its centre derived from them, so a shifted shape fails both. */
    private fun assertBounds(p: List<Offset>, minX: Float, maxX: Float, minY: Float, maxY: Float) {
        assertEquals(minX, p.minOf { it.x }, 1e-3f)
        assertEquals(maxX, p.maxOf { it.x }, 1e-3f)
        assertEquals(minY, p.minOf { it.y }, 1e-3f)
        assertEquals(maxY, p.maxOf { it.y }, 1e-3f)
    }

    private fun radius(point: Offset) = hypot(point.x - 50f, point.y - 50f)

    private fun segmentDistance(x: Float, y: Float, a: Offset, b: Offset): Float {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val lengthSquared = dx * dx + dy * dy
        val t = if (lengthSquared == 0f) 0f else min(1f, max(0f, ((x - a.x) * dx + (y - a.y) * dy) / lengthSquared))
        return hypot(x - (a.x + t * dx), y - (a.y + t * dy))
    }

    private companion object {
        /** Sunny (12) path of the design canvas "BeamDocs - 3 kierunki", board B System Typografia i ksztalty, viewBox 100. Design geometry only. */
        val CANVAS_POINTS: List<Pair<Float, Float>> = listOf(
            50.0f to 0.0f, 54.2f to 1.4f, 58.0f to 4.5f, 61.6f to 6.5f, 65.8f to 6.5f, 70.6f to 5.8f,
            75.0f to 6.7f, 78.0f to 10.1f, 79.7f to 14.6f, 81.8f to 18.2f, 85.4f to 20.3f, 89.9f to 22.0f,
            93.3f to 25.0f, 94.2f to 29.4f, 93.5f to 34.2f, 93.5f to 38.4f, 95.5f to 42.0f, 98.6f to 45.8f,
            100.0f to 50.0f, 98.6f to 54.2f, 95.5f to 58.0f, 93.5f to 61.6f, 93.5f to 65.8f, 94.2f to 70.6f,
            93.3f to 75.0f, 89.9f to 78.0f, 85.4f to 79.7f, 81.8f to 81.8f, 79.7f to 85.4f, 78.0f to 89.9f,
            75.0f to 93.3f, 70.6f to 94.2f, 65.8f to 93.5f, 61.6f to 93.5f, 58.0f to 95.5f, 54.2f to 98.6f,
            50.0f to 100.0f, 45.8f to 98.6f, 42.0f to 95.5f, 38.4f to 93.5f, 34.2f to 93.5f, 29.4f to 94.2f,
            25.0f to 93.3f, 22.0f to 89.9f, 20.3f to 85.4f, 18.2f to 81.8f, 14.6f to 79.7f, 10.1f to 78.0f,
            6.7f to 75.0f, 5.8f to 70.6f, 6.5f to 65.8f, 6.5f to 61.6f, 4.5f to 58.0f, 1.4f to 54.2f,
            0.0f to 50.0f, 1.4f to 45.8f, 4.5f to 42.0f, 6.5f to 38.4f, 6.5f to 34.2f, 5.8f to 29.4f,
            6.7f to 25.0f, 10.1f to 22.0f, 14.6f to 20.3f, 18.2f to 18.2f, 20.3f to 14.6f, 22.0f to 10.1f,
            25.0f to 6.7f, 29.4f to 5.8f, 34.2f to 6.5f, 38.4f to 6.5f, 42.0f to 4.5f, 45.8f to 1.4f
        )
    }
}
