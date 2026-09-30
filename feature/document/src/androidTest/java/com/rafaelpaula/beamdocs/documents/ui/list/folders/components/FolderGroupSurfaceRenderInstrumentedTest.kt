package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.BackgroundDark
import com.rafaelpaula.beamdocs.core.ui.theme.BackgroundLight
import com.rafaelpaula.beamdocs.core.ui.theme.BorderSoftLight
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.core.ui.theme.SurfaceLight
import com.rafaelpaula.beamdocs.core.ui.theme.SurfaceLowDark
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Foldery group is painted row by row, each row drawing its own slice of one outline. What can
 * go wrong only shows in pixels: a line where two rows meet, a gap in a side, a frame around every
 * row, an outline shaved off by the rounded clip, or a hairline in dark mode where none is drawn.
 *
 * The scene runs at a fixed density of 2, so the 0.5 dp outline is exactly one pixel wide and the
 * 16 dp corner radius is 32 px on any device.
 */
@RunWith(AndroidJUnit4::class)
class FolderGroupSurfaceRenderInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun lightGroup_drawsOneContinuousOutlineWithoutSeamsOrInnerFrames() {
        render(ThemeMode.LIGHT, BackgroundLight)
        val group = capture(GROUP)
        val width = group.width
        val height = group.height

        for (y in CornerPx until height - CornerPx) {
            assertOutline(group, 0, y, "left side")
            assertOutline(group, width - 1, y, "right side")
        }
        for (x in CornerPx until width - CornerPx) {
            assertOutline(group, x, 0, "top edge")
            assertOutline(group, x, height - 1, "bottom edge")
        }
        for (y in 2 until height - 2) {
            for (x in 2 until width - 2) {
                val inCorner = (x < CornerPx || x >= width - CornerPx) &&
                    (y < CornerPx || y >= height - CornerPx)
                if (!inCorner) assertColor(group, x, y, SurfaceLight, "inside the group")
            }
        }
        assertCornersRounded(group)

