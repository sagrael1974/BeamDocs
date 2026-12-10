package com.rafaelpaula.beamdocs.navigation

import android.graphics.Bitmap
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * S3-B2c, K2-K4: on the real bottom bar and the real rail the selected tab draws its glyph at the 2.0
 * stroke and an unselected tab at 1.8, for all four tabs, light and dark, at 100 % and 200 % text.
 * The tab's rendered ink is compared with plain renders of the expected vectors (named here, not read
 * from the mapping under test), so a tab that draws the wrong stroke fails. Captures and the K4
 * numbers go to the test app's external files directory; the host pulls them.
 */
@RunWith(AndroidJUnit4::class)
class ActiveTabGlyphStrokeInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val out: File by lazy {
        File(InstrumentationRegistry.getInstrumentation().targetContext.getExternalFilesDir(null), "s3b2c/captures").apply { mkdirs() }
    }

    @Test fun barLight100() = assertTabStrokes(GlyphSurface.Bar, dark = false, scale = 1f)

    @Test fun barDark100() = assertTabStrokes(GlyphSurface.Bar, dark = true, scale = 1f)

    @Test fun barLight200() = assertTabStrokes(GlyphSurface.Bar, dark = false, scale = 2f)

    @Test fun barDark200() = assertTabStrokes(GlyphSurface.Bar, dark = true, scale = 2f)

    @Test fun railLight100() = assertTabStrokes(GlyphSurface.Rail, dark = false, scale = 1f)

    @Test fun railDark100() = assertTabStrokes(GlyphSurface.Rail, dark = true, scale = 1f)

    @Test fun railLight200() = assertTabStrokes(GlyphSurface.Rail, dark = false, scale = 2f)

    @Test fun railDark200() = assertTabStrokes(GlyphSurface.Rail, dark = true, scale = 2f)

    private fun assertTabStrokes(surface: GlyphSurface, dark: Boolean, scale: Float) {
        val host = GlyphHost(surface, dark, scale)
        composeRule.setContent { host.Content() }
        val name = "${surface.name.lowercase()}_${if (dark) "dark" else "light"}_${(scale * 100).roundToInt()}"
        val surfaceTag = if (surface == GlyphSurface.Bar) ShellNavPillTag else NavigationRailTag
        val iconSize: Dp = if (surface == GlyphSurface.Bar) BeamUi.shellNavIconSize else BeamUi.bottomNavIconSize
        val side = with(composeRule.density) { iconSize.roundToPx() } + 2 * Margin
        val selectedInk = mutableMapOf<BottomDestination, GlyphInk>()
        val unselectedInk = mutableMapOf<BottomDestination, MutableList<GlyphInk>>()
        val report = StringBuilder("# $name\n")

        bottomDestinations.forEach { destination ->
            host.select(destination)
            composeRule.waitForIdle()
            val tabs = accessibleTabsInOrder()
            assertEquals("$name tabs", 4, tabs.size)
            tabs.forEachIndexed { index, tab ->
                assertEquals("$name tab $index selected", index == destination.ordinal, tab.config.getOrNull(SemanticsProperties.Selected) == true)
            }
            val origin = accessible(surfaceTag).boundsInRoot
            val bitmap = composeRule.onNodeWithTag(surfaceTag, useUnmergedTree = true).captureToImage().asAndroidBitmap()
            val indicator = accessible(BottomNavIndicatorTag).boundsInRoot
            val selectedTab = tabs[destination.ordinal].boundsInRoot
            val dx = indicator.center.x - selectedTab.left
            val dy = indicator.center.y - selectedTab.top
            selectedInk[destination] = measureInk(bitmap, indicator.center.x - origin.left, indicator.center.y - origin.top, side)
            bottomDestinations.filter { it != destination }.forEach { other ->
                val tab = tabs[other.ordinal].boundsInRoot
                unselectedInk.getOrPut(other) { mutableListOf() }
                    .add(measureInk(bitmap, tab.left + dx - origin.left, tab.top + dy - origin.top, side))
            }
            if (destination == BottomDestination.Folders || destination == BottomDestination.DueDates) {
                val label = if (destination == BottomDestination.Folders) "dokumenty" else "terminy"
                val shot = composeRule.onNodeWithTag(captureTag(surface), useUnmergedTree = true).captureToImage().asAndroidBitmap()
                save(shot, "${name}_$label")
            }
        }

        val refs = mutableMapOf<ImageVector, Double>()
        fun reference(vector: ImageVector): Double = refs.getOrPut(vector) {
            host.reference.value = GlyphReference(vector, iconSize)
            composeRule.waitForIdle()
            val bitmap = composeRule.onNodeWithTag(GlyphReferenceTag).captureToImage().asAndroidBitmap()
            measureInk(bitmap, bitmap.width / 2f, bitmap.height / 2f, minOf(bitmap.width, bitmap.height)).coverage
        }

        bottomDestinations.forEach { destination ->
            val plain = reference(plainGlyph(destination))
            val active = reference(activeGlyph(destination))
            val sel = selectedInk.getValue(destination).coverage
            report.append("${destination.name}: selected ${fmt(sel)} vs 2.0 ${fmt(active)} / 1.8 ${fmt(plain)}\n")
            assertCloserTo("$name ${destination.name} selected", sel, active, plain)
            unselectedInk.getValue(destination).forEach { ink ->
                report.append("${destination.name}: unselected ${fmt(ink.coverage)} vs 1.8 ${fmt(plain)} / 2.0 ${fmt(active)}\n")
                assertCloserTo("$name ${destination.name} unselected", ink.coverage, plain, active)
            }
        }
        if (name == "bar_light_100") {
            bottomDestinations.forEach { d ->
                val ink = selectedInk.getValue(d)
                report.append("K4 ${d.name}: ink box height ${ink.boxHeightPx} px, centre offset ${"%.2f".format(ink.centreOffsetPx)} px (+ is below the icon box centre)\n")
            }
        }
        File(out, "$name.txt").writeText(report.toString())
        Log.i("S3B2C", report.toString())
    }

    /** The glyph's ink is within 4 % of [expected] and closer to it than to [other]. */
    private fun assertCloserTo(case: String, actual: Double, expected: Double, other: Double) {
        assertTrue("$case: ink ${fmt(actual)} is not within 4% of ${fmt(expected)} (other stroke ${fmt(other)})", abs(actual / expected - 1) < 0.04)
        assertTrue("$case: ink ${fmt(actual)} is nearer ${fmt(other)} than ${fmt(expected)}", abs(actual - expected) < abs(actual - other))
    }

    private fun fmt(value: Double) = "%.1f".format(value)

    private fun plainGlyph(d: BottomDestination): ImageVector = when (d) {
        BottomDestination.Start -> BeamIcons.Home
        BottomDestination.Folders -> BeamIcons.Document
        BottomDestination.DueDates -> BeamIcons.DueDate
        BottomDestination.Settings -> BeamIcons.Settings
    }

    private fun activeGlyph(d: BottomDestination): ImageVector = when (d) {
        BottomDestination.Start -> BeamIcons.HomeActive
        BottomDestination.Folders -> BeamIcons.DocumentActive
        BottomDestination.DueDates -> BeamIcons.DueDateActive
        BottomDestination.Settings -> BeamIcons.SettingsActive
    }

    private fun captureTag(surface: GlyphSurface) = if (surface == GlyphSurface.Bar) BottomShellTag else NavigationRailTag

    private fun accessible(tag: String): SemanticsNode =
        composeRule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().single { it.isAccessible() }

    private fun accessibleTabsInOrder(): List<SemanticsNode> =
        composeRule.onAllNodes(SemanticsMatcher("tab") { it.config.getOrNull(SemanticsProperties.Role) == Role.Tab })
            .fetchSemanticsNodes()
            .filter { it.isAccessible() }
            .sortedWith(compareBy({ it.boundsInRoot.top.roundToInt() }, { it.boundsInRoot.left }))

    private fun save(bitmap: Bitmap, name: String) {
        FileOutputStream(File(out, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private companion object {
        const val Margin = 3
    }
}
