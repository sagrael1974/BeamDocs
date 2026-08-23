package com.rafaelpaula.beamdocs.navigation

import com.rafaelpaula.beamdocs.core.navigation.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanReviewTransitionPolicyTest {

    @Test
    fun `post scan handoff stages do not expose user facing loading copy`() {
        assertNull(scanFlowShellMessage(ScanFlowStage.PreparingReview))
        assertNull(scanFlowShellMessage(ScanFlowStage.ReviewRouteLoading))
    }

    @Test
    fun `scanner launch stages can expose scanner loading copy`() {
        assertEquals(
            ScanFlowShellMessage.ScannerLoading,
            scanFlowShellMessage(ScanFlowStage.LaunchingScanner)
        )
        assertEquals(
            ScanFlowShellMessage.ScannerLoading,
            scanFlowShellMessage(ScanFlowStage.WaitingForResult)
        )
    }

    @Test
    fun `landing back on the documents list keeps the post scan exit cover`() {
        assertTrue(
            shouldKeepPostScanExitCover(
                route = Routes.DOCUMENTS,
                postScanExitCoverVisible = true
            )
        )
    }

    @Test
    fun `another top level route drops the post scan exit cover`() {
        assertFalse(
            shouldKeepPostScanExitCover(
                route = Routes.FOLDERS,
                postScanExitCoverVisible = true
            )
        )
    }

    @Test
    fun `a cover that is already down is never kept`() {
        assertFalse(
            shouldKeepPostScanExitCover(
                route = Routes.DOCUMENTS,
                postScanExitCoverVisible = false
            )
        )
    }

    @Test
    fun `keeping the cover still returns the rest of the flow to idle`() {
        val scanFlow = testScanFlowUiState()
        scanFlow.stage = ScanFlowStage.ReviewRouteLoading
        scanFlow.externalCaptureCoverVisible = true
        scanFlow.pendingImportLaunch = true
        scanFlow.preparingReviewSource = PreparingReviewSource.Scan
        scanFlow.preparingReviewSessionId = "session-1"
        scanFlow.finalReady = true
        scanFlow.postScanExitCoverVisible = true

        scanFlow.resetToIdle(keepPostScanExitCover = true)

        assertEquals(ScanFlowStage.Idle, scanFlow.stage)
        assertFalse(scanFlow.externalCaptureCoverVisible)
        assertFalse(scanFlow.pendingImportLaunch)
        assertNull(scanFlow.preparingReviewTransition)
        assertFalse(scanFlow.finalReady)
        assertTrue(scanFlow.postScanExitCoverVisible)
    }

    @Test
    fun `the default reset still clears the post scan exit cover`() {
        val scanFlow = testScanFlowUiState()
        scanFlow.postScanExitCoverVisible = true

        scanFlow.resetToIdle()

        assertFalse(scanFlow.postScanExitCoverVisible)
        assertFalse(scanFlow.hasPendingTransition)
    }
}
