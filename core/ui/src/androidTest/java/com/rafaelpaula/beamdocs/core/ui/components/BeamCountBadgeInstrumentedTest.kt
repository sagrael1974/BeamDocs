package com.rafaelpaula.beamdocs.core.ui.components

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamCountBadgeTokens
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BeamCountBadgeInstrumentedTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun fullCountsKeepTheirShapeAndTextAtEveryScaleInBothThemes() {
        val scene = mutableStateOf(ThemeMode.LIGHT to 1f)
        composeRule.setContent {
            val (theme, scale) = scene.value
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, scale)) {
                ScannerAppTheme(themeMode = theme) {
                    Column(
                        modifier = Modifier.background(BeamColors.current.bg).testTag("badge-scene"),
                        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
                    ) {
                        counts.forEach { count ->
                            Row(horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)) {
                                BeamCountBadgeVariant.entries.forEach { variant ->
                                    BeamCountBadge(count, variant, Modifier.testTag("$variant-$count"))
                                }
                            }
                        }
                    }
                }
            }
        }
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { theme ->
            listOf(1f, 1.5f, 2f).forEach { scale ->
                composeRule.runOnIdle { scene.value = theme to scale }
                composeRule.waitForIdle()
                counts.forEach { count ->
                    BeamCountBadgeVariant.entries.forEach { variant ->
                        val node = composeRule.onNodeWithTag("$variant-$count")
                        val bounds = node.getUnclippedBoundsInRoot()
                        assertTrue("badge must be at least 28dp", (bounds.bottom - bounds.top) >= BeamCountBadgeTokens.minimumHeight)
                        if (count < 10) {
                            assertEquals((bounds.bottom - bounds.top).value, (bounds.right - bounds.left).value, 0.4f)
                        } else {
                            assertTrue("multi-digit count must be a capsule", (bounds.right - bounds.left) > (bounds.bottom - bounds.top))
                        }
                        val layouts = mutableListOf<TextLayoutResult>()
                        // There are two variants: get the text belonging to this tagged badge instead.
                        val textNode = node.fetchSemanticsNode().children.single()
                        textNode.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
                        val layout = layouts.single()
                        assertEquals(count.toString(), layout.layoutInput.text.text)
                        // TextLayout's fractional paragraph width can report overflow at an integer
                        // pixel boundary. Check every glyph and its painted edge with 1px tolerance.
                        assertTrue(
                            "$variant/$count must fit at $theme/$scale: ${layout.size}",
                            !layout.didOverflowHeight && layout.lineCount == 1 &&
                                !layout.isLineEllipsized(0) &&
                                layout.getLineEnd(0) == count.toString().length &&
                                layout.getLineRight(0) <= layout.size.width + 1f
                        )
                        if (scale > 1f) assertTrue((bounds.bottom - bounds.top) > BeamCountBadgeTokens.minimumHeight)
                    }
                }
                composeRule.onAllNodes(hasClickAction()).assertCountEquals(0)
                val bitmap = composeRule.onNodeWithTag("badge-scene").captureToImage().asAndroidBitmap()
                File(
                    InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")
                        ?: composeRule.activity.cacheDir.path,
                    "badges-$theme-${(scale * 100).toInt()}.png"
                )
                    .outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    private val counts = listOf(1, 9, 10, 60, 1000)
}
