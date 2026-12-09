package com.rafaelpaula.beamdocs.core.ui.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamDesign
import com.rafaelpaula.beamdocs.core.ui.theme.BeamFolderTone
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * G3 of S3-B3a2 on the emulator `BeamDocs_D1`: the folder squircle at the hero size (64 dp, glyph
 * 32 dp) under Redesign B, light and dark, for a folder tone and the neutral tone. A point of the fill
 * away from the glyph (inside the inner square, off the glyph box) is the tone's content colour; a
 * point on a glyph stroke (the briefcase's belt line, y 13 of the 24 grid) is the tone's container
 * colour; the outer corner pixel is the background, not the fill, so the 29 % shape is applied.
 */
@RunWith(AndroidJUnit4::class)
class BeamFolderSquircleInstrumentedTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private var mode by mutableStateOf(ThemeMode.LIGHT)
    private var tone by mutableStateOf(BeamFolderTone.Finanse)
    private var resolved: Pair<Color, Color> = Color.Unspecified to Color.Unspecified

    @Test
    fun theFillIsTheToneContentTheGlyphTheToneContainerAndTheCornerIsCut() {
        rule.setContent {
            ScannerAppTheme(themeMode = mode, design = BeamDesign.RedesignB) {
                resolved = tone.container to tone.content
                Box(Modifier.background(BACKGROUND).padding(8.dp)) {
                    BeamFolderSquircle(tone, BeamIcons.Briefcase, size = 64.dp, glyphSize = 32.dp, modifier = Modifier.testTag(TAG))
                }
            }
        }
        val failures = mutableListOf<String>()
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { m ->
            listOf(BeamFolderTone.Finanse, BeamFolderTone.Neutral).forEach { t ->
                rule.runOnIdle {
                    mode = m
                    tone = t
                }
                rule.waitForIdle()
                val (container, content) = rule.runOnIdle { resolved }
                val bitmap = rule.onNodeWithTag(TAG).captureToImage().asAndroidBitmap()
                val side = bitmap.width
                val where = "$m/$t (${side}x${bitmap.height} px)"
                // Fill: 20 % in from the corner, inside the rounded inner square and off the 25-75 % glyph box.
                val fill = bitmap.getPixel((side * 0.2f).roundToInt(), (side * 0.2f).roundToInt())
                // Glyph: the belt line of the briefcase, x 12 and y 13 of the grid, in the centred 50 % box.
                val glyph = bitmap.getPixel((side * (0.25f + 0.5f * 12f / 24f)).roundToInt(), (side * (0.25f + 0.5f * 13f / 24f)).roundToInt())
                val corner = bitmap.getPixel(1, 1)
                if (distance(fill, content.toArgb()) > TOLERANCE) failures += "$where fill ${hex(fill)}, expected content ${hex(content.toArgb())}"
                if (distance(glyph, container.toArgb()) > TOLERANCE) failures += "$where glyph ${hex(glyph)}, expected container ${hex(container.toArgb())}"
                if (distance(corner, content.toArgb()) <= TOLERANCE) failures += "$where corner ${hex(corner)} is the fill ${hex(content.toArgb())}: no rounded corner"
                if (distance(corner, BACKGROUND.toArgb()) > TOLERANCE) failures += "$where corner ${hex(corner)}, expected background ${hex(BACKGROUND.toArgb())}"
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    private fun distance(a: Int, b: Int): Int = listOf(16, 8, 0).maxOf { shift -> abs((a shr shift and 0xFF) - (b shr shift and 0xFF)) }

    private fun hex(argb: Int) = "#%06X".format(argb and 0xFFFFFF)

    private companion object {
        const val TAG = "squircle"
        const val TOLERANCE = 6
        val BACKGROUND = Color(0xFFFF00FF)
    }
}
