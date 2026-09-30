package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubShortcutTarget
import com.rafaelpaula.beamdocs.documents.ui.list.folders.folderHubShortcutItems
import java.io.File
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FolderHubShortcutRowInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun standardTextKeepsTwoColumnsAtTheBaselineWidth() {
        val language = mutableStateOf("de")
        val shortcuts = folderHubShortcutItems(1, 1, isSearchActive = false)
        composeRule.setContent {
            val config = Configuration(LocalConfiguration.current).apply {
                setLocale(Locale.forLanguageTag(language.value))
            }
            val context = composeRule.activity.createConfigurationContext(config)
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalContext provides context,
                LocalConfiguration provides config,
                LocalDensity provides Density(base.density, 1f)
            ) {
                ScannerAppTheme(themeMode = ThemeMode.DARK) {
                    Box(Modifier.width(379.dp).background(BeamColors.current.bg).testTag("standard-shortcuts")) {
                        FolderHubShortcutRow(shortcuts, onShortcutClick = {})
                    }
                }
            }
        }
        listOf("pl", "de", "en").forEach { locale ->
            composeRule.runOnIdle { language.value = locale }
            composeRule.waitForIdle()
            val config = Configuration(composeRule.activity.resources.configuration).apply {
                setLocale(Locale.forLanguageTag(locale))
            }
            val resources = composeRule.activity.createConfigurationContext(config).resources
            val tiles = listOf(R.string.folders_shortcut_unfiled_title, R.string.folders_shortcut_reminders_title)
                .map { id ->
                    composeRule.onNodeWithContentDescription("${resources.getString(id)}, 1")
                        .getUnclippedBoundsInRoot()
                }
            assertEquals("$locale: standard text must keep one row", tiles[0].top.value, tiles[1].top.value, 0.5f)
            assertTrue("$locale: shortcuts must be side by side", tiles[0].right <= tiles[1].left)
            val countNodes = composeRule.onAllNodes(hasText("1"), useUnmergedTree = true)
            countNodes.assertCountEquals(2)
            tiles.forEachIndexed { index, tile ->
                val number = countNodes[index]
                number.assertIsDisplayed()
                val bounds = number.getUnclippedBoundsInRoot()
                assertTrue("$locale: the full count must stay inside tile $index",
                    bounds.left >= tile.left && bounds.right <= tile.right &&
                        bounds.top >= tile.top && bounds.bottom <= tile.bottom)
            }
            listOf(R.string.folders_shortcut_unfiled_title, R.string.folders_shortcut_reminders_title)
                .forEachIndexed { index, id ->
                    val label = resources.getString(id)
                    val node = composeRule.onNodeWithText(label, useUnmergedTree = true)
                    val layouts = mutableListOf<TextLayoutResult>()
                    node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
                    val layout = layouts.single()
                    assertTrue("$locale: label must remain whole in two columns", !layout.didOverflowHeight)
                    val bounds = node.getUnclippedBoundsInRoot()
                    assertTrue("$locale: label must stay inside tile $index",
                        bounds.left >= tiles[index].left && bounds.right <= tiles[index].right &&
                            bounds.top >= tiles[index].top && bounds.bottom <= tiles[index].bottom)
                }
            val bitmap = composeRule.onNodeWithTag("standard-shortcuts").captureToImage().asAndroidBitmap()
            File(
                InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
                    ?: composeRule.activity.cacheDir.path,
                "shortcuts-$locale-baseline-width.png"
            ).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    private data class Scene(val locale: String, val theme: ThemeMode, val scale: Float)

    @Test
    fun labelsAndFullCountsFitWithOneActionPerTileAcrossTheMatrix() {
        val scene = mutableStateOf(Scene("pl", ThemeMode.LIGHT, 1f))
        val shortcuts = folderHubShortcutItems(1000, 60, isSearchActive = false)
        val clicked = mutableListOf<FolderHubShortcutTarget>()
        composeRule.setContent {
            val current = scene.value
            val base = LocalDensity.current
            val config = Configuration(LocalConfiguration.current).apply {
                setLocale(Locale.forLanguageTag(current.locale))
            }
            val context = composeRule.activity.createConfigurationContext(config)
            CompositionLocalProvider(
                LocalContext provides context,
                LocalConfiguration provides config,
                LocalDensity provides Density(base.density, current.scale)
            ) {
                ScannerAppTheme(themeMode = current.theme) {
                    Box(Modifier.width(288.dp).background(BeamColors.current.bg).testTag("shortcut-scene")) {
                        FolderHubShortcutRow(shortcuts, onShortcutClick = { clicked.add(it) })
                    }
                }
            }
        }
        listOf("pl", "de", "en").forEach { locale ->
            listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { theme ->
                listOf(1f, 1.5f, 2f).forEach { scale ->
                    composeRule.runOnIdle { scene.value = Scene(locale, theme, scale) }
                    composeRule.waitForIdle()
                    val config = Configuration(composeRule.activity.resources.configuration).apply {
                        setLocale(Locale.forLanguageTag(locale))
                    }
                    val resources = composeRule.activity.createConfigurationContext(config).resources
                    val labels = listOf(
                        resources.getString(R.string.folders_shortcut_unfiled_title),
                        resources.getString(R.string.folders_shortcut_reminders_title)
                    )
                    composeRule.onAllNodes(hasClickAction()).assertCountEquals(2)
                    labels.zip(listOf(1000, 60)).forEach { (label, count) ->
                        val tile = composeRule.onNodeWithContentDescription("$label, $count")
                        tile.assertIsDisplayed()
                        val tileBounds = tile.getUnclippedBoundsInRoot()
                        assertTrue("tile needs a 48dp touch target", (tileBounds.bottom - tileBounds.top) >= 48.dp)
                        listOf(label, count.toString()).forEach { text ->
                            val node = composeRule.onNodeWithText(text, useUnmergedTree = true)
                            node.assertIsDisplayed()
                            val bounds = node.getUnclippedBoundsInRoot()
                            assertTrue("$locale/$theme/$scale: '$text' leaves its tile",
                                bounds.left >= tileBounds.left && bounds.right <= tileBounds.right &&
                                    bounds.top >= tileBounds.top && bounds.bottom <= tileBounds.bottom)
                            val layouts = mutableListOf<TextLayoutResult>()
                            node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult]
                                .action?.invoke(layouts)
                            val layout = layouts.single()
                            assertTrue("$locale/$theme/$scale: '$text' clipped",
                                !layout.didOverflowHeight &&
                                    layout.getLineEnd(layout.lineCount - 1) == text.length &&
                                    (0 until layout.lineCount).all { line ->
                                        !layout.isLineEllipsized(line) &&
                                            layout.getLineRight(line) <= layout.size.width + 1f
                                    })
                            // Descendant text is deliberately absent from the accessibility tree.
                            composeRule.onAllNodes(hasText(text)).assertCountEquals(0)
                        }
                        tile.performClick()
                    }
                    val tiles = labels.zip(listOf(1000, 60)).map { (label, count) ->
                        composeRule.onNodeWithContentDescription("$label, $count").getUnclippedBoundsInRoot()
                    }
                    if (scale >= 1.5f) {
                        assertEquals(288f, (tiles[0].right - tiles[0].left).value, 0.5f)
                        assertEquals(288f, (tiles[1].right - tiles[1].left).value, 0.5f)
                        assertTrue("large text must stack tiles", tiles[1].top >= tiles[0].bottom)
                    } else {
                        // FlowRow can wrap earlier when a narrow viewport or full count needs it.
                        assertTrue("unfiled stays before reminders",
                            tiles[0].right <= tiles[1].left || tiles[1].top >= tiles[0].bottom)
                    }
                    val bitmap = composeRule.onNodeWithTag("shortcut-scene").captureToImage().asAndroidBitmap()
                    File(
                        InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
                            ?: composeRule.activity.cacheDir.path,
                        "shortcuts-$locale-$theme-${(scale * 100).toInt()}.png"
                    )
                        .outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
            }
        }
        assertEquals(List(18) { shortcuts.map { it.target } }.flatten(), clicked)
    }
}
