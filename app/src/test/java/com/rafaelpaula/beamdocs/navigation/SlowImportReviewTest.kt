package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.mutableStateOf
import com.rafaelpaula.beamdocs.core.navigation.DocumentListOrigin
import com.rafaelpaula.beamdocs.core.navigation.Routes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SlowImportReviewTest {
    @Test
    fun `slow import exposes existing review after nine seconds without a ready preview`() = runTest {
        val flow = importing()
        launch { flow.exposeSlowImportReview(Routes.POST_SCAN_REVIEW_SESSION) }
        advanceTimeBy(PREPARING_REVIEW_LONG_DELAY_MILLIS - 1)
        assertTrue(flow.active)
        advanceTimeBy(1)
        runCurrent()
        assertTrue(flow.slowImportReviewExposed)
        // Reminder deep links remain queued by the same acquisition guard as before timeout.
        assertTrue(flow.active)
        assertTrue(flow.preparingReviewTransition != null)
        assertFalse(shouldConsumeReminderDeepLink(StartupState.Documents, flow.active))
        val layout = deriveAppShellLayout(
            currentRoute = Routes.POST_SCAN_REVIEW_SESSION,
            documentListOrigin = DocumentListOrigin.Start,
            startupState = StartupState.Documents,
            shell = AppShellUiState(
                mutableStateOf(0), mutableStateOf(false),
                mutableStateOf(false), SearchOverlayReports(), DocumentSelectionChromeHost()
            ),
            scanFlow = flow,
            documentAcquisitionInProgress = flow.active,
            listChrome = ListChrome.settled(true),
            isCurrentEntry = { false }
        )
        assertTrue(layout.renderAppScaffold)
        assertFalse(layout.hideAppScaffoldForScanFlow)
    }

    @Test
    fun `completed handoff retains its normal fade`() = runTest {
        val flow = importing()
        launch { flow.exposeSlowImportReview(Routes.POST_SCAN_REVIEW_SESSION) }
        runCurrent()
        flow.finalReady = true
        advanceTimeBy(PREPARING_REVIEW_LONG_DELAY_MILLIS)
        runCurrent()
        assertTrue(flow.active)
        assertFalse(flow.slowImportReviewExposed)
    }

    @Test
    fun `old timer cannot uncover a replacement session`() = runTest {
        val flow = importing()
        launch { flow.exposeSlowImportReview(Routes.POST_SCAN_REVIEW_SESSION) }
        runCurrent()
        flow.preparingReviewSessionId = "replacement"
        advanceTimeBy(PREPARING_REVIEW_LONG_DELAY_MILLIS)
        runCurrent()
        assertTrue(flow.active)
        assertFalse(flow.slowImportReviewExposed)
    }

    @Test
    fun `acquisition without a review route or session stays guarded`() = runTest {
        val flow = importing()
        flow.exposeSlowImportReview(Routes.DOCUMENTS)
        assertTrue(flow.active)
        flow.preparingReviewSessionId = null
        flow.exposeSlowImportReview(Routes.POST_SCAN_REVIEW_SESSION)
        assertTrue(flow.active)
        flow.preparingReviewSessionId = "scan"
        flow.preparingReviewSource = PreparingReviewSource.Scan
        flow.exposeSlowImportReview(Routes.POST_SCAN_REVIEW_SESSION)
        assertTrue(flow.active)
    }

    private fun importing() = testScanFlowUiState().apply {
        stage = ScanFlowStage.ReviewRouteLoading
        preparingReviewSource = PreparingReviewSource.Import
        preparingReviewSessionId = "synthetic-session"
    }
}