        val single = capture(SINGLE)
        assertOutline(single, 0, single.height / 2, "single left side")
        assertOutline(single, single.width - 1, single.height / 2, "single right side")
        assertOutline(single, single.width / 2, 0, "single top edge")
        assertOutline(single, single.width / 2, single.height - 1, "single bottom edge")
        assertColor(single, single.width / 2, single.height / 2, SurfaceLight, "single inside")
        assertCornersRounded(single)
    }

    @Test
    fun darkGroup_keepsItsTonalFillAndDrawsNoOutline() {
        render(ThemeMode.DARK, BackgroundDark)
        listOf(GROUP, SINGLE).forEach { tag ->
            val pixels = capture(tag)
            for (y in CornerPx until pixels.height - CornerPx) {
                assertColor(pixels, 0, y, SurfaceLowDark, "$tag left side")
                assertColor(pixels, pixels.width - 1, y, SurfaceLowDark, "$tag right side")
            }
            assertColor(pixels, pixels.width / 2, 0, SurfaceLowDark, "$tag top edge")
            assertColor(pixels, pixels.width / 2, pixels.height - 1, SurfaceLowDark, "$tag bottom edge")
        }
    }

    /** `surfaceMuted` is the dark group fill itself, so the folder icon tile used to vanish there. */
    @Test
    fun folderIconTile_standsOffTheGroupFillInBothThemes() {
        val theme = mutableStateOf(ThemeMode.LIGHT)
        composeRule.setContent {
            ScannerAppTheme(themeMode = theme.value) {
                CompositionLocalProvider(LocalDensity provides Density(SceneDensity)) {
                    Box(
                        modifier = Modifier.size(RowWidth, RowHeight).folderGroupSurface(FolderGroupPosition.SINGLE),
                        contentAlignment = Alignment.Center
                    ) {
                        FolderHubFolderIcon(isSystemFolder = false, modifier = Modifier.testTag(ICON))
                    }
                }
            }
        }
        listOf(ThemeMode.LIGHT to SurfaceLight, ThemeMode.DARK to SurfaceLowDark).forEach { (mode, groupFill) ->
            composeRule.runOnIdle { theme.value = mode }
            composeRule.waitForIdle()
            val tile = capture(ICON)
            // Middle of the left edge: inside the rounded tile, clear of the glyph.
            val sample = tile[2, tile.height / 2]
            assertTrue(
                "$mode folder icon tile must differ from the group fill, was $sample",
                sample.distanceTo(groupFill) > Tolerance
            )
        }
    }

    private fun render(themeMode: ThemeMode, canvas: Color) {
        composeRule.setContent {
            ScannerAppTheme(themeMode = themeMode) {
                CompositionLocalProvider(LocalDensity provides Density(SceneDensity)) {
                    Column(modifier = Modifier.background(canvas)) {
                        Column(modifier = Modifier.testTag(GROUP)) {
                            GroupRow(FolderGroupPosition.FIRST)
                            GroupRow(FolderGroupPosition.MIDDLE)
                            GroupRow(FolderGroupPosition.LAST)
                        }
                        Spacer(modifier = Modifier.height(RowHeight))
                        Box(modifier = Modifier.testTag(SINGLE)) {
                            GroupRow(FolderGroupPosition.SINGLE)
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Composable
    private fun GroupRow(position: FolderGroupPosition) {
        Box(modifier = Modifier.size(RowWidth, RowHeight).folderGroupSurface(position))
    }

    private fun capture(tag: String): PixelMap =
        composeRule.onNodeWithTag(tag).captureToImage().toPixelMap()

    /** The outer corner pixel is outside the rounded clip; the arc itself still carries the line. */
    private fun assertCornersRounded(pixels: PixelMap) {
        val last = pixels.width - 1
        val bottom = pixels.height - 1
        listOf(0 to 0, last to 0, 0 to bottom, last to bottom).forEach { (x, y) ->
            assertTrue(
                "corner ($x, $y) must be outside the clip, was ${pixels[x, y]}",
                pixels[x, y].distanceTo(SurfaceLight) > Tolerance
            )
        }
        val diagonal = (CornerPx - (CornerPx - 0.5f) * 0.7071f).toInt()
        listOf(
            diagonal to diagonal,
            last - diagonal to diagonal,
            diagonal to bottom - diagonal,
            last - diagonal to bottom - diagonal
        ).forEach { (x, y) ->
            val nearLine = (-1..1).any { dx ->
                (-1..1).any { dy ->
                    val pixel = pixels[x + dx, y + dy]
                    pixel.distanceTo(BorderSoftLight) < pixel.distanceTo(SurfaceLight)
                }
            }
            assertTrue("the corner arc near ($x, $y) must carry the outline", nearLine)
        }
    }

    private fun assertOutline(pixels: PixelMap, x: Int, y: Int, where: String) {
        val pixel = pixels[x, y]
        assertTrue(
            "$where at ($x, $y) must be the outline, was $pixel",
            pixel.distanceTo(BorderSoftLight) < pixel.distanceTo(SurfaceLight)
        )
    }

    private fun assertColor(pixels: PixelMap, x: Int, y: Int, expected: Color, where: String) {
        val pixel = pixels[x, y]
        assertTrue(
            "$where at ($x, $y) must be $expected, was $pixel",
            pixel.distanceTo(expected) <= Tolerance
        )
    }

    private fun Color.distanceTo(other: Color): Float =
        maxOf(abs(red - other.red), abs(green - other.green), abs(blue - other.blue))

    private companion object {
        const val GROUP = "folder-group"
        const val SINGLE = "folder-single"
        const val ICON = "folder-icon"
        const val SceneDensity = 2f
        const val CornerPx = 32
        const val Tolerance = 0.02f
        val RowWidth = 200.dp
        val RowHeight = 40.dp
    }
}
