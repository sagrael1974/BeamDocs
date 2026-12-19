package com.rafaelpaula.beamdocs.core.ui.theme

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.WindowCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The screen opt-in on the emulator (Redesign B step 2, `docs/design.md` -> Screen opt-in (step 2)).
 * Emulator `BeamDocs_D1` (API 34) only, no text or data. The root is the production default,
 * `ScannerAppTheme` without a design (Quiet Professional).
 *
 * - [startAndTheSearchNestedInItRenderRedesignB]: under Start, Dokumenty (`Folders`) and the
 *   nested document list (`DocumentList`), Terminy (`Reminders`) and Opcje (`Settings`) the scheme roles, typography,
 *   shapes and `BeamColors.current` are Redesign B; Search nested in Start is Redesign B too since `szukaj-b-screen`
 *   (roles compared, a nested `MaterialTheme` copies the scheme), in light and dark, and the content
 *   colour is each design's `onBackground`.
 * - [anUnregisteredScreenReadsTheParentInstances]: a screen outside the registry (`Favorites`), and Start inside
 *   Start, run their content as it is, so it reads the very instances of the parent.
 * - [theWindowIsUntouchedWithFlagSecureSet], [theWindowIsUntouchedWithFlagSecureUnset] (both modes;
 *   the status bar colour and `FLAG_SECURE` are set before the first composition): the status bar
 *   colour stays the one the window had, the icons follow the root's mode and `FLAG_SECURE` stays as
 *   set, after the root mounts, in Start, Dokumenty, the document list and Terminy (all four siblings), in Search and after the wrappers leave the composition.
 * - [aModeChangeWithSearchOpenRecomposesBothDesignsInTheNewMode].
 */
