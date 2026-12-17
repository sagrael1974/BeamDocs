package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.mutableStateOf
import com.rafaelpaula.beamdocs.core.navigation.DocumentListOrigin
import com.rafaelpaula.beamdocs.core.navigation.Routes
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Detail keeps the bottom slot measured but hidden and disabled, so the list under it keeps its
 * bottom clearance while Detail opens or closes; other fullscreen tasks still drop the slot.
 */
class DetailBottomSlotLayoutTest {

    @Test
    fun `detail keeps the bottom slot measured, hidden and disabled`() {
        val layout = layoutOn(Routes.DOCUMENT_DETAIL, listChromeVisible = false)

        assertTrue(layout.renderBottomShellSlot)
        assertFalse(layout.bottomShellState.visible)
        assertFalse(layout.bottomShellSlotEnabled)
    }

    @Test
    fun `another fullscreen task still drops the bottom slot`() {
        val layout = layoutOn(Routes.POST_SCAN_REVIEW_SESSION, listChromeVisible = false)

        assertFalse(layout.renderBottomShellSlot)
    }

    @Test
    fun `a list keeps its live bottom slot`() {
        val layout = layoutOn(Routes.DOCUMENTS, listChromeVisible = true)

        assertTrue(layout.renderBottomShellSlot)
        assertTrue(layout.bottomShellState.visible)
        assertTrue(layout.bottomShellSlotEnabled)
    }

    private fun layoutOn(route: String, listChromeVisible: Boolean): AppShellLayout =
        deriveAppShellLayout(
            currentRoute = route,
            documentListOrigin = DocumentListOrigin.Start,
            startupState = StartupState.Documents,
            shell = AppShellUiState(
                mutableStateOf(0), mutableStateOf(false),
                mutableStateOf(false), SearchOverlayReports(), DocumentSelectionChromeHost()
            ),
            scanFlow = testScanFlowUiState(),
            documentAcquisitionInProgress = false,
            listChrome = ListChrome.settled(listChromeVisible),
            isCurrentEntry = { false }
        )
}
