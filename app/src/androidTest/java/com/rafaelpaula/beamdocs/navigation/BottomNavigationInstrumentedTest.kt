package com.rafaelpaula.beamdocs.navigation

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BottomNavigationInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun resetRecorder() {
        BottomNavigationTestRecorder.reset()
    }

    // Every expected label is read from the same resource the bar renders. Spelling them out in
    // English made the whole class fail on a Polish device, and one of them ("Options") had not
    // matched the resource in any language for a long time without anything noticing.
    private val startLabel get() = string(CoreUiR.string.bottom_nav_home)
    private val foldersLabel get() = string(CoreUiR.string.folders)
    private val favoritesLabel get() = string(CoreUiR.string.favorites)
    private val settingsLabel get() = string(CoreUiR.string.settings)
    private val scanDescription get() = string(CoreUiR.string.cd_scan_fab)
    private val importPdfLabel get() = string(CoreUiR.string.import_pdf)

    private fun string(id: Int): String = composeRule.activity.getString(id)

    /**
     * A destination is identifiable either way the bar can draw it. When the four labels do not fit
     * - a wider language, a larger font scale, a narrower screen - the bar drops to icons and moves
     * the label onto the icon's description. Asserting on the text alone would call that deliberate
     * fallback a failure, which is what it did here on a Polish device.
     */
    private fun assertDestinationVisible(label: String) {
        composeRule
            .onAllNodes(hasText(label) or hasContentDescription(label))
            .onFirst()
            .assertIsDisplayed()
    }

    @Test
    fun bottomNavigationRendersFourDestinationsPlusEmbeddedScanAction() {
        composeRule.setContent {
            BottomNavigationTestScene()
        }

        assertDestinationVisible(startLabel)
        assertDestinationVisible(foldersLabel)
        assertDestinationVisible(favoritesLabel)
        assertDestinationVisible(settingsLabel)
        // The scan action carries no label of its own - it is an icon with a description, and that
        // description is the whole of what a screen reader gets.
        composeRule.onNodeWithContentDescription(scanDescription).assertIsDisplayed()
    }

    @Test
    fun scanTapInvokesOnlyScan() {
        composeRule.setContent {
            BottomNavigationTestScene()
        }

        composeRule.onNodeWithContentDescription(scanDescription).performTouchInput {
            click()
        }

        assertEquals(1, BottomNavigationTestRecorder.scanClicks.intValue)
        assertEquals(0, BottomNavigationTestRecorder.importClicks.intValue)
    }

    @Test
    fun longPressOpensImportMenuWithoutLaunchingScanOrImport() {
        composeRule.setContent {
            BottomNavigationTestScene()
        }

        composeRule.onNodeWithContentDescription(scanDescription).performTouchInput {
            longClick()
        }

        composeRule.onNodeWithText(importPdfLabel).assertIsDisplayed()
        assertEquals(0, BottomNavigationTestRecorder.scanClicks.intValue)
        assertEquals(0, BottomNavigationTestRecorder.importClicks.intValue)
    }

    @Test
    fun accessibilityImportActionOpensMenuWithoutLaunchingPicker() {
        composeRule.setContent {
            BottomNavigationTestScene()
        }

        // fetchSemanticsNode synchronizes, so it cannot run inside runOnIdle. Only invoking the
        // action needs the main thread.
        val customActions = composeRule
            .onNodeWithContentDescription(scanDescription)
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsActions.CustomActions)
            .orEmpty()
        assertEquals(listOf(importPdfLabel), customActions.map { it.label })
        composeRule.runOnUiThread {
            assertTrue(customActions.single().action())
        }

        composeRule.onNodeWithText(importPdfLabel).assertIsDisplayed()
        assertEquals(0, BottomNavigationTestRecorder.scanClicks.intValue)
        assertEquals(0, BottomNavigationTestRecorder.importClicks.intValue)
    }

    @Test
    fun importMenuItemLaunchesImportAndDismissesMenu() {
        composeRule.setContent {
            BottomNavigationTestScene()
        }

        composeRule.onNodeWithContentDescription(scanDescription).performTouchInput {
            longClick()
        }
        composeRule.onNodeWithText(importPdfLabel).performClick()

        assertEquals(0, BottomNavigationTestRecorder.scanClicks.intValue)
        assertEquals(1, BottomNavigationTestRecorder.importClicks.intValue)
        composeRule.onAllNodesWithText(importPdfLabel).assertCountEquals(0)
    }

    @Test
    fun routeDismissKeyClosesImportMenuWithoutLaunchingImport() {
        composeRule.setContent {
            BottomNavigationTestScene()
        }

        composeRule.onNodeWithContentDescription(scanDescription).performTouchInput {
            longClick()
        }
        composeRule.onNodeWithText(importPdfLabel).assertIsDisplayed()

        composeRule.runOnIdle {
            BottomNavigationTestRecorder.dismissKey.intValue += 1
        }

        composeRule.onAllNodesWithText(importPdfLabel).assertCountEquals(0)
        assertEquals(0, BottomNavigationTestRecorder.importClicks.intValue)
    }

    @Test
    fun disabledScanActionBlocksScanAndImportShortcut() {
        composeRule.setContent {
            BottomNavigationTestScene(scanEnabled = false)
        }

        composeRule.onNodeWithContentDescription(scanDescription).performTouchInput {
            click()
        }
        composeRule.onNodeWithContentDescription(scanDescription).performTouchInput {
            longClick()
        }

        val customActions = composeRule
            .onNodeWithContentDescription(scanDescription)
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsActions.CustomActions)
            .orEmpty()
        assertTrue(customActions.isEmpty())
        composeRule.onAllNodesWithText(importPdfLabel).assertCountEquals(0)
        assertEquals(0, BottomNavigationTestRecorder.scanClicks.intValue)
        assertEquals(0, BottomNavigationTestRecorder.importClicks.intValue)
    }
}

@Composable
private fun BottomNavigationTestScene(
    scanEnabled: Boolean = true
) {
    ScannerAppTheme(themeMode = ThemeMode.LIGHT) {
        BeamDocsBottomNavigation(
            selectedDestination = BottomDestination.Start,
            actions = BottomNavActions(
                onDestinationClick = { BottomNavigationTestRecorder.destinationClicks += it },
                onScanClick = { BottomNavigationTestRecorder.scanClicks.intValue += 1 },
                onImportPdfClick = { BottomNavigationTestRecorder.importClicks.intValue += 1 }
            ),
            gating = BottomNavGating(enabled = true, scanEnabled = scanEnabled),
            importMenuDismissKey = BottomNavigationTestRecorder.dismissKey.intValue
        )
    }
}

private object BottomNavigationTestRecorder {
    val scanClicks: MutableIntState = mutableIntStateOf(0)
    val importClicks: MutableIntState = mutableIntStateOf(0)
    val dismissKey: MutableIntState = mutableIntStateOf(0)
    val destinationClicks = mutableStateListOf<String>()

    fun reset() {
        scanClicks.intValue = 0
        importClicks.intValue = 0
        dismissKey.intValue = 0
        destinationClicks.clear()
    }
}
