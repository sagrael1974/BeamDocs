package com.rafaelpaula.beamdocs.signatures.domain.render

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class StrokeWidthPolicyTest {

    @Test
    fun `width decreases as velocity increases`() {
        val slow = StrokeWidthPolicy.widthFraction(velocity = 0.0002f, pressure = 1f)
        val fast = StrokeWidthPolicy.widthFraction(velocity = 0.02f, pressure = 1f)
        assertTrue("slow=$slow should exceed fast=$fast", slow > fast)
    }

    @Test
    fun `width increases with pressure`() {
        val light = StrokeWidthPolicy.widthFraction(velocity = 0.001f, pressure = 0.1f)
        val heavy = StrokeWidthPolicy.widthFraction(velocity = 0.001f, pressure = 1f)
        assertTrue("light=$light should be below heavy=$heavy", light < heavy)
    }

    @Test
    fun `stays within the configured fraction bounds`() {
        val velocities = listOf(0f, 0.0005f, 0.001f, 0.01f, 0.1f, 10f)
        val pressures = listOf(-1f, 0f, 0.5f, 1f, 5f)
        for (v in velocities) {
            for (p in pressures) {
                val w = StrokeWidthPolicy.widthFraction(v, p)
                assertTrue(
                    "w=$w out of bounds for v=$v p=$p",
                    w >= StrokeWidthPolicy.MIN_FRACTION - 1e-4f && w <= StrokeWidthPolicy.MAX_FRACTION + 1e-4f
                )
            }
        }
    }

    @Test
    fun `is continuous in velocity`() {
        // Neighboring velocities must not jump — segments would show a visible step.
        var prev = StrokeWidthPolicy.widthFraction(0f, 1f)
        var v = 0.0001f
        while (v < 0.02f) {
            val cur = StrokeWidthPolicy.widthFraction(v, 1f)
            assertTrue("jump from $prev to $cur at v=$v", abs(cur - prev) < 0.06f)
            prev = cur
            v += 0.0001f
        }
    }

    @Test
    fun `still velocity gives the widest, full-pressure line`() {
        assertEquals(
            StrokeWidthPolicy.MAX_FRACTION,
            StrokeWidthPolicy.widthFraction(velocity = 0f, pressure = 1f),
            1e-4f
        )
    }
}
