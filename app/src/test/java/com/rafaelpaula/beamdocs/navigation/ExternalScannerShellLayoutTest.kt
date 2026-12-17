package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.mutableStateOf
import com.rafaelpaula.beamdocs.core.navigation.DocumentListOrigin
import com.rafaelpaula.beamdocs.core.navigation.Routes
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * While the external scanner is open, Home stays composed - hidden and inert under the
 * scan-flow shell - so a cancelled scan returns to it instead of composing it from scratch.
 * From PreparingReview on, Home stays out until the review route is current.
 */
class ExternalScannerShellLayoutTest {

    @Test
    fun `launching the scanner keeps the scaffold composed, hidden and inert`() {
        val layout = layoutAt(ScanFlowStage.LaunchingScanner)

        assertTrue(layout.renderAppScaffold)
        assertTrue(layout.hideAppScaffoldForScanFlow)
        assertTrue(layout.appScaffoldInert)
    }

    @Test
    fun `waiting for the scanner result keeps the scaffold composed, hidden and inert`() {
        val layout = layoutAt(ScanFlowStage.WaitingForResult)

        assertTrue(layout.renderAppScaffold)
        assertTrue(layout.hideAppScaffoldForScanFlow)
        assertTrue(layout.appScaffoldInert)
    }

    @Test
    fun `a scan result takes Home out of composition until the review is current`() {
        val preparing = layoutAt(ScanFlowStage.PreparingReview)
        val routeLoading = layoutAt(ScanFlowStage.ReviewRouteLoading)

        assertFalse(preparing.renderAppScaffold)
        assertFalse(preparing.appScaffoldInert)
        assertFalse(routeLoading.renderAppScaffold)
        assertFalse(routeLoading.appScaffoldInert)
    }

    @Test
    fun `the review route renders its scaffold hidden but not inert`() {
        val layout = layoutAt(ScanFlowStage.ReviewRouteLoading, route = Routes.POST_SCAN_REVIEW_SESSION)

        assertTrue(layout.renderAppScaffold)
        assertTrue(layout.hideAppScaffoldForScanFlow)
        assertFalse(layout.appScaffoldInert)
    }

    @Test
    fun `an idle shell is visible and live`() {
        val layout = layoutAt(ScanFlowStage.Idle)

        assertTrue(layout.renderAppScaffold)
        assertFalse(layout.hideAppScaffoldForScanFlow)
        assertFalse(layout.appScaffoldInert)
    }

    private fun layoutAt(stage: ScanFlowStage, route: String = Routes.DOCUMENTS): AppShellLayout {
        val flow = testScanFlowUiState().apply { this.stage = stage }
        return deriveAppShellLayout(
            currentRoute = route,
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
    }
}
