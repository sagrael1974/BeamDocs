package com.rafaelpaula.beamdocs.navigation

import androidx.compose.runtime.mutableStateOf
import com.rafaelpaula.beamdocs.core.navigation.DocumentListOrigin
import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentThumbnailHandoff
import com.rafaelpaula.beamdocs.documents.ui.contract.NormalizedBoundsUi
import com.rafaelpaula.beamdocs.documents.ui.contract.documentThumbnailCacheKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The tabs and Scan travel with the list under Detail (2026-10-09): they leave as
 * Detail opens and come back with the list on Back, while the popped Detail is
 * still leaving. Coming back is only drawing: they take no touch until Detail has
 * gone, so a tap aimed at the leaving Detail never lands on a tab or on Scan.
 */
class DetailListChromeTest {

    @Test
    fun `the tabs come back with the list while a popped Detail is still leaving`() {
        DocumentDetailListRoutes.forEach { list ->
            val coordinator = openedDetail()
            coordinator.beginReturnTransition()

            assertEquals(
                list,
                ListChrome(shown = true, touchable = false, followsDetail = true),
                listChromeOf(coordinator, currentRoute = list, currentDocumentId = null)
            )
        }
    }

    @Test
    fun `the tabs take touch again once Detail has gone`() {
        val coordinator = openedDetail()
        coordinator.beginReturnTransition()

        coordinator.onDetailContentDisposed(DetailEntry, entryPopped = true, detailStillCurrent = false)

        assertEquals(
            ListChrome(shown = true, touchable = true, followsDetail = false),
            listChromeOf(coordinator, currentRoute = Routes.DOCUMENT_LIST, currentDocumentId = null)
        )
    }

    @Test
    fun `the tabs leave with the list as Detail opens`() {
        val coordinator = DocumentTransitionCoordinator()
        coordinator.begin(origin(), handoff())

        assertEquals(
            ListChrome(shown = false, touchable = false, followsDetail = true),
            listChromeOf(coordinator, currentRoute = Routes.DOCUMENT_DETAIL, currentDocumentId = DocumentId)
        )
    }

    @Test
    fun `a list with no Detail in flight keeps its own tab motion`() {
        assertEquals(
            ListChrome(shown = true, touchable = true, followsDetail = false),
            listChromeOf(DocumentTransitionCoordinator(), currentRoute = Routes.DOCUMENTS, currentDocumentId = null)
        )
    }

    @Test
    fun `returning tabs and Scan are drawn as live but the slot takes no tap`() {
        val layout = layoutOn(ListChrome(shown = true, touchable = false, followsDetail = true))

        assertTrue(layout.bottomShellState.visible)
        assertTrue(layout.bottomShellSlotShown)
        assertFalse(layout.bottomShellSlotEnabled)
        // Scan keeps its live look; the slot's touchability is what holds its input back.
        assertTrue(layout.bottomShellState.scanEnabled)
        assertTrue(layout.shellFollowsDetail)
    }

    @Test
    fun `settled tabs are drawn and live together`() {
        val layout = layoutOn(ListChrome.settled(visible = true))

        assertTrue(layout.bottomShellSlotShown)
        assertTrue(layout.bottomShellSlotEnabled)
        assertTrue(layout.bottomShellState.scanEnabled)
        assertFalse(layout.shellFollowsDetail)
    }

    private fun layoutOn(listChrome: ListChrome): AppShellLayout =
        deriveAppShellLayout(
            currentRoute = Routes.DOCUMENTS,
            documentListOrigin = DocumentListOrigin.Start,
            startupState = StartupState.Documents,
            shell = AppShellUiState(
                mutableStateOf(0), mutableStateOf(false),
                mutableStateOf(false), SearchOverlayReports(), DocumentSelectionChromeHost()
            ),
            scanFlow = testScanFlowUiState(),
            documentAcquisitionInProgress = false,
            listChrome = listChrome,
            isCurrentEntry = { false }
        )

    private fun openedDetail(): DocumentTransitionCoordinator =
        DocumentTransitionCoordinator().apply {
            begin(origin(), handoff())
            onDetailContentComposed(DetailEntry)
            completeDetailEntry()
        }

    private fun origin() = DocumentTransitionOrigin(
        documentId = DocumentId,
        topLevelDestinationKey = TopLevelDestinationKey.Home
    )

    private fun handoff() = DocumentThumbnailHandoff(
        cacheKey = documentThumbnailCacheKey(DocumentId),
        thumbnailUri = "secure/thumbnail-$DocumentId.jpg",
        crop = NormalizedBoundsUi(0f, 0f, 1f, 1f)
    )

    private companion object {
        const val DocumentId = 42L
        const val DetailEntry = "detail-42"
    }
}
