package com.rafaelpaula.beamdocs.documents.ui.list.components

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.InlineSearchBinding
import com.rafaelpaula.beamdocs.documents.ui.list.InlineSearchState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The real search field inside the real [SearchOverlay], with the real Back handler, on a
 * device, with the soft keyboard.
 *
 * Back is a real key event through the IME. The rule (szukaj-b P4, [inlineSearchBackStep]):
 * with the keyboard up one press hides it and the field stays open, focused and with its
 * query; without it one press closes and clears. So the keyboard-up sequence is exactly two
 * presses, and the query survives until the press that closes the field.
 */
@RunWith(AndroidJUnit4::class)
class InlineSearchFieldInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun backHidesTheKeyboardThenClosesAndKeepsTheQueryUntilTheFieldCloses() {
        val host = SearchHostState()
        composeRule.setContent { SearchScene(host) }
        composeRule.runOnIdle { host.open() }
        field().assertIsFocused()
        field().performTextInput(Query)
        composeRule.runOnIdle { assertEquals(Query, host.query) }
        // Without a visible keyboard this run would pass without ever exercising the IME Back
        // path - which is exactly what happened while another app kept window focus.
        val keyboardShown = runCatching {
            composeRule.waitUntil(KeyboardTimeoutMillis) { imeVisible() }
        }.isSuccess
        assertTrue(
            "The soft keyboard never appeared, so this run cannot prove the IME Back path. " +
                "Check that the test window has focus and no other app is in front.",
            keyboardShown
        )

