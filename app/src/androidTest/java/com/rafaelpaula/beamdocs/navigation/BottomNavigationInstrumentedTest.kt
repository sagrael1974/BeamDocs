package com.rafaelpaula.beamdocs.navigation

import androidx.activity.ComponentActivity
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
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
    private val documentsLabel get() = string(CoreUiR.string.documents_header)
    private val dueDatesLabel get() = string(CoreUiR.string.reminders_screen_title)
    private val settingsLabel get() = string(CoreUiR.string.settings)
    private val scanDescription get() = string(CoreUiR.string.cd_scan_fab)
    private val importPdfLabel get() = string(CoreUiR.string.import_pdf)

    private fun string(id: Int): String = composeRule.activity.getString(id)

    private fun assertDestinationVisible(label: String) {
        composeRule
            .onAllNodes(hasText(label))
            .onFirst()
            .assertIsDisplayed()
    }

    @Test
    fun bottomNavigationRendersFourDestinationsPlusEmbeddedScanAction() {
        composeRule.setContent {
            BottomNavigationTestScene()
        }

        assertDestinationVisible(startLabel)
        assertDestinationVisible(documentsLabel)
        assertDestinationVisible(dueDatesLabel)
        assertDestinationVisible(settingsLabel)
        // Since slice 2.3a Scan is a round icon button: TalkBack reads cd_scan_fab, no visible text.
        composeRule.onNodeWithContentDescription(scanDescription).assertIsDisplayed()
    }

    @Test
    fun theTabsReadStartDokumentyTerminyOpcjeInThatOrderWithoutWazne() {
        composeRule.setContent { BottomNavigationTestScene() }

        val lefts = listOf(startLabel, documentsLabel, dueDatesLabel, settingsLabel).map { label ->
            composeRule.onAllNodes(hasText(label)).onFirst().getUnclippedBoundsInRoot().left
        }
        assertEquals("tab order", lefts.sorted(), lefts)
        assertEquals("four distinct tabs", 4, lefts.distinct().size)
        composeRule.onAllNodes(hasText(string(CoreUiR.string.favorites))).assertCountEquals(0)
    }

    @Test
    fun scanIsOneRoundButtonWithoutVisibleText() {
        composeRule.setContent { BottomNavigationTestScene() }

        val scan = composeRule.onNodeWithContentDescription(string(CoreUiR.string.cd_scan_fab))
        scan.assertHasButtonRole()
        composeRule.onAllNodesWithText(string(CoreUiR.string.scan_action)).assertCountEquals(0)
        val bounds = scan.getUnclippedBoundsInRoot()
        assertEquals(BeamUi.shellScanFabSize.value, (bounds.right - bounds.left).value, 0.5f)
        assertEquals(BeamUi.shellScanFabSize.value, (bounds.bottom - bounds.top).value, 0.5f)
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
        // The shell's parts in the shell's design, as `AppShellChrome` and `BottomShellSlot` wrap them.
        ShellTheme {
        Column(horizontalAlignment = Alignment.End) {
            ShellScanFloatingAction(
                visible = true,
                enabled = scanEnabled,
                actions = BottomNavActions(
                    onDestinationClick = {},
                    onScanClick = { BottomNavigationTestRecorder.scanClicks.intValue += 1 },
                    onImportPdfClick = { BottomNavigationTestRecorder.importClicks.intValue += 1 }
                ),
                importMenuDismissKey = BottomNavigationTestRecorder.dismissKey.intValue
            )
            BeamDocsBottomNavigation(
                selectedDestination = BottomDestination.Start,
                onDestinationClick = { BottomNavigationTestRecorder.destinationClicks += it },
                variant = ShellBarVariant.ScanAbove
            )
        }
        }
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
