package com.rafaelpaula.beamdocs.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
