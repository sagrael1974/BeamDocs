package com.rafaelpaula.beamdocs.navigation

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.WindowCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.applock.AppLockGate
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.security.AppLockGateMode
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The clock and the status bar icons over the lock gate, which is navy in both modes: light while
 * the gate is up, back to the app's mode when it goes, also when the mode changed in between.
 */
@RunWith(AndroidJUnit4::class)
class AppLockGateStatusBarIconsInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var theme by mutableStateOf(ThemeMode.LIGHT)
    private var locked by mutableStateOf(false)
    private var gateMode by mutableStateOf(AppLockGateMode.Unlock)

    @Before
    fun showApp() {
        composeRule.runOnUiThread { composeRule.activity.enableEdgeToEdge() }
        composeRule.setContent {
            ScannerAppTheme(themeMode = theme) {
                AppLockGate(
                    isLocked = locked,
                    mode = gateMode,
                    authenticationPromptPending = false,
                    onUnlockClick = {},
                    onSetDeviceLockClick = {}
                )
            }
        }
    }

    @Test
    fun theIconsAreLightOverTheGateAndFollowTheModeAfterIt() {
        AppLockGateMode.entries.forEach { state ->
            listOf(ThemeMode.LIGHT to false, ThemeMode.DARK to true).forEach { (mode, lightInApp) ->
                set { gateMode = state; theme = mode; locked = false }
                assertLightIcons("$state $mode before the gate", lightInApp)
                set { locked = true }
                assertLightIcons("$state $mode over the gate", true)
                set { locked = false }
                assertLightIcons("$state $mode after the gate", lightInApp)
            }
        }
    }

    @Test
    fun aModeChangeUnderTheGateKeepsTheIconsLightUntilItGoes() {
        listOf(ThemeMode.LIGHT to ThemeMode.DARK, ThemeMode.DARK to ThemeMode.LIGHT).forEach { (from, to) ->
            set { theme = from; locked = true }
            set { theme = to }
            assertLightIcons("$from to $to over the gate", true)
            set { locked = false }
            assertLightIcons("$from to $to after the gate", to == ThemeMode.DARK)
        }
    }

    private fun set(change: () -> Unit) {
        composeRule.runOnIdle(change)
        composeRule.waitForIdle()
    }

    private fun assertLightIcons(what: String, expected: Boolean) {
        val darkIcons = composeRule.runOnIdle {
            val window = composeRule.activity.window
            WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars
        }
        assertEquals("$what: light icons", expected, !darkIcons)
    }
}
