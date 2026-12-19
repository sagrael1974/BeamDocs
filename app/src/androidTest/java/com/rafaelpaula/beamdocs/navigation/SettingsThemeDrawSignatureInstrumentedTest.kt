package com.rafaelpaula.beamdocs.navigation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.signatures.ui.DrawSignatureDialog
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * `opcje-b-optin` P1-AC3, the one overlay of the signature destination that lives in
 * `:feature:signatures`: `SignatureSettingsRoute` composes `DrawSignatureDialog` inside
 * [SettingsTheme] (`ShellDestinations.kt`), so the dialog's own surface (`BeamColors.current.bg`)
 * is the Redesign B page colour, `#F2F5FC` in light and `#0C0F17` in dark (`docs/design.md`,
 * `redesignB`). That the route uses the wrapper is `BeamScreenThemeCallSiteTest`'s contract.
 * No text or data.
 */
@RunWith(AndroidJUnit4::class)
class SettingsThemeDrawSignatureInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var mode by mutableStateOf(ThemeMode.LIGHT)

    @Test
    fun theDrawSignatureDialogUnderSettingsThemeIsOnTheRedesignBPage() {
        composeRule.setContent {
            ScannerAppTheme(themeMode = mode) {
                SettingsTheme { DrawSignatureDialog(onDismiss = {}, onConfirm = {}) }
            }
        }
        composeRule.waitForIdle()
        listOf(ThemeMode.LIGHT to 0xF2F5FC, ThemeMode.DARK to 0x0C0F17).forEach { (chosen, page) ->
            composeRule.runOnIdle { mode = chosen }
            composeRule.waitForIdle()
            val image = composeRule.onNode(isDialog()).captureToImage().asAndroidBitmap()
            assertEquals("$chosen dialog surface", page, image.getPixel(2, image.height / 2) and 0xFFFFFF)
        }
    }
}
