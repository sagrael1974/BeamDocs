package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.layout.BeamLabelledBarLayout
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailRailActionEntry
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailRailActionSpec
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailRailRows
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailDockCapsule
import com.rafaelpaula.beamdocs.documents.ui.detail.components.detailBottomRailShellHeight
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The dock keeps every label. Whatever the locale and the font scale do to the
 * four labels, none of them may disappear — the rail reflows instead. The labels
 * are read from resources, so these tests say the same thing in Polish, German
 * and English.
 */
@RunWith(AndroidJUnit4::class)
class DetailDockLabelsInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val labels: List<String>
        get() = listOf(
            R.string.post_scan_action_share,
            R.string.fill_sign_action_short,
            R.string.post_scan_action_add_reminder,
            R.string.post_scan_action_more
        ).map { composeRule.activity.getString(it) }

    @Test
    fun oneRowShowsEveryLabelSideBySide() {
        composeRule.setContent { DockScene(layout = BeamLabelledBarLayout.SingleRow) }

        labels.forEach { label -> labelNode(label).assertIsDisplayed() }
        assertTrue(
            "Every action shares one row, so the labels overlap vertically",
            labelsShareOneRow()
        )
    }

    @Test
    fun twoRowsKeepEveryLabelAtTheLargestFontScale() {
        composeRule.setContent {
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = LocalDensity.current.density,
                    fontScale = LargestFontScale
                )
            ) {
                DockScene(layout = BeamLabelledBarLayout.TwoRows)
            }
        }

        labels.forEach { label -> labelNode(label).assertIsDisplayed() }
        assertTrue(
            "A reflowed dock stacks its actions, so some labels sit below others",
            !labelsShareOneRow()
        )
    }

    @Test
    fun theReflowedDockIsTallerThanTheRowItReplaces() {
        assertTrue(
            detailBottomRailShellHeight(LargestFontScale, BeamLabelledBarLayout.TwoRows) >
                detailBottomRailShellHeight(LargestFontScale, BeamLabelledBarLayout.SingleRow)
        )
    }

    @Composable
    private fun DockScene(layout: BeamLabelledBarLayout) {
        val icons = listOf(
            BeamIcons.Share,
            BeamIcons.Signature,
            BeamIcons.Reminder,
            BeamIcons.MoreHorizontal
        )
        ScannerAppTheme {
            DetailDockCapsule(
                rowsHeight = detailBottomRailShellHeight(LocalDensity.current.fontScale, layout),
                twoRows = layout != BeamLabelledBarLayout.SingleRow
            ) {
                DetailRailRows(
                    entries = labels.mapIndexed { index, label ->
                        DetailRailActionEntry(
                            spec = DetailRailActionSpec(
                                icon = icons[index],
                                label = label,
                                contentDescription = label
                            )
                        )
                    },
                    layout = layout
                )
            }
        }
    }

    private fun labelNode(label: String) =
        composeRule.onNodeWithText(label, useUnmergedTree = true)

    /**
     * True when every label's vertical range overlaps every other's — which is
     * what one row means, and stays true when one label wraps and its neighbour
     * does not.
     */
    private fun labelsShareOneRow(): Boolean {
        val bounds = labels.map { label ->
            val box = labelNode(label).getUnclippedBoundsInRoot()
            box.top.value to box.bottom.value
        }
        val lowestBottom = bounds.minOf { (_, bottom) -> bottom }
        val highestTop = bounds.maxOf { (top, _) -> top }
        return highestTop < lowestBottom
    }

    private companion object {
        const val LargestFontScale = 2.0f
    }
}
