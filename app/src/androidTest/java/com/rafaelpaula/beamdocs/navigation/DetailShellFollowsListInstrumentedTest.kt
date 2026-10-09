package com.rafaelpaula.beamdocs.navigation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The tabs travel with the list under Detail (2026-10-09): leaving, they slide left
 * with it and keep the selected tab; returning over a leaving Detail they are drawn
 * before they take a tap.
 */
@RunWith(AndroidJUnit4::class)
class DetailShellFollowsListInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var shown by mutableStateOf(true)
    private var enabled by mutableStateOf(true)
    private var selected by mutableStateOf<BottomDestination?>(BottomDestination.Start)
    private val taps = mutableIntStateOf(0)

    private fun startTab() =
        composeRule.onNodeWithText(composeRule.activity.getString(BottomDestination.Start.labelRes))

    private fun startTabBounds(): DpRect = startTab().getUnclippedBoundsInRoot()

    @Test
    fun leavingTabsSlideLeftWithTheListAndKeepTheirSelection() {
        setSlot()
        val before = startTabBounds()

        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle {
            shown = false
            enabled = false
            selected = null
        }
        composeRule.mainClock.advanceTimeBy(DocumentDetailTransitionMillis / 2L)

        val during = startTabBounds()
        assertTrue("moved left: $before -> $during", during.left < before.left - 8.dp)
        assertEquals("stays on its row", before.top.value, during.top.value, 0.5f)
        startTab().assertIsSelected()
    }

    @Test
    fun returningTabsAreDrawnBeforeTheyTakeATap() {
        shown = false
        enabled = false
        selected = null
        setSlot()

        composeRule.runOnIdle {
            shown = true
            selected = BottomDestination.Start
        }
        composeRule.waitForIdle()
        startTab().performClick()
        composeRule.runOnIdle { assertEquals("a tap over a leaving Detail", 0, taps.intValue) }

        composeRule.runOnIdle { enabled = true }
        startTab().performClick()
        composeRule.runOnIdle { assertEquals("a tap once Detail has gone", 1, taps.intValue) }
    }

    private fun setSlot() {
        composeRule.setContent {
            ScannerAppTheme {
                BottomShellSlot(
                    selectedDestination = selected,
                    selectionChrome = null,
                    normalShellVisible = shown,
                    enabled = enabled,
                    onDestinationClick = { taps.intValue += 1 },
                    followsDetail = DocumentDetailMotion(reducedMotion = false, shiftPx = ShiftPx)
                )
            }
        }
        composeRule.waitForIdle()
    }
}

private const val ShiftPx = 120
