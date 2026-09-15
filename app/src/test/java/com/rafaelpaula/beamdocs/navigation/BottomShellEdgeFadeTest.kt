package com.rafaelpaula.beamdocs.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BottomShellEdgeFadeTest {

    @Test
    fun fadeRunsFromAboveTheShellTopToInsideTheShell() {
        val band = bottomShellEdgeFadeBand(
            containerHeight = 2400f,
            bottomShellHeight = 400f,
            fadeAbove = 60f,
            fadeInto = 50f
        )

        assertEquals(BottomShellEdgeFadeBand(startY = 1940f, endY = 2050f), band)
    }

    @Test
    fun noMeasuredShellDrawsNoFade() {
        assertNull(
            bottomShellEdgeFadeBand(
                containerHeight = 2400f,
                bottomShellHeight = 0f,
                fadeAbove = 60f,
                fadeInto = 60f
            )
        )
    }

    @Test
    fun unmeasuredDestinationDrawsNoFade() {
        assertNull(
            bottomShellEdgeFadeBand(
                containerHeight = 0f,
                bottomShellHeight = 400f,
                fadeAbove = 60f,
                fadeInto = 60f
            )
        )
    }

    @Test
    fun bandStaysInsideTheDestination() {
        val band = bottomShellEdgeFadeBand(
            containerHeight = 300f,
            bottomShellHeight = 280f,
            fadeAbove = 60f,
            fadeInto = 400f
        )

        assertEquals(BottomShellEdgeFadeBand(startY = 0f, endY = 300f), band)
    }
}
