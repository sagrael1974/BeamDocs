package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The replace-on-retry message of the no-picker starts. A retry must replace the helper's own
 * visible message instead of queueing it, leave other producers' messages on the same host alone,
 * and drop a message that is still pending when the caller leaves composition.
 *
 * The clock is driven by hand so every check happens well before a short snackbar would time out.
 */
@RunWith(AndroidJUnit4::class)
class ReplacingSnackbarMessageInstrumentedTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val hostState = SnackbarHostState()
    private lateinit var hostScope: CoroutineScope
    private lateinit var show: (String) -> Unit
    private var helperPresent by mutableStateOf(true)

    @Before
    fun setUp() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            hostScope = rememberCoroutineScope()
            if (helperPresent) show = rememberReplacingSnackbarMessage(hostState)
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    BeamSnackbarHost(hostState = hostState, modifier = Modifier.align(Alignment.BottomCenter))
                }
            }
        }
        advance()
    }

    @Test
    fun aRetryReplacesTheVisibleMessageAndNothingReplaysAfterwards() {
        helperShows(A)
        assertCurrent(A)

        helperShows(B)

        assertCurrent(B)
        composeRule.onAllNodesWithText(A).assertCountEquals(0)
        dismissCurrent()
        advance(AFTER_SHORT_TIMEOUT_MS)
        assertCurrent(null)
        composeRule.onAllNodesWithText(A).assertCountEquals(0)
        composeRule.onAllNodesWithText(B).assertCountEquals(0)
    }

    @Test
    fun anotherProducersMessageStaysAndOnlyTheLatestHelperMessageFollowsOnce() {
        otherProducerShows(U)

        helperShows(A)
        helperShows(B)

        assertCurrent(U)
        dismissCurrent()
        assertCurrent(B)
        composeRule.onAllNodesWithText(A).assertCountEquals(0)
        dismissCurrent()
        advance(AFTER_SHORT_TIMEOUT_MS)
        assertCurrent(null)
        composeRule.onAllNodesWithText(A).assertCountEquals(0)
    }

    @Test
    fun aPendingMessageIsDroppedWhenTheCallerLeavesComposition() {
        otherProducerShows(U)
        helperShows(A)

        helperPresent = false
        advance()
        assertCurrent(U)
        dismissCurrent()

        advance(AFTER_SHORT_TIMEOUT_MS)
        assertCurrent(null)
        composeRule.onAllNodesWithText(A).assertCountEquals(0)
    }

    private fun helperShows(message: String) {
        composeRule.runOnUiThread { show(message) }
        advance()
    }

    private fun otherProducerShows(message: String) {
        composeRule.runOnUiThread {
            hostScope.launch { hostState.showSnackbar(message, duration = SnackbarDuration.Indefinite) }
        }
        advance()
        assertCurrent(message)
    }

    private fun dismissCurrent() {
        composeRule.runOnUiThread { hostState.currentSnackbarData?.dismiss() }
        advance()
    }

    private fun assertCurrent(message: String?) {
        composeRule.runOnIdle {
            assertEquals(message, hostState.currentSnackbarData?.visuals?.message)
        }
    }

    // Well under the 4 s of a short snackbar, and long enough for the cross-fade to finish.
    private fun advance(ms: Long = STEP_MS) {
        composeRule.mainClock.advanceTimeBy(ms)
        composeRule.waitForIdle()
    }

    private companion object {
        const val A = "synthetic message A"
        const val B = "synthetic message B"
        const val U = "synthetic unrelated message"
        const val STEP_MS = 500L
        const val AFTER_SHORT_TIMEOUT_MS = 6_000L
    }
}
