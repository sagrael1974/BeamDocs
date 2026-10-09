package com.rafaelpaula.beamdocs.documents.ui.detail

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartPresentation
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailSmartSuggestionTray
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailSmartTrayRiseDelayMillis
import com.rafaelpaula.beamdocs.documents.ui.detail.components.DetailSmartTrayTestTag
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The Smart tray rises out of the rail once the Detail entry has settled, opens the review as
 * one button, and a restored screen shows it in place instead of rising a second time.
 * Assumes system animations are on: reduced motion skips the rise.
 */
@RunWith(AndroidJUnit4::class)
class DetailSmartSuggestionTrayInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val tray get() = composeRule.onNodeWithTag(DetailSmartTrayTestTag, useUnmergedTree = true)

    @Test
    fun theTrayStaysUnderTheRailUntilTheEntryHasSettled() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent { TrayScene(onReview = {}) }
        composeRule.mainClock.advanceTimeByFrame()

        tray.assertIsNotDisplayed()

        composeRule.mainClock.advanceTimeBy(DetailSmartTrayRiseDelayMillis - FrameSlackMillis)
        tray.assertIsNotDisplayed()

        composeRule.mainClock.advanceTimeBy(FrameSlackMillis * 4 + BeamMotion.durationStandard)
        tray.assertIsDisplayed()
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

    @Test
    fun aRestoredScreenShowsTheTrayInPlace() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { TrayScene(onReview = {}) }
        composeRule.waitForIdle()
        tray.assertIsDisplayed()

        composeRule.mainClock.autoAdvance = false
        restoration.emulateSavedInstanceStateRestore()
        composeRule.mainClock.advanceTimeByFrame()

        tray.assertIsDisplayed()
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
    }
}
