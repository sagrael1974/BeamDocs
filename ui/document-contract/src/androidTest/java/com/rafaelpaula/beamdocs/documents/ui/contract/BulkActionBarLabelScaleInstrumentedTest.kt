package com.rafaelpaula.beamdocs.documents.ui.contract

import android.os.Build
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * AC2 of slice 2.3b (`docs/design.md` -> Large font, `navigation-labels`): the selection bar's
 * labels (B `label-medium`, 13/18) grow with the system font scale up to 1.3x of their pixels at
 * 100% and no further. At each scale the rendered size is min(the system's own conversion of 13 sp,
 * 1.3 x the size at 100%) and the line height min(the conversion of 18 sp, 1.3 x its value at 100%),
 * within 0.5 px; non-linear scaling (API 34+) may stay below 1.3x. Run on API 37 and API 33.
 */
@RunWith(AndroidJUnit4::class)
class BulkActionBarLabelScaleInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val fontScale = mutableFloatStateOf(1f)

    @Test
    fun labelsGrowWithTheFontScaleUpToOnePointThreeTimes() {
        composeRule.setContent {
            ShellBarHost(fontScale = fontScale.floatValue, language = "pl") {
                BulkActionBar(onMoveClick = {}, onShareClick = {}, onDeleteClick = {}, modifier = Modifier.width(412.dp))
            }
        }
        val label = shellBarContext(composeRule.activity, 1f, "pl").getString(R.string.bulk_action_share)
        val rendered = listOf(1f, 1.3f, 2f).associateWith { scale ->
            composeRule.runOnIdle { fontScale.floatValue = scale }
            composeRule.waitForIdle()
            val layout = composeRule.onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode().renderedTextLayout()
            val style = layout.layoutInput.style
            with(layout.layoutInput.density) { style.fontSize.toPx() to style.lineHeight.toPx() }
        }
        val natural = listOf(1f, 1.3f, 2f).associateWith { scale ->
            val density = Density(shellBarContext(composeRule.activity, scale, "pl"))
            with(density) { 13.sp.toPx() to 18.sp.toPx() }
        }
        Log.i("BulkActionBarLabelScale", "API ${Build.VERSION.SDK_INT}: rendered $rendered natural $natural")
        val (baseSize, baseLine) = rendered.getValue(1f)
        assertTrue("13 sp at 100%: $baseSize", abs(baseSize - natural.getValue(1f).first) <= Tolerance)
        rendered.forEach { (scale, value) ->
            val (size, line) = value
            val expectedSize = minOf(natural.getValue(scale).first, baseSize * 1.3f)
            val expectedLine = minOf(natural.getValue(scale).second, baseLine * 1.3f)
            assertTrue("$scale size $size, expected $expectedSize", abs(size - expectedSize) <= Tolerance)
            assertTrue("$scale line height $line, expected $expectedLine", abs(line - expectedLine) <= Tolerance)
        }
        assertTrue("grows at 1.3: $rendered", rendered.getValue(1.3f).first > baseSize + Tolerance)
    }

    private companion object {
        const val Tolerance = 0.5f
    }
}
