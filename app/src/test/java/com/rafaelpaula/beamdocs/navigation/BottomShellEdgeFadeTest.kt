package com.rafaelpaula.beamdocs.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BottomShellEdgeFadeTest {

    @Test
    fun measuredShellBoundsSeparateTheShellAreaFromTheFadeEdges() {
        assertEquals(
            BottomShellBounds(topY = 2000f, bottomY = 2400f),
            bottomShellBounds(containerHeight = 2400f, bottomShellHeight = 400f)
        )
    }

    @Test
    fun fadeRunsFromAboveTheShellTopToInsideTheShell() {
        val band = bottomShellEdgeFadeBand(
            shellBounds = BottomShellBounds(topY = 2000f, bottomY = 2400f),
            fadeAbove = 60f,
            fadeInto = 50f
        )

        assertEquals(BottomShellEdgeFadeBand(startY = 1940f, endY = 2050f), band)
    }

    @Test
    fun noMeasuredShellDrawsNoFade() {
        assertNull(
            bottomShellBounds(
                containerHeight = 2400f,
                bottomShellHeight = 0f
            )
        )
    }

    @Test
    fun unmeasuredDestinationDrawsNoFade() {
        assertNull(
            bottomShellBounds(
                containerHeight = 0f,
                bottomShellHeight = 400f
            )
        )
    }

    @Test
    fun bandStaysInsideTheDestination() {
        val band = bottomShellEdgeFadeBand(
            shellBounds = BottomShellBounds(topY = 20f, bottomY = 300f),
            fadeAbove = 60f,
            fadeInto = 400f
        )

        assertEquals(BottomShellEdgeFadeBand(startY = 0f, endY = 300f), band)
    }
}
