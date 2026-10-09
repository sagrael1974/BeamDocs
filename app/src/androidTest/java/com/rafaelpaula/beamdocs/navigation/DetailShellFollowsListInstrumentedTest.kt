package com.rafaelpaula.beamdocs.navigation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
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

    @Test
    fun returningScanLooksLiveButStartsNothingUntilItTakesTouch() {
        var touchable by mutableStateOf(false)
        val scans = mutableIntStateOf(0)
        composeRule.setContent {
            ScannerAppTheme {
                Box(Modifier.testTag(ScanTag)) {
                    ShellScanFloatingAction(
                        visible = true,
                        enabled = true,
                        actions = BottomNavActions(
                            onDestinationClick = {},
                            onScanClick = { scans.intValue += 1 },
                            onImportPdfClick = {}
                        ),
                        followsDetail = DocumentDetailMotion(reducedMotion = false, shiftPx = ShiftPx),
                        touchable = touchable
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val returning = composeRule.onNodeWithTag(ScanTag).captureToImage().toPixelMap()

        composeRule.onNodeWithTag(ScanTag).performClick()
        composeRule.runOnIdle { assertEquals("a tap over a leaving Detail", 0, scans.intValue) }

        composeRule.runOnIdle { touchable = true }
        composeRule.waitForIdle()
        val live = composeRule.onNodeWithTag(ScanTag).captureToImage().toPixelMap()
        assertTrue("same look before it takes touch", samePixels(returning, live))

        composeRule.onNodeWithTag(ScanTag).performClick()
        composeRule.runOnIdle { assertEquals("a tap once Detail has gone", 1, scans.intValue) }
    }

    private fun samePixels(a: PixelMap, b: PixelMap): Boolean =
        a.width == b.width && a.height == b.height &&
            (0 until a.width).all { x -> (0 until a.height).all { y -> a[x, y] == b[x, y] } }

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
private const val ScanTag = "scan"
