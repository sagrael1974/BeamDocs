package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A confirmation covers the bottom of the screen for as long as it is shown, and
 * Material gives a finger no way to get rid of it early - `SnackbarHost` offers a
 * dismiss action to TalkBack only. These tests hold the swipe that BeamDocs adds:
 * it must remove the message, report the same result a timeout does, and not leak
 * its dismissed state into the snackbar that follows.
 */
@RunWith(AndroidJUnit4::class)
class BeamSnackbarHostSwipeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val hostState = SnackbarHostState()
    private lateinit var scope: CoroutineScope

    @Volatile
    private var lastResult: SnackbarResult? = null

    private fun setHostContent() {
        composeTestRule.setContent {
            scope = rememberCoroutineScope()
            MaterialTheme {
                Box(Modifier.fillMaxSize()) {
                    BeamSnackbarHost(
                        hostState = hostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .testTag(HostTag)
                    )
                }
            }
        }
    }

    /** Shows [message] and parks its result in [lastResult]; the duration never expires. */
    private fun show(message: String) {
        lastResult = null
        composeTestRule.runOnUiThread {
            scope.launch {
                lastResult = hostState.showSnackbar(
                    message = message,
                    duration = SnackbarDuration.Indefinite
                )
            }
        }
        composeTestRule.onNodeWithText(message).assertIsDisplayed()
    }

    @Test
    fun swipingTheSnackbarAwayDismissesItBeforeItsDurationExpires() {
        setHostContent()
        show(Message)

        composeTestRule.onNodeWithTag(HostTag).performTouchInput { swipeRight() }

        composeTestRule.waitUntil(TimeoutMillis) { lastResult != null }
        assertEquals(SnackbarResult.Dismissed, lastResult)
        composeTestRule.onNodeWithText(Message).assertDoesNotExist()
    }

    @Test
    fun swipingTheOtherWayDismissesItToo() {
        setHostContent()
        show(Message)

        composeTestRule.onNodeWithTag(HostTag).performTouchInput { swipeLeft() }

        composeTestRule.waitUntil(TimeoutMillis) { lastResult != null }
        assertEquals(SnackbarResult.Dismissed, lastResult)
        composeTestRule.onNodeWithText(Message).assertDoesNotExist()
    }

    @Test
    fun anUntouchedSnackbarStays() {
        setHostContent()
        show(Message)

        composeTestRule.mainClock.advanceTimeBy(UntouchedMillis)

        composeTestRule.onNodeWithText(Message).assertIsDisplayed()
    }

    @Test
    fun theNextSnackbarDoesNotInheritTheSwipedAwayOne() {
        setHostContent()
        show(Message)
        composeTestRule.onNodeWithTag(HostTag).performTouchInput { swipeRight() }
        composeTestRule.waitUntil(TimeoutMillis) { lastResult != null }

        show(SecondMessage)

        composeTestRule.mainClock.advanceTimeBy(UntouchedMillis)
        composeTestRule.onNodeWithText(SecondMessage).assertIsDisplayed()
    }

    private companion object {
        const val HostTag = "beam_snackbar_host"
        const val Message = "Zapisano"
        const val SecondMessage = "Przypomnienie zapisane"
        const val TimeoutMillis = 5_000L
        const val UntouchedMillis = 2_000L
    }
}
