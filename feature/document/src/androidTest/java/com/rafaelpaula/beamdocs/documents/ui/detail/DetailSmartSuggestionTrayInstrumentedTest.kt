package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartPresentation
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailSmartSuggestionTray
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailSmartTrayRiseDelayMillis
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailSmartTrayRiseDistance
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailSmartTrayTestTag
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Smart card fades in with a short rise once the Detail entry has settled, opens the review
 * as one button, and a restored screen shows it in place instead of rising a second time.
 * A fading node counts as displayed, so the rise is read from the card's position.
 * Assumes system animations are on: reduced motion skips the rise.
 */
@RunWith(AndroidJUnit4::class)
class DetailSmartSuggestionTrayInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val tray get() = composeRule.onNodeWithTag(DetailSmartTrayTestTag, useUnmergedTree = true)

    private fun trayTop(): Float = tray.fetchSemanticsNode().boundsInRoot.top

    private fun riseDistancePx(): Float = with(composeRule.density) { DetailSmartTrayRiseDistance.toPx() }

    @Test
    fun theCardWaitsForTheEntryAndThenRisesIntoPlace() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent { TrayScene(onReview = {}) }
        composeRule.mainClock.advanceTimeByFrame()
        val startTop = trayTop()

        composeRule.mainClock.advanceTimeBy(DetailSmartTrayRiseDelayMillis - FrameSlackMillis)
        assertEquals(startTop, trayTop(), PositionTolerancePx)

        composeRule.mainClock.advanceTimeBy(FrameSlackMillis * 4 + BeamMotion.durationStandard)
        tray.assertIsDisplayed()
        assertEquals(startTop - riseDistancePx(), trayTop(), PositionTolerancePx)
    }

    @Test
    fun theWholeTrayIsTheOneReviewButton() {
        var reviews = 0
        composeRule.setContent { TrayScene(onReview = { reviews++ }) }
        composeRule.waitForIdle()

        assertEquals(1, composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes().size)
        tray.performClick()
        assertEquals(1, reviews)
    }

    /**
     * Saves and restores through an explicit registry rather than `StateRestorationTester`:
     * that one disposes on a frame, so with the clock held - which is what makes a replayed
     * rise visible - it never actually tears the tray down.
     */
    @Test
    fun aRestoredScreenShowsTheTrayInPlace() {
        var registry by mutableStateOf(SaveableStateRegistry(restoredValues = null) { true })
        var shown by mutableStateOf(true)
        composeRule.setContent {
            CompositionLocalProvider(LocalSaveableStateRegistry provides registry) {
                if (shown) TrayScene(onReview = {})
            }
        }
        composeRule.waitForIdle()
        val settledTop = trayTop()

        val saved = composeRule.runOnIdle { registry.performSave() }
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle { shown = false }
        composeRule.mainClock.advanceTimeByFrame()
        tray.assertDoesNotExist()

        composeRule.runOnIdle {
            registry = SaveableStateRegistry(restoredValues = saved) { true }
            shown = true
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeByFrame()

        tray.assertIsDisplayed()
        assertEquals(settledTop, trayTop(), PositionTolerancePx)
    }

    @Composable
    private fun TrayScene(onReview: () -> Unit) {
        ScannerAppTheme {
            DetailSmartSuggestionTray(
                documentId = DOCUMENT_ID,
                presentation = SmartPresentation.ApplyFolder(FOLDER_NAME),
                onReview = onReview
            )
        }
    }

    private companion object {
        const val DOCUMENT_ID = 7L
        const val FOLDER_NAME = "Belege"
        const val FrameSlackMillis = 32L
        const val PositionTolerancePx = 0.5f
    }
}
