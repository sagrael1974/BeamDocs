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
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.preferences.ThemeMode
import com.rafaelpaula.beamdocs.core.ui.theme.ScannerAppTheme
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

    @Test
    fun bottomNavigationRendersFourDestinationsPlusEmbeddedScanAction() {
        composeRule.setContent {
            BottomNavigationTestScene()
        }

        composeRule.onNodeWithText("Start").assertIsDisplayed()
        composeRule.onNodeWithText("Folders").assertIsDisplayed()
        composeRule.onNodeWithText("Favorites").assertIsDisplayed()
        composeRule.onNodeWithText("Options").assertIsDisplayed()
        composeRule.onNodeWithText("Scan").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Scan document").assertIsDisplayed()
    }

    @Test
    fun scanTapInvokesOnlyScan() {
        composeRule.setContent {
            BottomNavigationTestScene()
        }

        composeRule.onNodeWithContentDescription("Scan document").performTouchInput {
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

        composeRule.onNodeWithContentDescription("Scan document").performTouchInput {
            longClick()
        }

        composeRule.onNodeWithText("Import PDF").assertIsDisplayed()
        assertEquals(0, BottomNavigationTestRecorder.scanClicks.intValue)
        assertEquals(0, BottomNavigationTestRecorder.importClicks.intValue)
    }

    @Test
    fun accessibilityImportActionOpensMenuWithoutLaunchingPicker() {
        composeRule.setContent {
            BottomNavigationTestScene()
        }

        composeRule.runOnIdle {
            val customActions = composeRule
                .onNodeWithContentDescription("Scan document")
                .fetchSemanticsNode()
                .config
                .getOrNull(SemanticsActions.CustomActions)
                .orEmpty()
            assertEquals(listOf("Import PDF"), customActions.map { it.label })
            assertTrue(customActions.single().action())
        }

        composeRule.onNodeWithText("Import PDF").assertIsDisplayed()
        assertEquals(0, BottomNavigationTestRecorder.scanClicks.intValue)
        assertEquals(0, BottomNavigationTestRecorder.importClicks.intValue)
    }

    @Test
    fun importMenuItemLaunchesImportAndDismissesMenu() {
        composeRule.setContent {
            BottomNavigationTestScene()
        }

        composeRule.onNodeWithContentDescription("Scan document").performTouchInput {
            longClick()
        }
        composeRule.onNodeWithText("Import PDF").performClick()

        assertEquals(0, BottomNavigationTestRecorder.scanClicks.intValue)
        assertEquals(1, BottomNavigationTestRecorder.importClicks.intValue)
        composeRule.onAllNodesWithText("Import PDF").assertCountEquals(0)
    }

    @Test
    fun routeDismissKeyClosesImportMenuWithoutLaunchingImport() {
        composeRule.setContent {
            BottomNavigationTestScene()
        }

        composeRule.onNodeWithContentDescription("Scan document").performTouchInput {
            longClick()
        }
        composeRule.onNodeWithText("Import PDF").assertIsDisplayed()

        composeRule.runOnIdle {
            BottomNavigationTestRecorder.dismissKey.intValue += 1
        }

        composeRule.onAllNodesWithText("Import PDF").assertCountEquals(0)
        assertEquals(0, BottomNavigationTestRecorder.importClicks.intValue)
    }

    @Test
    fun disabledScanActionBlocksScanAndImportShortcut() {
        composeRule.setContent {
            BottomNavigationTestScene(scanEnabled = false)
        }

        composeRule.onNodeWithContentDescription("Scan document").performTouchInput {
            click()
        }
        composeRule.onNodeWithContentDescription("Scan document").performTouchInput {
            longClick()
        }

        val customActions = composeRule
            .onNodeWithContentDescription("Scan document")
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsActions.CustomActions)
            .orEmpty()
        assertTrue(customActions.isEmpty())
        composeRule.onAllNodesWithText("Import PDF").assertCountEquals(0)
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