        val presses = mutableListOf<String>()
        while (composeRule.runOnIdle { host.isOpen }) {
            assertTrue("Back never closed search in two presses: $presses", presses.size < MaxBackPresses)
            val focusedBefore = composeRule.runOnIdle { host.focused }
            val keyboardBefore = imeVisible()
            Espresso.pressBackUnconditionally()
            composeRule.waitForIdle()
            if (keyboardBefore) composeRule.waitUntil(KeyboardTimeoutMillis) { !imeVisible() }
            val (focusedAfter, openAfter, queryAfter) = composeRule.runOnIdle {
                Triple(host.focused, host.isOpen, host.query)
            }
            presses += "keyboard=$keyboardBefore focused=$focusedBefore -> " +
                "focused=$focusedAfter open=$openAfter query='$queryAfter'"
            if (keyboardBefore) {
                assertTrue("With the keyboard up Back only hides it: $presses", openAfter)
                assertTrue("Hiding the keyboard keeps the field focused: $presses", focusedAfter)
                assertEquals("A Back that leaves the field open keeps the query: $presses", Query, queryAfter)
            } else {
                assertFalse("Without the keyboard one Back closes: $presses", openAfter)
                assertEquals("Closing clears the query: $presses", "", queryAfter)
            }
        }
        Log.i(LogTag, "Back sequence: $presses")
    }

    @Test
    fun closeArrowReleasesFocusClosesAndClearsInOneTap() {
        val host = SearchHostState()
        composeRule.setContent { SearchScene(host) }
        composeRule.runOnIdle { host.open() }
        field().performTextInput(Query)

        composeRule.onNodeWithContentDescription(string(R.string.cd_search_close)).performClick()

        composeRule.runOnIdle {
            assertFalse(host.isOpen)
            assertFalse(host.focused)
            assertEquals("", host.query)
        }
    }

    @Test
    fun clearButtonOnlyEmptiesTheTextAndKeepsTheFieldOpenAndFocused() {
        val host = SearchHostState()
        composeRule.setContent { SearchScene(host) }
        composeRule.runOnIdle { host.open() }
        field().performTextInput(Query)

        composeRule.onNodeWithContentDescription(string(R.string.cd_search_clear)).performClick()

        composeRule.runOnIdle {
            assertTrue(host.isOpen)
            assertEquals("", host.query)
        }
        field().assertIsFocused()
    }

    @Test
    fun closeAndClearKeepA48dpTouchTarget() {
        val host = SearchHostState()
        composeRule.setContent { SearchScene(host) }
        composeRule.runOnIdle { host.open() }
        field().performTextInput(Query)

        val minimumPx = with(composeRule.density) { BeamUi.minTouchTarget.toPx() }
        listOf(R.string.cd_search_close, R.string.cd_search_clear).forEach { label ->
            val touch = composeRule.onNodeWithContentDescription(string(label))
                .fetchSemanticsNode()
                .touchBoundsInRoot
            assertTrue("${string(label)} touch width ${touch.width}px < ${minimumPx}px", touch.width >= minimumPx)
            assertTrue("${string(label)} touch height ${touch.height}px < ${minimumPx}px", touch.height >= minimumPx)
        }
    }

    @Test
    fun fieldGrowsAroundItsTextAndPlaceholderAtTwiceTheFontScale() {
        val host = SearchHostState()
        composeRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2f)) {
                SearchScene(host)
            }
        }
        composeRule.runOnIdle { host.open() }

        assertContainedInField(
            "placeholder",
            composeRule.onNodeWithText(string(R.string.search_documents_pro), useUnmergedTree = true)
                .getUnclippedBoundsInRoot()
        )
        field().performTextInput(Query)
        assertContainedInField("query text", field().getUnclippedBoundsInRoot())
    }

    private fun assertContainedInField(name: String, content: androidx.compose.ui.unit.DpRect) {
        val field = composeRule.onNodeWithTag(DocumentListTestTags.SearchField, useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        assertTrue(
            "The field is ${field.bottom - field.top}, under its ${BeamUi.searchFieldMinHeight} minimum",
            field.bottom - field.top >= BeamUi.searchFieldMinHeight
        )
        assertTrue(
            "The $name ($content) is clipped by the field ($field) at 200% font scale",
            content.top >= field.top && content.bottom <= field.bottom
        )
    }

    private fun field() = composeRule.onNode(hasSetTextAction(), useUnmergedTree = true)

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun imeVisible(): Boolean {
        var visible = false
        composeRule.activityRule.scenario.onActivity { activity ->
            visible = ViewCompat.getRootWindowInsets(activity.window.decorView)
                ?.isVisible(WindowInsetsCompat.Type.ime()) == true
        }
        return visible
    }

    @Composable
    private fun SearchScene(host: SearchHostState) {
        ScannerAppTheme {
            val binding = InlineSearchBinding(
                query = host.query,
                state = InlineSearchState(
                    expanded = host.expanded,
                    focused = host.focused,
                    openRequestVersion = host.openRequestVersion
                ),
                onOpen = host::open,
                onQueryChange = { host.query = it },
                onFocusChanged = { host.focused = it },
                onClose = { host.close() }
            )
            InlineSearchBackHandler(
                enabled = true,
                open = host.isOpen,
                onClose = { binding.onClose(SearchClose.Return) }
            )
            SearchOverlay(
                visible = host.isOpen,
                field = SearchOverlayField(
                    query = binding.query,
                    placeholder = stringResource(R.string.search_documents_pro),
                    openRequestVersion = binding.state.openRequestVersion,
                    onQueryChange = binding.onQueryChange,
                    onFocusChanged = binding.onFocusChanged,
                    onClose = { binding.onClose(SearchClose.Return) }
                ),
                selection = null,
                horizontalPadding = BeamUi.space16
            ) {}
        }
    }

    /** Stands in for the screen state the production bindings read. */
    private class SearchHostState {
        var query by mutableStateOf("")
        var expanded by mutableStateOf(false)
        var focused by mutableStateOf(false)
        var openRequestVersion by mutableIntStateOf(0)

        val isOpen: Boolean
            get() = expanded || query.isNotBlank()

        fun open() {
            expanded = true
            openRequestVersion += 1
        }

        fun close() {
            expanded = false
            query = ""
        }
    }

    private companion object {
        const val Query = "faktura"
        const val LogTag = "InlineSearchFieldTest"
        const val KeyboardTimeoutMillis = 5_000L

        /** Keyboard, then the field itself: a third press means the rule is broken. */
        const val MaxBackPresses = 2
    }
}
