package com.rafaelpaula.beamdocs.documents.ui.list

import androidx.activity.ComponentActivity
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchClose
import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchFocusReturn
import com.rafaelpaula.beamdocs.documents.ui.list.components.SearchFocusReturnExpiry
import com.rafaelpaula.beamdocs.documents.ui.list.components.rememberSearchOpenerFocusRequester
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * P4-AC6 on the focus return itself: a key close in keyboard mode focuses the opener every time
 * (the request is not cancelled by its own consume), a touch close focuses nothing, and a return
 * whose close had no opener ends with that close instead of waiting for a later opener.
 */
@RunWith(AndroidJUnit4::class)
class SearchFocusReturnInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val focusReturn = SearchFocusReturn()
    private var openerShown by mutableStateOf(true)

    @After
    fun tearDown() {
        instrumentation.setInTouchMode(true)
    }

    @Test
    fun aKeyCloseFocusesTheOpenerTenTimesInARow() {
        show(keyboardMode = true)
        repeat(REPEATS) { round ->
            composeRule.runOnIdle { focusReturn.onClosed(SearchClose.Return) }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag(OPENER).assertIsFocused()
            openerShown = false
            composeRule.waitForIdle()
            openerShown = true
            composeRule.waitForIdle()
            assertFalse("round $round: nothing left pending", focusReturn.pending)
        }
    }

    @Test
    fun aTouchCloseFocusesNothing() {
        show(keyboardMode = false)
        composeRule.runOnIdle { focusReturn.onClosed(SearchClose.Return) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(OPENER).assertIsNotFocused()
        assertFalse(focusReturn.pending)
    }

    @Test
    fun aReturnWithoutAnOpenerEndsWithItsClose() {
        openerShown = false
        show(keyboardMode = true)
        composeRule.runOnIdle { focusReturn.onClosed(SearchClose.Return) }
        composeRule.waitForIdle()
        assertFalse("no opener: the return ended with the close", focusReturn.pending)
        openerShown = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(OPENER).assertIsNotFocused()
    }

    @Test
    fun aNavigationCloseFocusesNothing() {
        show(keyboardMode = true)
        composeRule.runOnIdle { focusReturn.onClosed(SearchClose.Navigation) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(OPENER).assertIsNotFocused()
    }

    private fun show(keyboardMode: Boolean) {
        instrumentation.setInTouchMode(!keyboardMode)
        composeRule.setContent {
            SearchFocusReturnExpiry(focusReturn)
            if (openerShown) {
                val requester = rememberSearchOpenerFocusRequester(focusReturn)
                Box(Modifier.size(48.dp).testTag(OPENER).focusRequester(requester).focusable())
            }
        }
        composeRule.waitForIdle()
    }

    private companion object {
        const val OPENER = "opener"
        const val REPEATS = 10
    }
}
