package com.rafaelpaula.beamdocs.settings.ui

import android.content.res.Configuration
import android.graphics.Bitmap
import android.util.DisplayMetrics
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.toSize
import androidx.test.espresso.Espresso.pressBack
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The signature source sheet as it opens from the real screen (`opcje-b-subpages`, P3-AC3): three
 * options as equal tiles, or as full-width rows when a label does not fit its tile, and every one of
 * them reachable in a 360 dp window at twice the font size.
 *
 * The sheet is its own window and reads its size, font scale and language from the activity's
 * resources, so each case sets those of this one activity; the device's settings stay as they are.
 */
@RunWith(AndroidJUnit4::class)
class SignatureSourceSheetLookInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = SettingsBScene(composeRule)
    private var original: Pair<Configuration, DisplayMetrics>? = null
    private var density = 0f

    @After
    fun restoreResources() {
        val (configuration, metrics) = original ?: return
        @Suppress("DEPRECATION")
        composeRule.runOnUiThread { composeRule.activity.resources.updateConfiguration(configuration, metrics) }
    }

    @Test fun polishTiles() = sheet("pl", 1f, tiles = true, replacing = false)
    @Test fun polishTilesAt150() = sheet("pl", 1.5f, tiles = true, replacing = false)
    @Test fun polishRowsAt200Add() = sheet("pl", 2f, tiles = false, replacing = false)
    @Test fun polishRowsAt200Replace() = sheet("pl", 2f, tiles = false, replacing = true)
    @Test fun germanTiles() = sheet("de", 1f, tiles = true, replacing = false)
    @Test fun germanRowsAt150() = sheet("de", 1.5f, tiles = false, replacing = false)
    @Test fun germanRowsAt200Add() = sheet("de", 2f, tiles = false, replacing = false)
    @Test fun germanRowsAt200Replace() = sheet("de", 2f, tiles = false, replacing = true)

    private fun sheet(locale: String, scale: Float, tiles: Boolean, replacing: Boolean) {
        val label = "sheet $locale x$scale ${if (replacing) "replace" else "add"}"
        val title = open(locale, scale, replacing)
        val root = composeRule.onNode(isRoot() and hasAnyDescendant(hasText(title))).fetchSemanticsNode()
        assertEquals("$label window width", 360f, root.size.width / density, 0.5f)

        val nodes = composeRule.onAllNodes(IsButton and hasAnyAncestor(isRoot() and hasAnyDescendant(hasText(title)))).fetchSemanticsNodes()
            .sortedWith(compareBy({ it.positionInRoot.y }, { it.positionInRoot.x }))
        assertEquals("$label buttons in order", OPTIONS.map { scene.string(it) }, nodes.map { it.textValue() })
        nodes.forEach { assertNull("$label named by its label only", it.config.getOrNull(SemanticsProperties.ContentDescription)) }

        val boxes = nodes.map { it.unclipped() }
        val content = 360 * density - 2 * boxes.first().left
        val texts = OPTIONS.map { textNode(it) }
        val widest = texts.maxOf { node ->
            val input = node.textLayout().layoutInput
            assertEquals("$label laid out at the scale", scale, input.density.fontScale)
            TextMeasurer(input.fontFamilyResolver, input.density, input.layoutDirection).measure(input.text, input.style).size.width
        }
        // Three tiles, 10 dp apart, 8 dp beside each label; production keeps one dp more for rounding.
        val slack = (content - 20 * density) / 3 - 16 * density - widest
        Log.i(TAG, "$label window ${root.size} px, options ${boxes.map { it.dp() }}, slack ${slack / density} dp")
        assertTrue("$label is no clear case: $slack px", slack < 0f || slack > density + 1f)
        assertEquals("$label tiles while every label fits", slack > 0f, tiles)
        val minimum = 48 * density - 0.5f
        nodes.forEach { assertTrue("$label ${it.textValue()} ${it.size}", it.size.width >= minimum && it.size.height >= minimum) }
        boxes.forEach { assertEquals("$label equal widths", boxes.first().width, it.width, 1.5f) }
        texts.forEach { assertNull("$label cut", it.textCut()) }
        if (tiles) {
            boxes.forEach { assertEquals("$label one row", boxes.first().top, it.top, 1f) }
            boxes.zipWithNext { a, b -> assertEquals("$label gap", 10 * density, b.left - a.right, 2f) }
            texts.forEach { assertEquals("$label one line", 1, it.textLayout().lineCount) }
        } else {
            boxes.forEach { assertEquals("$label full width", content, it.width, 1f) }
            boxes.zipWithNext { a, b -> assertEquals("$label gap", 10 * density, b.top - a.bottom, 2f) }
        }

        // On opening, or after scrolling to it: the whole option is inside the window.
        OPTIONS.forEach { id ->
            val window = Rect(0f, -0.5f, root.size.width + 0.5f, root.size.height + 0.5f)
            fun inside() = option(id).fetchSemanticsNode().unclipped().let {
                it.top >= window.top && it.bottom <= window.bottom && it.left >= window.left && it.right <= window.right
            }
            val onOpening = inside()
            if (!onOpening) {
                option(id).performScrollTo()
                composeRule.waitForIdle()
            }
            Log.i(TAG, "$label ${name(id)} inside the window on opening $onOpening, now ${inside()}")
            assertTrue("$label ${name(id)} ${option(id).fetchSemanticsNode().unclipped()} not reachable in $window", inside())
        }
    }

    /** Closing the sheet is not choosing a source: no drawing surface opens behind it. */
    @Test
    fun closingTheSheetOpensNoDrawingSurface() {
        val title = open("pl", 1f, replacing = true)
        pressBack()
        composeRule.waitForIdle()
        composeRule.onAllNodes(hasText(title)).assertCountEquals(0)
        assertEquals("drawing surfaces after closing", 0, scene.drawingsOpened)

        // The counter is live: the draw option does open it.
        composeRule.onNode(hasText(scene.string(R.string.settings_replace_signature)) and hasClickAction()).performClick()
        option(R.string.signature_draw).performClick()
        composeRule.waitForIdle()
        assertEquals("drawing surfaces after choosing to draw", 1, scene.drawingsOpened)
    }

    /** Opens the sheet with the screen's own button in a 360 dp window; returns its title. */
    private fun open(locale: String, scale: Float, replacing: Boolean): String {
        configure(locale, scale)
        scene.fontScale = scale
        scene.show { scene.Signature(if (replacing) SIGNATURE else null) }
        val button = if (replacing) R.string.settings_replace_signature else R.string.settings_add_signature
        composeRule.onNode(hasText(scene.string(button)) and hasClickAction()).performScrollTo().performClick()
        composeRule.waitForIdle()
        return scene.string(if (replacing) R.string.settings_signature_replace_title else R.string.settings_signature_add_title)
    }

    @Suppress("DEPRECATION")
    private fun configure(locale: String, scale: Float) = composeRule.runOnUiThread {
        val resources = composeRule.activity.resources
        val metrics = DisplayMetrics().apply { setTo(resources.displayMetrics) }
        original = Configuration(resources.configuration) to DisplayMetrics().apply { setTo(metrics) }
        val dpi = metrics.widthPixels * 160 / 360
        density = dpi / 160f
        metrics.densityDpi = dpi
        metrics.density = density
        metrics.scaledDensity = density * scale
        val configuration = Configuration(resources.configuration).apply {
            densityDpi = dpi
            fontScale = scale
            setLocale(Locale.forLanguageTag(locale))
            screenWidthDp = 360
            screenHeightDp = (metrics.heightPixels / density).toInt()
            smallestScreenWidthDp = 360
        }
        resources.updateConfiguration(configuration, metrics)
    }

    private fun option(id: Int) = composeRule.onNode(hasText(scene.string(id)) and hasClickAction())
    private fun textNode(id: Int): SemanticsNode =
        composeRule.onNode(hasText(scene.string(id)) and HasTextLayout, useUnmergedTree = true).fetchSemanticsNode()

    private fun name(id: Int) = composeRule.activity.resources.getResourceEntryName(id)
    private fun SemanticsNode.unclipped() = Rect(positionInRoot, size.toSize())
    private fun Rect.dp() = "[%.1f,%.1f %.1fx%.1f]".format(left / density, top / density, width / density, height / density)

    private companion object {
        const val TAG = "SubpageB"
        val OPTIONS = listOf(R.string.signature_draw, R.string.scan_signature, R.string.pick_signature)
        val IsButton = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button) and hasClickAction()

        /** A blank synthetic signature: the sheet never shows it. */
        val SIGNATURE: Bitmap = Bitmap.createBitmap(300, 100, Bitmap.Config.ARGB_8888)
    }
}
