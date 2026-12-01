package com.rafaelpaula.beamdocs.core.ui.theme

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.components.BeamSnackbarHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The theme switch on the emulator (F4a, AC1, AC2, AC4). Emulator `BeamDocs_D1` (API 34) only,
 * synthetic text only. The system mode is set on the composition (`LocalConfiguration` uiMode), so
 * the emulator settings stay untouched.
 *
 * - [redesignBThemeAppliesItsValuesInEveryMode]: `ScannerAppTheme(design = RedesignB)` gives the
 *   Redesign B scheme, type, shapes and palette, the root background pixel and the status bar icons of
 *   the mode, and leaves the window's status bar colour as it found it.
 * - [defaultAndQuietProfessionalThemeKeepTheShippedValues]: the call without `design` and the call
 *   with `QuietProfessional` give today's constants, background and status bar icons, and leave the
 *   status bar colour as they found it.
 * - [snackbarHostPaintsTheFourRolesOfTheDesign]: a real `BeamSnackbarHost` paints the container, the
 *   message, the action and the dismiss icon in the colours of the design and mode.
 */
@RunWith(AndroidJUnit4::class)
class BeamDesignThemeInstrumentedTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private class Config(val label: String, val mode: ThemeMode, val systemNight: Boolean, val dark: Boolean)

    private class Snapshot(
        val scheme: ColorScheme,
        val typography: Typography,
        val shapes: Shapes,
        val palette: BeamPalette,
        val floating: Color,
        val group: Color
    )

    private class Expected(
        val scheme: ColorScheme,
        val typography: Typography,
        val shapes: Shapes,
        val palette: BeamPalette,
        val background: Color
    )

    private val mode = mutableStateOf(ThemeMode.LIGHT)
    private val systemNight = mutableStateOf(false)

    /** Null calls `ScannerAppTheme` without the `design` argument. */
    private val design = mutableStateOf<BeamDesign?>(null)

    @Volatile
    private var snapshot: Snapshot? = null

    private fun setThemeContent(content: @Composable () -> Unit) {
        // The theme keeps the window's status bar colour (`docs/design.md` -> Theme switch (F4a)).
        rule.runOnUiThread { rule.activity.window.paintStatusBarSentinel() }
        rule.setContent {
            val base = LocalConfiguration.current
            val night = systemNight.value
            val config = remember(base, night) {
                Configuration(base).apply {
                    val nightBits = if (night) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
                    uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or nightBits
                }
            }
            CompositionLocalProvider(LocalConfiguration provides config) {
                when (val chosen = design.value) {
                    null -> ScannerAppTheme(themeMode = mode.value, content = content)
                    else -> ScannerAppTheme(themeMode = mode.value, design = chosen, content = content)
                }
            }
        }
    }

    @Composable
    private fun Probe() {
        val scheme = MaterialTheme.colorScheme
        val typography = MaterialTheme.typography
        val shapes = MaterialTheme.shapes
        val palette = BeamColors.current
        val floating = BeamSurface.surfaceFloating
        val group = BeamSurface.groupContainer
        SideEffect { snapshot = Snapshot(scheme, typography, shapes, palette, floating, group) }
        Box(Modifier.fillMaxSize().testTag(PROBE))
    }

    private fun select(config: Config, chosen: BeamDesign?) {
        rule.runOnIdle {
            mode.value = config.mode
            systemNight.value = config.systemNight
            design.value = chosen
        }
        rule.waitForIdle()
    }

    private fun assertValues(label: String, expected: Expected, dark: Boolean) {
        val actual = requireNotNull(snapshot) { "$label: nothing composed" }
        // MaterialTheme copies the scheme it is given, so the scheme is compared by all of its roles.
        assertEquals("$label scheme", expected.scheme.toString(), actual.scheme.toString())
        assertEquals("$label typography", expected.typography, actual.typography)
        assertEquals("$label shapes", expected.shapes, actual.shapes)
        assertSame("$label palette", expected.palette, actual.palette)
        assertEquals("$label surfaceFloating", expected.palette.surfaceRaised, actual.floating)
        val group = if (dark) expected.palette.surfaceLow else expected.palette.surface
        assertEquals("$label groupContainer", group, actual.group)

        val pixels = rule.onNodeWithTag(PROBE).captureToImage().toPixelMap()
        val centre = pixels[pixels.width / 2, pixels.height / 2]
        assertEquals("$label root background pixel", expected.background.toArgb(), centre.toArgb())

        val window = rule.activity.window
        assertEquals("$label status bar colour kept", StatusBarSentinel.toArgb(), window.statusBarArgb)
        assertEquals(
            "$label light status bar icons",
            !dark,
            WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars
        )
    }

    private fun quietProfessional(dark: Boolean) = if (dark) {
        Expected(DarkColorScheme, AppTypography, BeamShapes, BeamPaletteDark, BackgroundDark)
    } else {
        Expected(LightColorScheme, AppTypography, BeamShapes, BeamPaletteLight, BackgroundLight)
    }

    private fun redesignB(dark: Boolean) = if (dark) {
        Expected(
            RedesignBDarkColorScheme, RedesignBType.typography, RedesignBShapes, RedesignBPaletteDark,
            RedesignBColor.dark.getValue("background")
        )
    } else {
        Expected(
            RedesignBLightColorScheme, RedesignBType.typography, RedesignBShapes, RedesignBPaletteLight,
            RedesignBColor.light.getValue("background")
        )
    }

    @Test
    fun redesignBThemeAppliesItsValuesInEveryMode() {
        setThemeContent { Probe() }
        CONFIGS.forEach { config ->
            select(config, BeamDesign.RedesignB)
            assertValues("RedesignB ${config.label}", redesignB(config.dark), config.dark)
        }
    }

    @Test
    fun defaultAndQuietProfessionalThemeKeepTheShippedValues() {
        setThemeContent { Probe() }
        CONFIGS.forEach { config ->
            select(config, null)
            assertValues("default ${config.label}", quietProfessional(config.dark), config.dark)
            select(config, BeamDesign.QuietProfessional)
            assertValues("QuietProfessional ${config.label}", quietProfessional(config.dark), config.dark)
        }
    }

    @Test
    fun beamColorsFollowTheSchemeOfANestedMaterialThemeWithinTheDesign() {
        var onPaper: BeamPalette? = null
        var nestedLight: BeamPalette? = null
        var nestedDark: BeamPalette? = null
        setThemeContent {
            onPaper = BeamColors.onPaper
            MaterialTheme(colorScheme = lightColorScheme()) { nestedLight = BeamColors.current }
            MaterialTheme(colorScheme = darkColorScheme()) { nestedDark = BeamColors.current }
        }
        select(Config("DARK", ThemeMode.DARK, systemNight = false, dark = true), BeamDesign.RedesignB)
        assertSame("onPaper", BeamPaletteLight, onPaper)
        assertSame("RedesignB nested light", RedesignBPaletteLight, nestedLight)
        assertSame("RedesignB nested dark", RedesignBPaletteDark, nestedDark)

        select(Config("LIGHT", ThemeMode.LIGHT, systemNight = false, dark = false), null)
        assertSame("default nested dark", BeamPaletteDark, nestedDark)
        assertSame("default nested light", BeamPaletteLight, nestedLight)
    }

    @Test
    fun snackbarHostPaintsTheFourRolesOfTheDesign() {
        val hostState = SnackbarHostState()
        setThemeContent {
            LaunchedEffect(Unit) {
                hostState.showSnackbar(
                    message = MESSAGE,
                    actionLabel = ACTION,
                    withDismissAction = true,
                    duration = SnackbarDuration.Indefinite
                )
            }
            Box(Modifier.fillMaxSize()) {
                BeamSnackbarHost(
                    hostState = hostState,
                    modifier = Modifier.align(Alignment.BottomCenter).testTag(HOST)
                )
            }
        }
        rule.onNodeWithText(MESSAGE).assertIsDisplayed()

        listOf(BeamDesign.QuietProfessional, BeamDesign.RedesignB).forEach { chosen ->
            listOf(
                Config("LIGHT", ThemeMode.LIGHT, systemNight = true, dark = false),
                Config("DARK", ThemeMode.DARK, systemNight = false, dark = true)
            ).forEach { config ->
                select(config, chosen)
                val label = "$chosen ${config.label}"
                val expected = expectedSnackbar(chosen, config.dark)

                val host = rule.onNodeWithTag(HOST).captureToImage().toPixelMap()
                val inset = (18 * rule.activity.resources.displayMetrics.density).toInt()
                assertEquals(
                    "$label container pixel",
                    expected.container.toArgb(),
                    host[inset, host.height / 2].toArgb()
                )
                assertTrue("$label message colour", rule.onNodeWithText(MESSAGE).captureToImage().contains(expected.message))
                assertTrue("$label action colour", rule.onNodeWithText(ACTION).captureToImage().contains(expected.action))
                assertTrue(
                    "$label dismiss colour",
                    rule.onNodeWithContentDescription(DISMISS).captureToImage().contains(expected.dismiss)
                )
            }
        }
    }

    /** Written out, not read from `beamSnackbarColors`, so a mutated pick cannot move the expectation. */
    private fun expectedSnackbar(chosen: BeamDesign, dark: Boolean): BeamSnackbarColors = when {
        chosen == BeamDesign.RedesignB && !dark ->
            BeamSnackbarColors(Color(0xFF0B1640), Color(0xFFFFFFFF), Color(0xFF4F8BFF), Color(0xFFA9B8E6))
        chosen == BeamDesign.RedesignB ->
            BeamSnackbarColors(Color(0xFFE8EBF2), Color(0xFF0B1530), Color(0xFF1D4ED8), Color(0xFF3E4A66))
        else -> quietProfessional(dark).palette.let {
            BeamSnackbarColors(it.surfaceRaised, it.text, it.primary, it.textSub)
        }
    }

    /** Whether some pixel has exactly [color] (a glyph or icon stroke reaches full coverage). */
    private fun ImageBitmap.contains(color: Color): Boolean {
        val pixels = toPixelMap()
        val wanted = color.toArgb()
        for (y in 0 until pixels.height) for (x in 0 until pixels.width) {
            if (pixels[x, y].toArgb() == wanted) return true
        }
        return false
    }

    private companion object {
        const val PROBE = "probe"
        const val HOST = "host"
        const val MESSAGE = "Synthetic snackbar message"
        const val ACTION = "Synthetic action"
        const val DISMISS = "Dismiss"

        /** System night is set opposite to the explicit modes, so a mode that ignores its argument fails. */
        val CONFIGS = listOf(
            Config("LIGHT", ThemeMode.LIGHT, systemNight = true, dark = false),
            Config("DARK", ThemeMode.DARK, systemNight = false, dark = true),
            Config("SYSTEM day", ThemeMode.SYSTEM, systemNight = false, dark = false),
            Config("SYSTEM night", ThemeMode.SYSTEM, systemNight = true, dark = true)
        )
    }
}
