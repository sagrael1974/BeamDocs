package com.rafaelpaula.beamdocs.core.ui.launch

import android.content.ActivityNotFoundException
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The one place that decides which launch failure means "no app can handle this": only
 * [ActivityNotFoundException]. Runs on a device because that exception is a stub on the JVM.
 */
@RunWith(AndroidJUnit4::class)
class LaunchOrNoHandlerInstrumentedTest {

    private val calls = mutableListOf<String>()

    @Test
    fun noHandlerIsReportedOnceAndNothingIsThrown() {
        val launched = launchOrNoHandler(
            launch = {
                calls += "launch"
                throw ActivityNotFoundException("synthetic: no handler")
            },
            onNoHandler = { calls += "onNoHandler" }
        )

        assertFalse(launched)
        assertEquals(listOf("launch", "onNoHandler"), calls)
    }

    @Test
    fun otherLaunchFailurePropagatesTheSameInstance() {
        val failure = IllegalStateException("synthetic launch failure")

        try {
            launchOrNoHandler(
                launch = { throw failure },
                onNoHandler = { calls += "onNoHandler" }
            )
            fail("The launch failure must propagate")
        } catch (thrown: IllegalStateException) {
            assertSame(failure, thrown)
        }

        assertTrue(calls.isEmpty())
    }

    @Test
    fun launchThatReturnsReportsNoHandlerNever() {
        val launched = launchOrNoHandler(
            launch = { calls += "launch" },
            onNoHandler = { calls += "onNoHandler" }
        )

        assertTrue(launched)
        assertEquals(listOf("launch"), calls)
    }
}
