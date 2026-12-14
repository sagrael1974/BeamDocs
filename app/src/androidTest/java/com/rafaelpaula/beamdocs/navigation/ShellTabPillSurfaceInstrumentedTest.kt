package com.rafaelpaula.beamdocs.navigation

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import java.io.File
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The tab pill's surface (fill, shape, lift) in one row of tabs and in the two-row layout, light and
 * dark: the fill is opaque and not the page, the corner is cut by the shape, the shadow darkens the
 * page under the pill. With the instrumentation argument `savePillCaptures=true` each case also writes its
 * capture to the app's external files `pill/` folder, so two commits can be compared pixel for pixel.
 */
@RunWith(AndroidJUnit4::class)
class ShellTabPillSurfaceInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun singleRowLight() = assertPill("single_light", ShellConfig(412.dp, 1f, Polish), ShellBarVariant.ScanBeside, ThemeMode.LIGHT)

    @Test
    fun singleRowDark() = assertPill("single_dark", ShellConfig(412.dp, 1f, Polish), ShellBarVariant.ScanBeside, ThemeMode.DARK)

    @Test
    fun twoRowsLight() = assertPill("two_light", TwoRowConfig, ShellBarVariant.ScanAboveTwoRows, ThemeMode.LIGHT)

    @Test
    fun twoRowsDark() = assertPill("two_dark", TwoRowConfig, ShellBarVariant.ScanAboveTwoRows, ThemeMode.DARK)

    private fun assertPill(name: String, config: ShellConfig, expected: ShellBarVariant, mode: ThemeMode) {
        val scene = ShellScene().apply { themeMode = mode }
        scene.config.value = config
        composeRule.setContent { ShellOverList(scene) }
        composeRule.waitForIdle()
        assertEquals(name, expected, checkNotNull(scene.anchor.barLayout).variant)

        val pill = composeRule.onNodeWithTag(ShellNavPillTag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val density = composeRule.density.density
        val margin = (24 * density).toInt()
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        val left = (pill.left.toInt() - margin).coerceAtLeast(0)
        val top = (pill.top.toInt() - margin).coerceAtLeast(0)
        val right = (pill.right.toInt() + margin).coerceAtMost(bitmap.width)
        val bottom = (pill.bottom.toInt() + margin).coerceAtMost(bitmap.height)
        if (InstrumentationRegistry.getArguments().getString(SaveArgument) == "true") save(name, Bitmap.createBitmap(bitmap, left, top, right - left, bottom - top))

        fun at(x: Float, y: Float) = Color(bitmap.getPixel(x.toInt(), y.toInt()))
        val page = scene.background
        val inside = at(pill.left + 2 * density, (pill.top + pill.bottom) / 2)
        assertEquals("$name fill is opaque", 1f, inside.alpha, 0f)
        assertNotEquals("$name fill is not the page", page, inside)
        assertNotEquals("$name corner is cut by the shape", inside, at(pill.left + 1, pill.top + 1))
        assertNotEquals("$name shadow lies under the pill", page, at((pill.left + pill.right) / 2, pill.bottom + 2 * density))
    }

    private fun save(name: String, image: Bitmap) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = File(checkNotNull(context.getExternalFilesDir(null)), "pill").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private companion object {
        const val SaveArgument = "savePillCaptures"
        val Polish: Locale = Locale.forLanguageTag("pl")
        val TwoRowConfig = ShellConfig(280.dp, 2f, Polish)
    }
}
