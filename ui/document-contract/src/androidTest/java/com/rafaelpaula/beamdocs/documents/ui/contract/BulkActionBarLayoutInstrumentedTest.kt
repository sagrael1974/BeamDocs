package com.rafaelpaula.beamdocs.documents.ui.contract

import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * AC1(b) of slice 2.3b: across 412/360/320/280 dp x 1.0/1.3/1.5/2.0 x PL/DE the bar in Redesign B
 * takes the layout the pure rule ([bulkActionLayoutFor], pinned by `BulkActionBarLayoutTest`) gives
 * for the words measured here in the style the labels rendered with - not the bar's own
 * measurement - and in either layout no label overflows, ellipsizes or leaves its button, every
 * target is at least 48 x 48 dp, columns are equal and 6 dp apart, rows span the pill's inside.
 * PL 412/1.0 must be columns and DE 280/2.0 rows; the other results go to `docs/design.md`.
 */
@RunWith(AndroidJUnit4::class)
class BulkActionBarLayoutInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private data class Case(val language: String, val width: Dp, val fontScale: Float) {
        override fun toString() = "$language ${width.value.toInt()}/$fontScale"
    }

    private val case = mutableStateOf(Case("pl", 412.dp, 1f))

    @Test
    fun everyWidthScaleAndLanguageTakesTheRuleLayoutWithoutCuttingALabel() {
        composeRule.setContent {
            val current = case.value
            ShellBarHost(fontScale = current.fontScale, language = current.language) {
                BulkActionBar(onMoveClick = {}, onShareClick = {}, onDeleteClick = {}, modifier = Modifier.width(current.width))
            }
        }
        val results = mutableMapOf<Case, BulkActionLayout>()
        for (language in listOf("pl", "de")) for (width in listOf(412, 360, 320, 280)) for (scale in listOf(1f, 1.3f, 1.5f, 2f)) {
            val current = Case(language, width.dp, scale)
            composeRule.runOnIdle { case.value = current }
            composeRule.waitForIdle()
            results[current] = check(current)
        }
        Log.i("BulkActionBarLayout", results.entries.joinToString { "${it.key}=${it.value}" })
        assertEquals(BulkActionLayout.ThreeColumns, results.getValue(Case("pl", 412.dp, 1f)))
        assertEquals(BulkActionLayout.ThreeRows, results.getValue(Case("de", 280.dp, 2f)))
    }

    private fun check(case: Case): BulkActionLayout {
        val context = shellBarContext(composeRule.activity, case.fontScale, case.language)
        val actions = listOf(
            R.string.cd_bulk_share to R.string.bulk_action_share,
            R.string.bulk_action_move to R.string.bulk_action_move_short,
            R.string.cd_bulk_more to R.string.bulk_action_more
        ).map { (name, label) -> context.getString(name) to context.getString(label) }
        val labelNodes = actions.map { (_, label) ->
            composeRule.onAllNodes(hasText(label), useUnmergedTree = true).fetchSemanticsNodes().single()
        }
        val layouts = labelNodes.map { it.renderedTextLayout() }
        val input = layouts.first().layoutInput
        val measurer = TextMeasurer(input.fontFamilyResolver, input.density, input.layoutDirection)
        val density = input.density
        val minimumWidths = actions.map { (_, label) ->
            val widest = label.split(' ').filter { it.isNotBlank() }.maxOf { word ->
                measurer.measure(AnnotatedString(word), style = input.style, maxLines = 1, softWrap = false).size.width
            }
            with(density) { widest.toDp() } + 8.dp
        }
        val expected = bulkActionLayoutFor(availableWidth = case.width - 24.dp - 16.dp, minimumLabelWidths = minimumWidths, actionGap = 6.dp)

        val buttons = actions.map { (name, _) ->
            composeRule.onAllNodes(hasContentDescription(name)).fetchSemanticsNodes().single()
        }
        val tops = buttons.map { it.boundsInRoot.top }
        val rendered = if (tops.all { abs(it - tops.first()) < 1f }) BulkActionLayout.ThreeColumns else BulkActionLayout.ThreeRows
        assertEquals("$case layout (words $minimumWidths)", expected, rendered)

        val minTarget = with(density) { 48.dp.toPx() } - 0.5f
        buttons.zip(layouts).zip(labelNodes).forEach { (pair, labelNode) ->
            val (button, layout) = pair
            val label = layout.layoutInput.text.text
            assertTrue("$case $label target ${button.size}", button.size.width >= minTarget && button.size.height >= minTarget)
            // didOverflowWidth compares with the paragraph laid out at the maximum width, not with the
            // wrapped text, so each line's glyphs are checked against the label's own width instead.
            (0 until layout.lineCount).forEach { line ->
                val glyphs = layout.getLineRight(line) - layout.getLineLeft(line)
                assertTrue("$case $label line $line $glyphs px wider than ${layout.size.width}", glyphs <= layout.size.width + 1f)
            }
            assertFalse("$case $label overflows its height", layout.didOverflowHeight)
            (0 until layout.lineCount).forEach { line ->
                assertFalse("$case $label ellipsized", layout.isLineEllipsized(line))
            }
            assertTrue("$case $label ends past its button", labelNode.boundsInRoot.right <= button.boundsInRoot.right + 1f)
            assertTrue("$case $label starts before its button", labelNode.boundsInRoot.left >= button.boundsInRoot.left - 1f)
        }

        val pill = composeRule.onNodeWithTag(SelectionBarPillTag).fetchSemanticsNode().boundsInRoot
        val padding = with(density) { 8.dp.toPx() }
        val gap = with(density) { 6.dp.toPx() }
        if (rendered == BulkActionLayout.ThreeColumns) {
            val widths = buttons.map { it.boundsInRoot.width }
            assertTrue("$case equal columns $widths", widths.all { abs(it - widths.first()) <= 1f })
            buttons.zipWithNext().forEach { (a, b) ->
                assertEquals("$case column gap", gap, b.boundsInRoot.left - a.boundsInRoot.right, 1f)
            }
            assertEquals("$case first column start", pill.left + padding, buttons.first().boundsInRoot.left, 1f)
            assertEquals("$case last column end", pill.right - padding, buttons.last().boundsInRoot.right, 1f)
        } else {
            buttons.forEach { button ->
                assertEquals("$case row start", pill.left + padding, button.boundsInRoot.left, 1f)
                assertEquals("$case row end", pill.right - padding, button.boundsInRoot.right, 1f)
            }
        }
        return rendered
    }
}
