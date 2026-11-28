package com.rafaelpaula.beamdocs.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** The App Lock trusted-external marker rule: armed once after a confirmed start, never on failure. */
class TrustedExternalLaunchTest {

    private val calls = mutableListOf<String>()

    @Test
    fun startThatSucceededArmsTheMarkerOnceAfterTheStart() {
        val started = startTrustedExternal(
            start = { calls += "start"; true },
            onStarted = { calls += "marker" }
        )

        assertTrue(started)
        assertEquals(listOf("start", "marker"), calls)
    }

    @Test
    fun startThatReportedNothingStartedArmsNothing() {
        val started = startTrustedExternal(
            start = { calls += "start"; false },
            onStarted = { calls += "marker" }
        )

        assertFalse(started)
        assertEquals(listOf("start"), calls)
    }

    @Test
    fun startThatThrowsPropagatesTheSameInstanceAndArmsNothing() {
        val failure = IllegalStateException("synthetic start failure")

        try {
            startTrustedExternal(
                start = { calls += "start"; throw failure },
                onStarted = { calls += "marker" }
            )
            fail("The start failure must propagate")
        } catch (thrown: IllegalStateException) {
            assertSame(failure, thrown)
        }

        assertEquals(listOf("start"), calls)
    }
}
