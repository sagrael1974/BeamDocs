package com.rafaelpaula.beamdocs.settings.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The welcome screen as rendered: which entry opens the feature list, what the disclosure tells
 * TalkBack, that its state survives recreation, and that the Continue bar never covers content.
 */
@RunWith(AndroidJUnit4::class)
class WelcomeValueScreenInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun firstRunOpensWithTheFeatureListCollapsed() {
        composeRule.setContent { Scene(WelcomeValueMode.FirstRun) }

        toggle().assert(hasState(R.string.welcome_value_details_collapsed))
        composeRule.onAllNodesWithText(string(FirstFeature)).assertCountEquals(0)
    }

    @Test
    fun settingsOpensWithTheFeatureListExpanded() {
        composeRule.setContent { Scene(WelcomeValueMode.Settings) }

        toggle().assert(hasState(R.string.welcome_value_details_expanded))
        list().performScrollToNode(hasText(string(FirstFeature)))
        composeRule.onNodeWithText(string(FirstFeature)).assertIsDisplayed()
    }

    @Test
    fun theDisclosureIsAButtonThatShowsAndHidesTheListWithoutContinuing() {
        var continued = 0
        composeRule.setContent { Scene(WelcomeValueMode.FirstRun, onContinue = { continued++ }) }

        toggle()
            .assertHasClickAction()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performClick()
        toggle().assert(hasState(R.string.welcome_value_details_expanded))
        list().performScrollToNode(hasText(string(LastFeature)))
        composeRule.onNodeWithText(string(LastFeature)).assertIsDisplayed()

        list().performScrollToNode(hasText(string(R.string.welcome_value_details_toggle)))
        toggle().performClick()
        toggle().assert(hasState(R.string.welcome_value_details_collapsed))
        composeRule.onAllNodesWithText(string(LastFeature)).assertCountEquals(0)

        composeRule.runOnIdle { assertEquals("Expanding the details must not continue", 0, continued) }
    }

    @Test
    fun anExpandedListSurvivesRecreationOnFirstRun() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Scene(WelcomeValueMode.FirstRun) }
        toggle().performClick()

        restoration.emulateSavedInstanceStateRestore()

        toggle().assert(hasState(R.string.welcome_value_details_expanded))
    }

    /** The Settings default must not come back over the user's own choice after recreation. */
    @Test
    fun aCollapsedListSurvivesRecreationInSettings() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Scene(WelcomeValueMode.Settings) }
        toggle().performClick()

        restoration.emulateSavedInstanceStateRestore()

        toggle().assert(hasState(R.string.welcome_value_details_collapsed))
    }

    @Test
    fun atTwiceTheFontScaleTheLastFeatureScrollsClearOfTheButton() {
        composeRule.setContent { Scene(WelcomeValueMode.Settings, fontScale = 2f) }

        scrollToEnd(hasText(string(LastFeature)))

        assertAboveButton(string(LastFeature), R.string.welcome_value_cta_settings)
    }

    @Test
    fun atTwiceTheFontScaleTheCollapsedToggleScrollsClearOfTheButton() {
        composeRule.setContent { Scene(WelcomeValueMode.FirstRun, fontScale = 2f) }

        scrollToEnd(hasText(string(R.string.welcome_value_details_toggle)))

        assertAboveButton(string(R.string.welcome_value_details_toggle), R.string.welcome_value_cta_first_run)
    }

    @Test
    fun thePlanStatusFollowsTheEntitlement() {
        var isPro by mutableStateOf(false)
        composeRule.setContent { Scene(WelcomeValueMode.FirstRun, isPro = isPro) }
        list().performScrollToNode(hasText(string(R.string.welcome_value_status_free_title)))

        composeRule.runOnIdle { isPro = true }

        list().performScrollToNode(hasText(string(R.string.welcome_value_status_pro_title)))
        composeRule.onAllNodesWithText(string(R.string.welcome_value_status_free_title)).assertCountEquals(0)
    }

    private fun scrollToEnd(lastNode: SemanticsMatcher) {
        list().performScrollToNode(lastNode)
        // Past the node as well: the list must also end above the bar, not only show the node.
        repeat(EndSwipes) { list().performTouchInput { swipeUp() } }
        composeRule.waitForIdle()
    }

    private fun assertAboveButton(content: String, buttonLabel: Int) {
        val contentBounds = composeRule.onNodeWithText(content).getUnclippedBoundsInRoot()
        val button = composeRule.onNode(hasText(string(buttonLabel)) and hasClickAction())
            .getUnclippedBoundsInRoot()
        val root = composeRule.onRoot().getUnclippedBoundsInRoot()
        assertTrue(
            "'$content' ends at ${contentBounds.bottom}, under the button top ${button.top}",
            contentBounds.bottom <= button.top
        )
        assertTrue("The button ends at ${button.bottom}, below the screen ${root.bottom}", button.bottom <= root.bottom)
    }

    private fun toggle(): SemanticsNodeInteraction =
        composeRule.onNodeWithText(string(R.string.welcome_value_details_toggle))

    private fun list(): SemanticsNodeInteraction = composeRule.onNode(hasScrollToNodeAction())

    private fun hasState(stateRes: Int): SemanticsMatcher =
        SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, string(stateRes))

    private fun string(id: Int): String = composeRule.activity.getString(id)

    @Composable
    private fun Scene(
        mode: WelcomeValueMode,
        isPro: Boolean = false,
        fontScale: Float? = null,
        onContinue: () -> Unit = {}
    ) {
        ScannerAppTheme {
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(base.density, fontScale ?: base.fontScale)
            ) {
                WelcomeValueScreen(mode = mode, isPro = isPro, onContinue = onContinue, onClose = {})
            }
        }
    }

    private companion object {
        val FirstFeature = R.string.welcome_value_feature_scan_pdf
        val LastFeature = R.string.welcome_value_feature_backup_restore
        const val EndSwipes = 3
    }
}
