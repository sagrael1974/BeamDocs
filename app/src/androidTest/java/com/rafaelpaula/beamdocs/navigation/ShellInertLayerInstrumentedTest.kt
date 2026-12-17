package com.rafaelpaula.beamdocs.navigation

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.navigation.DocumentListOrigin
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.core.security.AppLockUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The shell keeps Home composed under the scan-flow shell while the external scanner is
 * open. Composed in production order - the shell's Back guard first, the scaffold after -
 * Home's own Back handler is registered later and would win the dispatcher; the inert
 * layer must keep Back with the guard, keep the hidden Home away from accessibility, and
 * hand the same composition back when the scan is cancelled.
 */
@RunWith(AndroidJUnit4::class)
class ShellInertLayerInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var scanFlow: ScanFlowUiState
    private var homeBacks = 0
    private var homeCompositions = 0
    private var sameFrameBacks = 0

    @Test
    fun backWhileTheScannerIsOpenNeverReachesTheHiddenHome() {
        setShell()

        for (stage in listOf(ScanFlowStage.LaunchingScanner, ScanFlowStage.WaitingForResult)) {
            setStage(stage)
            pressBack()
        }

        composeRule.runOnIdle { assertEquals(0, homeBacks) }
    }

    /**
     * Back can arrive between the frame that hides Home and the coroutine effects that
     * follow it. The press here runs from a SideEffect composed after the layer, so it
     * lands in the same apply as the stage change, before any LaunchedEffect resumes.
     */
    @Test
    fun backInTheFrameThatHidesHomeNeverReachesIt() {
        setShell(pressBackWhenHidden = true)

        setStage(ScanFlowStage.LaunchingScanner)

        composeRule.runOnIdle {
            assertEquals("Back pressed in the hiding frame", 1, sameFrameBacks)
            assertEquals(0, homeBacks)
        }
    }

    @Test
    fun theHiddenHomeIsNotOfferedToAccessibility() {
        setShell()
        assertAccessibilitySeesHome(true)

        setStage(ScanFlowStage.WaitingForResult)

        assertAccessibilitySeesHome(false)
    }

    @Test
    fun aCancelledScanReturnsToTheSameLiveHome() {
        setShell()

        setStage(ScanFlowStage.LaunchingScanner)
        setStage(ScanFlowStage.WaitingForResult)
        setStage(ScanFlowStage.Idle)
        pressBack()

        composeRule.runOnIdle {
            assertEquals("Home composed again", 1, homeCompositions)
            assertEquals("Home's Back after the scan", 1, homeBacks)
        }
        assertAccessibilitySeesHome(true)
    }

    /** The structure of AppShellSurface around a Home that owns Back, as in an open folder. */
    private fun setShell(pressBackWhenHidden: Boolean = false) {
        composeRule.setContent {
            scanFlow = rememberScanFlowUiState()
            val layout = deriveAppShellLayout(
                currentRoute = Routes.DOCUMENTS,
                documentListOrigin = DocumentListOrigin.Start,
                startupState = StartupState.Documents,
                shell = remember {
                    AppShellUiState(
                        mutableStateOf(0), mutableStateOf(false),
                        mutableStateOf(false), SearchOverlayReports(), DocumentSelectionChromeHost()
                    )
                },
                scanFlow = scanFlow,
                documentAcquisitionInProgress = scanFlow.active,
                listChrome = ListChrome.settled(true),
                isCurrentEntry = { false }
            )
            ShellBackHandlers(
                scanFlow = scanFlow,
                startupState = StartupState.Documents,
                appLockState = AppLockUiState(isInitializing = false),
                // Not a top-level route, so the guard never moves the test task to the back.
                currentRoute = null
            )
            if (layout.renderAppScaffold) ShellInertLayer(inert = layout.appScaffoldInert) {
                Box(Modifier.shellInertSemantics(layout.appScaffoldInert)) {
                    remember { ++homeCompositions }
                    BackHandler { homeBacks++ }
                    Text(HOME_TEXT)
                }
            }
            if (pressBackWhenHidden && layout.appScaffoldInert) {
                val dispatcher = composeRule.activity.onBackPressedDispatcher
                SideEffect {
                    if (sameFrameBacks == 0) {
                        sameFrameBacks++
                        dispatcher.onBackPressed()
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    /**
     * Reads the merged semantics tree, which leaves out the descendants of a node whose
     * semantics are cleared - the same pruning that keeps them from accessibility services.
     * The unmerged test tree still lists them, so it cannot answer what TalkBack reads, and
     * UiAutomation did not expose Compose nodes in this harness at all.
     */
    private fun assertAccessibilitySeesHome(expected: Boolean) {
        val home = composeRule.onNodeWithText(HOME_TEXT)
        if (expected) home.assertExists() else home.assertDoesNotExist()
    }

    /** Sets the stage and lets the shell recompose before the next step. */
    private fun setStage(stage: ScanFlowStage) {
        composeRule.runOnIdle { scanFlow.stage = stage }
        composeRule.waitForIdle()
    }

    private fun pressBack() {
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    private companion object {
        const val HOME_TEXT = "Synthetic Home"
    }
}
