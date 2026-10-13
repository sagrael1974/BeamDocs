package com.rafaelpaula.beamdocs.navigation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.rafaelpaula.beamdocs.core.ui.theme.BackgroundDark
import com.rafaelpaula.beamdocs.core.ui.theme.BackgroundLight
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The splash is painted from resources before Compose runs, and lifts onto Start drawn in the
 * theme's background. A colour that drifts from the theme shows as a flash at the reveal.
 */
class StartingThemeColorsTest {

    @Test
    fun theSplashBackgroundIsStartsBackgroundInBothModes() {
        assertEquals(hex(BackgroundLight), startBackground("values"))
        assertEquals(hex(BackgroundDark), startBackground("values-night"))
    }

    private fun startBackground(directory: String): String {
        val colors = resDir.resolve("$directory/colors.xml").readText()
        val match = checkNotNull(ColorPattern.find(colors)) { "beam_start_background missing in $directory" }
        return match.groupValues[1].uppercase()
    }

    private fun hex(color: Color): String = "#%06X".format(color.toArgb() and 0xFFFFFF)

    private companion object {
        val ColorPattern = Regex("""<color name="beam_start_background">(#[0-9A-Fa-f]{6})</color>""")
        val resDir: File = generateSequence(
            File(checkNotNull(System.getProperty("user.dir"))).absoluteFile
        ) { directory -> directory.parentFile }
            .filterNotNull()
            .first { directory -> directory.resolve("settings.gradle.kts").isFile }
            .resolve("app/src/main/res")
    }
}
