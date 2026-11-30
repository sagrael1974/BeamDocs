package com.rafaelpaula.beamdocs.navigation

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import java.util.Locale
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * AC1 of slice 2.3a: at 412/360/320/280 dp, font scale 1.0/1.3/1.5/2.0, Polish and German, the
 * measured bar puts Scan beside the pill (A) or above it (B, C; always from 1.5), every label shows
 * on one line inside its tab (two rows of tabs only in C), every tab is a touch target, the
 * indicator is 52 x 30 and Scan a 72 circle, 10 dp beside the pill or 12 dp above a full-width one.
 */
@RunWith(AndroidJUnit4::class)
class BottomNavTabsInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = ShellScene()

    private fun bounds(tag: String): DpRect = composeRule.onNodeWithTag(tag, useUnmergedTree = true).getUnclippedBoundsInRoot()

    @Test
    fun everyWidthScaleAndLanguageKeepsFourFittingTabsAndTheMeasuredScanPlace() {
        scene.config.value = ShellConfig(412.dp, 1f, Polish)
        composeRule.setContent { ShellOverList(scene) }
        val results = linkedMapOf<ShellConfig, ShellBarVariant>()
        listOf(Polish, Locale.GERMAN).forEach { locale ->
            listOf(412.dp, 360.dp, 320.dp, 280.dp).forEach { width ->
                listOf(1f, 1.3f, 1.5f, 2f).forEach { scale ->
                    val config = ShellConfig(width, scale, locale)
                    composeRule.runOnIdle { scene.config.value = config }
                    composeRule.waitForIdle()
                    val variant = checkNotNull(scene.anchor.barLayout).variant
                    results[config] = variant
                    assertCase(config, variant)
                }
            }
        }
        Log.i(MatrixLog, results.entries.joinToString("\n") { (c, v) -> "${c.locale} ${c.width} ${c.fontScale} -> $v" })
        assertEquals(ShellBarVariant.ScanBeside, results[ShellConfig(412.dp, 1f, Polish)])
    }

    @Test
    fun selectingEachTabNeverChangesTheBar() {
        scene.config.value = ShellConfig(360.dp, 1.3f, Polish)
        composeRule.setContent { ShellOverList(scene) }
        composeRule.waitForIdle()
        val layout = scene.anchor.barLayout
        val pill = bounds(ShellNavPillTag)
        bottomDestinations.forEach { destination ->
            composeRule.runOnIdle { scene.selected.value = destination }
            composeRule.waitForIdle()
            assertEquals(destination.name, layout, scene.anchor.barLayout)
            assertEquals(destination.name, pill, bounds(ShellNavPillTag))
        }
    }

    private fun assertCase(config: ShellConfig, variant: ShellBarVariant) {
        val case = "$config -> $variant"
        val width = checkNotNull(config.width)
        if (config.fontScale >= BeamUi.shellLargeTextFontScale) assertNotEquals(case, ShellBarVariant.ScanBeside, variant)
        assertEquals("$case tabs", 4, composeRule.accessibleTabCount())
        assertEquals("$case selected", 1, composeRule.accessibleTabCount(selectedOnly = true))
        composeRule.onAllNodes(SemanticsMatcher("tab") { it.config.getOrNull(SemanticsProperties.Role) == Role.Tab })
            .fetchSemanticsNodes().forEach { tab ->
                with(composeRule.density) {
                    assertTrue("$case tab height", tab.boundsInRoot.height.toDp() >= BeamUi.minTouchTarget - Half)
                    assertTrue("$case tab width", tab.boundsInRoot.width.toDp() >= BeamUi.minTouchTarget - Half)
                }
            }
        val indicator = bounds(BottomNavIndicatorTag)
        assertNear("$case indicator width", BeamUi.shellNavIndicatorWidth, indicator.right - indicator.left)
        assertNear("$case indicator height", BeamUi.shellNavIndicatorHeight, indicator.bottom - indicator.top)
        val pill = bounds(ShellNavPillTag)
        val columns = if (variant == ShellBarVariant.ScanAboveTwoRows) 2 else 4
        val tabWidth = (pill.right - pill.left - BeamUi.shellNavBarPadding * 2) / columns
        val labels = composeRule.onAllNodesWithTag(ShellNavLabelTag, useUnmergedTree = true).fetchSemanticsNodes()
        assertEquals("$case labels", 4, labels.size)
        labels.forEach { node ->
            val text = node.textLayout()
            val lineWidth = (0 until text.lineCount).maxOf { text.getLineRight(it) - text.getLineLeft(it) }
            val label = with(composeRule.density) { node.boundsInRoot.let { DpRect(it.left.toDp(), it.top.toDp(), it.right.toDp(), it.bottom.toDp()) } }
            assertTrue(
                // hasVisualOverflow reports width overflow for centred wrap-content text, so the line
                // widths are measured against the tab below instead.
                "$case label '${text.layoutInput.text}' cut in height: size ${text.size}, lines ${text.lineCount}",
                !text.didOverflowHeight
            )
            assertTrue("$case label ${with(composeRule.density) { lineWidth.toDp() }} wider than its tab $tabWidth", with(composeRule.density) { lineWidth.toDp() } <= tabWidth + Half)
            assertTrue("$case label outside the pill", label.left >= pill.left - Half && label.right <= pill.right + Half)
            if (variant != ShellBarVariant.ScanAboveTwoRows) assertEquals("$case label lines", 1, text.lineCount)
        }
        val scan = composeRule.onNodeWithContentDescription(configuredContext(composeRule.activity, config).getString(CoreUiR.string.cd_scan_fab))
            .getUnclippedBoundsInRoot()
        assertNear("$case Scan width", BeamUi.shellScanFabSize, scan.right - scan.left)
        assertNear("$case Scan height", BeamUi.shellScanFabSize, scan.bottom - scan.top)
        if (variant == ShellBarVariant.ScanBeside) {
            assertNear("$case gap beside the pill", BeamUi.shellBarFabGap, scan.left - pill.right)
            assertNear("$case Scan bottom", pill.bottom, scan.bottom)
            assertNear("$case Scan end", width - BeamUi.shellEdgeMargin, scan.right)
        } else {
            assertNear("$case full-width pill", width - BeamUi.shellEdgeMargin * 2, pill.right - pill.left)
            assertNear("$case Scan above the pill", BeamUi.shellFabAboveBar, pill.top - scan.bottom)
            assertNear("$case Scan end", width - BeamUi.shellFabEndMargin, scan.right)
        }
    }

    private fun assertNear(what: String, expected: Dp, actual: Dp) {
        assertTrue("$what: expected $expected, was $actual", abs((expected - actual).value) <= 1f)
    }

    private companion object {
        val Polish: Locale = Locale.forLanguageTag("pl")
        val Half = 0.5.dp
        const val MatrixLog = "ShellLayoutMatrix"
    }
}
