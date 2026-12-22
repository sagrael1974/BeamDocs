package com.rafaelpaula.beamdocs.settings.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * M1-AC2 on the real control inside the real Opcje root: one tap on an option calls `onThemeChanged`
 * exactly once with that mode, in the switch form and in the radio-row form; the control shows the
 * stored mode after a recreation and after leaving and returning to the root. The screen's own
 * colours are not asserted (the theme application is out of M1's scope). Synthetic state only.
 */
@RunWith(AndroidJUnit4::class)
class SettingsThemeChoiceTapInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val host = ThemeChoiceHost(composeRule)

    private fun assertShows(mode: ThemeMode) = host.modes.forEach {
        assertEquals("$it selected while $mode is stored", it == mode, host.isSelected(it))
    }

    private fun tapsEachOptionOnce(widthDp: Int, fontScale: Float, form: String) {
        host.show("pl", widthDp, fontScale)
        assertEquals(form, host.form())
        assertShows(ThemeMode.SYSTEM)
        listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.SYSTEM).forEach { mode ->
            host.clearCalls()
            host.option(mode).performClick()
            assertEquals("one tap on $mode in the $form form", listOf(mode), host.calls())
            host.scene.update { host.stored = mode }
            assertEquals(form, host.form())
            assertShows(mode)
        }
    }

    @Test fun switchFormOneTapCallsTheCallbackOnceWithThatMode() = tapsEachOptionOnce(412, 1f, "switch")

    @Test fun radioRowFormOneTapCallsTheCallbackOnceWithThatMode() = tapsEachOptionOnce(360, 2f, "radio")

    /** Pinned behaviour: a tap on the already selected option calls the callback once more with the same mode. */
    @Test fun aTapOnTheSelectedOptionCallsTheCallbackOnceWithTheSameMode() {
        host.show("pl", 412, 1f)
        listOf(412 to 1f, 360 to 2f).forEach { (width, scale) ->
            host.set(widthDp = width, fontScale = scale)
            host.clearCalls()
            host.option(ThemeMode.SYSTEM).performClick()
            assertEquals("tap on the selected option in the ${host.form()} form", listOf(ThemeMode.SYSTEM), host.calls())
            assertShows(ThemeMode.SYSTEM)
        }
    }

    @Test fun theStoredModeShowsAfterRecreation() {
        host.scene.localeTag = "pl"
        host.stored = ThemeMode.DARK
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent {
            Box(Modifier.size(412.dp, SettingsBScene.SCENE_HEIGHT)) {
                SettingsTestScene(Locale.forLanguageTag("pl"), 1f, ThemeMode.LIGHT) { host.Root() }
            }
        }
        host.reveal()
        assertShows(ThemeMode.DARK)
        restoration.emulateSavedInstanceStateRestore()
        host.reveal()
        assertEquals("switch", host.form())
        assertShows(ThemeMode.DARK)
        assertEquals(emptyList<ThemeMode>(), host.calls())
    }

    @Test fun theStoredModeShowsAfterLeavingAndReturningToTheRoot() {
        host.show("pl", 412, 1f)
        host.option(ThemeMode.LIGHT).performClick()
        host.scene.update { host.stored = ThemeMode.LIGHT }
        host.scene.update { host.rootShown = false }
        host.scene.update { host.rootShown = true }
        host.reveal()
        assertShows(ThemeMode.LIGHT)
        assertEquals(listOf(ThemeMode.LIGHT), host.calls())
    }
}
