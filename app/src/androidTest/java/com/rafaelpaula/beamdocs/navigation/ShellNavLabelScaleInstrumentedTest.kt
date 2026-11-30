package com.rafaelpaula.beamdocs.navigation

import android.os.Build
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * AC2 of slice 2.3a (`docs/design.md` -> Large font): the pill's tab labels grow with the system
 * font scale up to 1.3x of their size at 100% and no further, on linear (API 33) and non-linear
 * (API 34+) font scaling alike, and the label with its line height stays inside the pill. Measured
 * from the text layout the label rendered with.
 */
@RunWith(AndroidJUnit4::class)
class ShellNavLabelScaleInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val scene = ShellScene()

    @Test
    fun labelsGrowWithTheFontScaleUpToOnePointThreeTimes() {
        composeRule.setContent { ShellOverList(scene) }
        val sizes = listOf(1f, 1.3f, 2f).associateWith { scale ->
            composeRule.runOnIdle { scene.config.value = ShellConfig(fontScale = scale) }
            composeRule.waitForIdle()
            val pill = composeRule.onNodeWithTag(ShellNavPillTag).getUnclippedBoundsInRoot()
            composeRule.onAllNodesWithTag(ShellNavLabelTag, useUnmergedTree = true).fetchSemanticsNodes().map { node ->
                val layout = node.textLayout()
                val px = with(layout.layoutInput.density) { layout.layoutInput.style.fontSize.toPx() }
                with(composeRule.density) {
                    val top = node.boundsInRoot.top.toDp()
                    val bottom = node.boundsInRoot.bottom.toDp()
                    assertTrue("$scale label ${top}..$bottom outside the pill $pill", top >= pill.top - 0.5.dp && bottom <= pill.bottom + 0.5.dp)
                    assertTrue("$scale label cut in height", !layout.didOverflowHeight)
                }
                px
            }.distinct().single()
        }
        val base = sizes.getValue(1f)
        Log.i("ShellNavLabelScale", "API ${Build.VERSION.SDK_INT} density ${composeRule.density.density}: $sizes")
        assertTrue("12 sp at 100%: $base", abs(base - 12f * composeRule.density.density) <= Tolerance)
        assertTrue("grows at 1.3: $sizes", sizes.getValue(1.3f) > base + Tolerance)
        sizes.forEach { (scale, px) ->
            assertTrue("$scale: $px above 1.3 x $base", px <= base * BeamUi.shellNavLabelMaxScale + Tolerance)
        }
        assertTrue(
            "reaches the cap at 2.0: $sizes",
            abs(sizes.getValue(2f) - base * BeamUi.shellNavLabelMaxScale) <= Tolerance
        )
    }

    private companion object {
        const val Tolerance = 0.5f
    }
}
