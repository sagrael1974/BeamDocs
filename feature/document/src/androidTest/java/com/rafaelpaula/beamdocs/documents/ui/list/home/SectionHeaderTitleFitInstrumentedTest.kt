package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.components.BeamSectionActionPresentation
import com.rafaelpaula.beamdocs.core.ui.components.BeamSectionHeader
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * On a 320 dp phone at 130 % font scale the Start header "Ostatnio dodane" was cut to "Ostatnio"
 * beside "Zobacz wszystkie". The shared header must keep the whole title, stacking the action
 * below it when the two do not fit one row, and keep one row when they do.
 */
@RunWith(AndroidJUnit4::class)
class SectionHeaderTitleFitInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun narrowLargeTextHeaderKeepsTheWholeTitle() {
        showHeader(width = NarrowContentWidth, fontScale = 1.3f)

        val title = composeRule.onNodeWithText(Title, useUnmergedTree = true)
        title.assertIsDisplayed()
        assertWhole(title)
        val action = composeRule.onNodeWithText(Action, useUnmergedTree = true)
        assertTrue(
            "the action must sit below the title when they do not fit one row",
            action.getUnclippedBoundsInRoot().top >= title.getUnclippedBoundsInRoot().bottom
        )
    }

    @Test
    fun roomyHeaderKeepsOneRow() {
        showHeader(width = RoomyContentWidth, fontScale = 1f)

        val title = composeRule.onNodeWithText(Title, useUnmergedTree = true)
        assertWhole(title)
        val action = composeRule.onNodeWithText(Action, useUnmergedTree = true)
        assertTrue(
            "title and action must share a row when both fit",
            action.getUnclippedBoundsInRoot().top < title.getUnclippedBoundsInRoot().bottom
        )
    }

    private fun showHeader(width: androidx.compose.ui.unit.Dp, fontScale: Float) {
        composeRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = base.density, fontScale = fontScale)
            ) {
                ScannerAppTheme {
                    Box(modifier = Modifier.width(width)) {
                        BeamSectionHeader(
                            title = Title,
                            actionText = Action,
                            onActionClick = {},
                            actionPresentation = BeamSectionActionPresentation.Link
                        )
                    }
                }
            }
        }
    }

    private fun assertWhole(node: SemanticsNodeInteraction) {
        val layouts = mutableListOf<TextLayoutResult>()
        node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
        val layout = layouts.single()
        val lastLine = layout.lineCount - 1
        val message = "title lines=${layout.lineCount} end=${layout.getLineEnd(lastLine)} " +
            "overflowHeight=${layout.didOverflowHeight} ellipsized=${layout.isLineEllipsized(lastLine)}"
        assertFalse(message, layout.didOverflowHeight)
        assertFalse(message, layout.isLineEllipsized(lastLine))
        assertTrue(message, layout.getLineEnd(lastLine) == Title.length)
    }

    private companion object {
        const val Title = "Ostatnio dodane"
        const val Action = "Zobacz wszystkie"

        // Roughly a 320 dp screen minus 16 dp on each side.
        val NarrowContentWidth = 288.dp
        val RoomyContentWidth = 400.dp
    }
}
