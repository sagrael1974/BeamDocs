package com.rafaelpaula.beamdocs.documents.ui.list

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.documents.ui.list.SearchCloseScene.Companion.StartHits
import com.rafaelpaula.beamdocs.documents.ui.list.SearchCloseScene.Surface
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * P4-AC6 on Start as the app runs it: closing Search clears the query, and Start loads its
 * preview again, so the loading header is on screen for some frames before the result returns
 * (the hosted scene's stream answers within one settle and never shows it). After a key close in
 * keyboard mode the Start field must have focus right after the close, before the reload, and
 * still once the result is back. Synthetic data only.
 */
@RunWith(AndroidJUnit4::class)
class StartSearchKeyCloseReloadInstrumentedTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @After
    fun tearDown() {
        composeRule.mainClock.autoAdvance = true
        instrumentation.setInTouchMode(true)
    }

    @Test
    fun aKeyCloseFocusesTheStartFieldThroughTheReload() {
        val scene = SearchCloseScene(composeRule, Surface.Start)
        // A focusable before the tab, as the app's chrome: a focus Start does not request lands there.
        scene.show(leading = { Box(Modifier.size(8.dp).focusable().testTag(LEADING_TAG)) })
        scene.search(StartHits)
        // The keyboard comes up a moment after the field takes focus; the first ESC hides it.
        runCatching { composeRule.waitUntil(KEYBOARD_TIMEOUT_MILLIS) { keyboardVisible() } }
        if (keyboardVisible()) {
            escKey()
            composeRule.waitUntil(KEYBOARD_TIMEOUT_MILLIS) { !keyboardVisible() }
        }
        instrumentation.setInTouchMode(false)
        escKey()
        scene.assertSearchClosed()
        // The return itself, before Start reloads: the field has focus right after the close.
        composeRule.onNodeWithTag(DocumentListTestTags.HomeSearchField)
            .assert(isFocused()) { "the Start field must have focus right after the key close" }

        scene.holdStartLoading()
        composeRule.runOnIdle { scene.results.result = Surface.Start.result(Surface.Start.documents, query = "") }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(DocumentListTestTags.HomeSearchField)
            .assert(isFocused()) { "the Start field must still have focus after the reload" }
    }

    private fun escKey() {
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_ESCAPE)
        composeRule.waitForIdle()
    }

    private fun keyboardVisible(): Boolean {
        var visible = false
        composeRule.activityRule.scenario.onActivity { activity ->
            visible = ViewCompat.getRootWindowInsets(activity.window.decorView)
                ?.isVisible(WindowInsetsCompat.Type.ime()) == true
        }
        return visible
    }

    private companion object {
        const val KEYBOARD_TIMEOUT_MILLIS = 5_000L
        const val LEADING_TAG = "leading-focusable"
    }
}
