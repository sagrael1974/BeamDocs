package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.scanner.ui.ScanUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Terminy is a top-level route since S4a, so the shell's route bookkeeping ([ShellRouteEffects])
 * clears stale acquisition chrome on an idle Terminy as on the other tabs, while a running scan or
 * import keeps its guard until it is handed off or cancelled. The cleanup owner is unchanged.
 */
@RunWith(AndroidJUnit4::class)
class TerminyAcquisitionChromeInstrumentedTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun anIdleTerminyClearsStaleAcquisitionChrome() {
        val scanFlow = seededScanFlow()
        setEffects(scanFlow, mutableStateOf(ScanUiState.Idle))

        composeRule.runOnIdle { assertCleared(scanFlow) }
    }

    @Test
    fun aRunningScanKeepsItsGuardOnTerminyUntilItIsCancelled() {
        val scanFlow = seededScanFlow()
        val scanState = mutableStateOf<ScanUiState>(ScanUiState.Scanning)
        setEffects(scanFlow, scanState)

        composeRule.runOnIdle { assertGuardKept(scanFlow) }

        composeRule.runOnIdle { scanState.value = ScanUiState.Cancelled }
        composeRule.runOnIdle { assertGuardKept(scanFlow) }

        composeRule.runOnIdle { scanState.value = ScanUiState.Idle }
        composeRule.runOnIdle { assertCleared(scanFlow) }
    }

    @Test
    fun anImportHandedToReviewKeepsItsGuardOnTerminy() {
        val scanFlow = seededScanFlow()
        setEffects(scanFlow, mutableStateOf(ScanUiState.ImportReviewSessionReady("synthetic-session")))

        composeRule.runOnIdle { assertGuardKept(scanFlow) }
    }

    private fun setEffects(scanFlow: ScanFlowUiState, scanState: MutableState<out ScanUiState>) {
        val shell = AppShellUiState(
            foldersTabReselectionVersionState = mutableStateOf(0),
            homeEmptyWelcomeVisibleState = mutableStateOf(false),
            documentMenuScrimVisibleState = mutableStateOf(false),
            searchOverlayVisibleState = mutableStateOf(false),
            selectionChromeHost = DocumentSelectionChromeHost()
        )
        composeRule.setContent {
            ShellRouteEffects(
                scanFlow = scanFlow,
                shell = shell,
                scanState = scanState.value,
                currentRoute = Routes.DUE_DATES,
                renderAppScaffold = true
            )
        }
    }

    private fun assertCleared(scanFlow: ScanFlowUiState) {
        assertEquals(ScanFlowStage.Idle, scanFlow.stage)
        assertFalse(scanFlow.externalCaptureCoverVisible)
        assertNull(scanFlow.preparingReviewSource)
        assertNull(scanFlow.preparingReviewSessionId)
        assertFalse(scanFlow.preparingReviewTookLong)
    }

    private fun assertGuardKept(scanFlow: ScanFlowUiState) {
        assertEquals(ScanFlowStage.WaitingForResult, scanFlow.stage)
        assertTrue(scanFlow.externalCaptureCoverVisible)
        assertEquals(PreparingReviewSource.Import, scanFlow.preparingReviewSource)
        assertEquals("synthetic-session", scanFlow.preparingReviewSessionId)
    }

    /** Stale chrome of an acquisition; no timer-driven field is armed (final ready, exit cover). */
    private fun seededScanFlow(): ScanFlowUiState =
        ScanFlowUiState(
            stageState = mutableStateOf(ScanFlowStage.WaitingForResult),
            externalCaptureCoverVisibleState = mutableStateOf(true),
            pendingScanLaunchState = mutableStateOf(false),
            pendingImportLaunchState = mutableStateOf(false),
            preparingReviewSourceState = mutableStateOf(PreparingReviewSource.Import),
            preparingReviewSessionIdState = mutableStateOf("synthetic-session"),
            preparingReviewTookLongState = mutableStateOf(true),
            handoffPreviewState = mutableStateOf(null),
            pendingPdfPreviewState = mutableStateOf(null),
            finalContentReadyState = mutableStateOf(false),
            finalReadyState = mutableStateOf(false),
            postScanExitCoverVisibleState = mutableStateOf(false)
        )
}