@RunWith(AndroidJUnit4::class)
class BeamScreenThemeInstrumentedTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private class Snapshot(
        val scheme: ColorScheme,
        val typography: Typography,
        val shapes: Shapes,
        val palette: BeamPalette,
        val content: Color
    )

    private class Expected(val scheme: ColorScheme, val typography: Typography, val shapes: Shapes, val palette: BeamPalette)

    private val mode = mutableStateOf(ThemeMode.LIGHT)
    private val showStart = mutableStateOf(true)
    private val showSearch = mutableStateOf(true)
    private val snapshots = mutableMapOf<String, Snapshot>()

    @Composable
    private fun Probe(key: String) {
        val snapshot = Snapshot(
            MaterialTheme.colorScheme,
            MaterialTheme.typography,
            MaterialTheme.shapes,
            BeamColors.current,
            LocalContentColor.current
        )
        SideEffect { snapshots[key] = snapshot }
        Box(Modifier.fillMaxSize())
    }

    private fun setStartWithSearch() {
        rule.setContent {
            ScannerAppTheme(themeMode = mode.value) {
                Probe(ROOT)
                if (showStart.value) {
                    BeamScreenTheme(BeamScreen.Start) {
                        Probe(START)
                        if (showSearch.value) BeamScreenTheme(BeamScreen.Search) { Probe(SEARCH) }
                    }
                    BeamScreenTheme(BeamScreen.Folders) { Probe(FOLDERS) }
                    BeamScreenTheme(BeamScreen.DocumentList) { Probe(DOCUMENT_LIST) }
                    BeamScreenTheme(BeamScreen.Reminders) { Probe(REMINDERS) }
                    BeamScreenTheme(BeamScreen.Settings) { Probe(SETTINGS) }
                }
            }
        }
        rule.waitForIdle()
    }

    private fun update(block: () -> Unit) {
        // A probe records on every composition that reads a changed value, so the map always holds
        // what each probe read last.
        rule.runOnIdle(block)
        rule.waitForIdle()
    }

    private fun assertDesign(label: String, expected: Expected, key: String) {
        val actual = snapshot(label, key)
        assertEquals("$label scheme", expected.scheme.toString(), actual.scheme.toString())
        assertEquals("$label typography", expected.typography, actual.typography)
        assertEquals("$label shapes", expected.shapes, actual.shapes)
        assertSame("$label palette", expected.palette, actual.palette)
    }

    @Test
    fun startAndTheSearchNestedInItRenderRedesignB() {
        setStartWithSearch()
        listOf(ThemeMode.LIGHT to false, ThemeMode.DARK to true).forEach { (chosen, dark) ->
            update { mode.value = chosen }
            assertDesign("root $chosen", quietProfessional(dark), ROOT)
            assertDesign("Start $chosen", redesignB(dark), START)
            // Search is Redesign B since `szukaj-b-screen` (2026-12-17).
            assertDesign("Search in Start $chosen", redesignB(dark), SEARCH)
            assertDesign("Dokumenty (Folders) $chosen", redesignB(dark), FOLDERS)
            assertDesign("Document list $chosen", redesignB(dark), DOCUMENT_LIST)
            assertDesign("Terminy (Reminders) $chosen", redesignB(dark), REMINDERS)
            assertDesign("Opcje (Settings) $chosen", redesignB(dark), SETTINGS)
            assertEquals("Opcje content colour $chosen", redesignB(dark).scheme.onBackground, snapshot("Opcje", SETTINGS).content)
            assertEquals("Terminy content colour $chosen", redesignB(dark).scheme.onBackground, snapshot("Terminy", REMINDERS).content)
            assertEquals("Dokumenty content colour $chosen", redesignB(dark).scheme.onBackground, snapshot("Dokumenty", FOLDERS).content)
            assertEquals("Document list content colour $chosen", redesignB(dark).scheme.onBackground, snapshot("Document list", DOCUMENT_LIST).content)
            assertEquals("Start content colour $chosen", redesignB(dark).scheme.onBackground, snapshot("Start", START).content)
            assertEquals("Search content colour $chosen", redesignB(dark).scheme.onBackground, snapshot("Search", SEARCH).content)
        }
    }

    @Test
    fun anUnregisteredScreenReadsTheParentInstances() {
        rule.setContent {
            ScannerAppTheme(themeMode = mode.value) {
                Probe(ROOT)
                BeamScreenTheme(BeamScreen.Favorites) { Probe(UNREGISTERED) }
                BeamScreenTheme(BeamScreen.Search) { Probe(SEARCH_AT_ROOT) }
                BeamScreenTheme(BeamScreen.Start) {
                    Probe(START)
                    BeamScreenTheme(BeamScreen.Start) { Probe(START_IN_START) }
                }
            }
        }
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { chosen ->
            update { mode.value = chosen }
            assertSameInstances("$chosen $UNREGISTERED", ROOT, UNREGISTERED)
            // Search is registered since `szukaj-b-screen`: at the root it provides Redesign B.
            assertDesign("$chosen $SEARCH_AT_ROOT", redesignB(chosen == ThemeMode.DARK), SEARCH_AT_ROOT)
            assertSameInstances("$chosen $START_IN_START", START, START_IN_START)
        }
    }

    private fun assertSameInstances(label: String, parentKey: String, childKey: String) {
        val parent = snapshot(label, parentKey)
        val child = snapshot(label, childKey)
        assertSame("$label scheme", parent.scheme, child.scheme)
        assertSame("$label typography", parent.typography, child.typography)
        assertSame("$label shapes", parent.shapes, child.shapes)
        assertSame("$label palette", parent.palette, child.palette)
    }

    private fun snapshot(label: String, key: String): Snapshot =
        rule.runOnIdle { assertNotNull("$label: $key not composed", snapshots[key]); snapshots.getValue(key) }

    @Test
    fun theWindowIsUntouchedWithFlagSecureSet() = assertWindowUntouched(secure = true)

    @Test
    fun theWindowIsUntouchedWithFlagSecureUnset() = assertWindowUntouched(secure = false)

    private fun assertWindowUntouched(secure: Boolean) {
        rule.runOnUiThread {
            val window = rule.activity.window
            window.paintStatusBarSentinel()
            if (secure) {
                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
        showStart.value = false
        showSearch.value = false
        setStartWithSearch()
        listOf(ThemeMode.LIGHT to false, ThemeMode.DARK to true).forEach { (chosen, dark) ->
            val label = "$chosen secure=$secure"
            update { mode.value = chosen; showStart.value = false; showSearch.value = false }
            assertWindow("$label root only", dark, secure)
            update { showStart.value = true }
            assertWindow("$label in Start", dark, secure)
            update { showSearch.value = true }
            assertWindow("$label in Search", dark, secure)
            update { showStart.value = false }
            assertWindow("$label after both left", dark, secure)
        }
    }

    private fun assertWindow(label: String, dark: Boolean, secure: Boolean) {
        rule.runOnIdle {
            val window = rule.activity.window
            assertEquals("$label status bar colour kept", StatusBarSentinel.toArgb(), window.statusBarArgb)
            assertEquals(
                "$label light status bar icons",
                !dark,
                WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars
            )
            val flagged = window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
            assertEquals("$label FLAG_SECURE", secure, flagged)
        }
    }

    @Test
    fun aModeChangeWithSearchOpenRecomposesBothDesignsInTheNewMode() {
        setStartWithSearch()
        listOf(ThemeMode.DARK to true, ThemeMode.LIGHT to false, ThemeMode.DARK to true).forEach { (chosen, dark) ->
            update { mode.value = chosen }
            assertDesign("Start after switch to $chosen", redesignB(dark), START)
            assertDesign("Search after switch to $chosen", redesignB(dark), SEARCH)
        }
    }

    private fun quietProfessional(dark: Boolean) = if (dark) {
        Expected(DarkColorScheme, AppTypography, BeamShapes, BeamPaletteDark)
    } else {
        Expected(LightColorScheme, AppTypography, BeamShapes, BeamPaletteLight)
    }

    private fun redesignB(dark: Boolean) = if (dark) {
        Expected(RedesignBDarkColorScheme, RedesignBType.typography, RedesignBShapes, RedesignBPaletteDark)
    } else {
        Expected(RedesignBLightColorScheme, RedesignBType.typography, RedesignBShapes, RedesignBPaletteLight)
    }

    private companion object {
        const val ROOT = "root"
        const val START = "start"
        const val SEARCH = "search"
        const val FOLDERS = "folders"
        const val DOCUMENT_LIST = "document list"
        const val REMINDERS = "reminders"
        const val SETTINGS = "settings"
        const val UNREGISTERED = "unregistered (Favorites)"
        const val SEARCH_AT_ROOT = "search at root"
        const val START_IN_START = "start in start"
    }
}
