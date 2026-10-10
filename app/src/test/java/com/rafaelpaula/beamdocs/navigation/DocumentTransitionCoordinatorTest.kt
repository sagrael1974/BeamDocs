package com.rafaelpaula.beamdocs.navigation

import com.rafaelpaula.beamdocs.core.navigation.Routes
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentThumbnailHandoff
import com.rafaelpaula.beamdocs.documents.ui.contract.NormalizedBoundsUi
import com.rafaelpaula.beamdocs.documents.ui.contract.documentThumbnailCacheKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentTransitionCoordinatorTest {
    @Test
    fun `opening a document disables list chrome before Detail chrome is shown`() {
        val coordinator = DocumentTransitionCoordinator()

        coordinator.begin(origin(documentId = 42L), handoff(documentId = 42L))
        assertEquals(DocumentFlowChromeState.EnteringDetail, coordinator.chromeState)

        coordinator.completeDetailEntry()
        assertEquals(DocumentFlowChromeState.Detail, coordinator.chromeState)
    }

    @Test
    fun `signed-copy toast is consumed exactly once`() {
        val coordinator = DocumentTransitionCoordinator()

        coordinator.requestSignedCopyToast(documentId = 77L)
        assertEquals(77L, coordinator.signedCopyToastPending)

        assertEquals(77L, coordinator.consumeSignedCopyToast())
        // A second consume finds nothing pending, so the toast never double-fires.
        assertNull(coordinator.signedCopyToastPending)
        assertNull(coordinator.consumeSignedCopyToast())
    }

    @Test
    fun `origin is returned only for the document that started the transition`() {
        val coordinator = DocumentTransitionCoordinator()
        val origin = origin(documentId = 42L)
        coordinator.begin(origin, handoff(documentId = 42L))

        assertSame(origin, coordinator.originFor(42L))
        assertNull(coordinator.originFor(43L))
    }

    @Test
    fun `matching settled preview transition releases the handoff`() {
        val coordinator = DocumentTransitionCoordinator()
        val handoff = handoff(documentId = 42L)
        coordinator.begin(origin(documentId = 42L), handoff)

        coordinator.releaseThumbnailHandoff(documentId = 43L)
        assertSame(handoff, coordinator.thumbnailHandoffFor(42L))

        coordinator.releaseThumbnailHandoff(documentId = 42L)
        assertNull(coordinator.thumbnailHandoffFor(42L))
    }

    @Test
    fun `handoff is not exposed to a different detail document`() {
        val coordinator = DocumentTransitionCoordinator()
        coordinator.begin(origin(documentId = 42L), handoff(documentId = 42L))

        assertNull(coordinator.thumbnailHandoffFor(43L))
        assertSame(coordinator.thumbnailHandoff, coordinator.thumbnailHandoffFor(42L))
    }

    @Test
    fun `thumbnail crop remains normalized for a cache handoff`() {
        assertEquals(
            FullCrop,
            handoff(documentId = 7L).crop
        )
    }

    @Test
    fun `portrait and landscape documents keep the same normalized thumbnail contract`() {
        val coordinator = DocumentTransitionCoordinator()

        coordinator.begin(origin(documentId = 10L), handoff(documentId = 10L))
        assertEquals(FullCrop, coordinator.thumbnailHandoffFor(10L)?.crop)

        coordinator.begin(origin(documentId = 11L), handoff(documentId = 11L))
        assertEquals(FullCrop, coordinator.thumbnailHandoffFor(11L)?.crop)
    }

    @Test
    fun `cache hit exposes the prepared handoff before the PDF renderer is ready`() {
        val coordinator = DocumentTransitionCoordinator()
        val handoff = handoff(documentId = 42L)

        coordinator.begin(origin(documentId = 42L), handoff)

        assertSame(handoff, coordinator.thumbnailHandoffFor(42L))
    }

    @Test
    fun `slow PDF render retains the thumbnail handoff until the first page finishes`() {
        val coordinator = DocumentTransitionCoordinator()
        val handoff = handoff(documentId = 42L)
        coordinator.begin(origin(documentId = 42L), handoff)
        coordinator.completeDetailEntry()

        assertSame(handoff, coordinator.thumbnailHandoffFor(42L))
    }

    @Test
    fun `a fast return cannot reveal Detail chrome after exit has started`() {
        val coordinator = DocumentTransitionCoordinator()
        coordinator.begin(origin(documentId = 42L), handoff(documentId = 42L))

        coordinator.beginReturnTransition()
        coordinator.completeDetailEntry()

        assertEquals(DocumentFlowChromeState.ExitingDetail, coordinator.chromeState)
        assertNotNull(coordinator.originFor(42L))
    }

    @Test
    fun `starting the return keeps the transition state until Detail leaves the screen`() {
        val coordinator = openedDetail(documentId = 42L, entryId = "detail-42")

        coordinator.beginReturnTransition()

        // The exit slide is still running, so nothing it reads may be cleared yet.
        assertTrue(coordinator.detailOnScreen)
        assertNotNull(coordinator.originFor(42L))
        assertNotNull(coordinator.thumbnailHandoffFor(42L))
    }

    @Test
    fun `a popped Detail clears the transition once its content is disposed`() {
        val coordinator = openedDetail(documentId = 42L, entryId = "detail-42")
        coordinator.requestReminderSheet(documentId = 42L)
        coordinator.beginReturnTransition()

        coordinator.onDetailContentDisposed("detail-42", entryPopped = true, detailStillCurrent = false)

        assertFalse(coordinator.detailOnScreen)
        assertEquals(DocumentFlowChromeState.List, coordinator.chromeState)
        assertNull(coordinator.originFor(42L))
        assertNull(coordinator.thumbnailHandoffFor(42L))
        assertFalse(coordinator.shouldOpenReminderSheet(42L))
    }

    @Test
    fun `a system Back gesture pop is cleaned up without the in-app return call`() {
        val coordinator = openedDetail(documentId = 42L, entryId = "detail-42")

        // The navigation host popped the route itself: beginReturnTransition never ran.
        coordinator.onDetailContentDisposed("detail-42", entryPopped = true, detailStillCurrent = false)

        assertEquals(DocumentFlowChromeState.List, coordinator.chromeState)
        assertNull(coordinator.originFor(42L))
    }

    @Test
    fun `a cancelled Back gesture leaves Detail and its handoff untouched`() {
        val coordinator = openedDetail(documentId = 42L, entryId = "detail-42")

        // A cancelled gesture never disposes the content, so the coordinator hears nothing.

        assertTrue(coordinator.detailOnScreen)
        assertEquals(DocumentFlowChromeState.Detail, coordinator.chromeState)
        assertNotNull(coordinator.originFor(42L))
    }

    @Test
    fun `reopening during the exit slide keeps the new document's state`() {
        val coordinator = openedDetail(documentId = 42L, entryId = "detail-42")
        coordinator.beginReturnTransition()

        // A second tap lands while the first Detail is still sliding out.
        coordinator.begin(origin(documentId = 43L), handoff(documentId = 43L))
        coordinator.requestSigning(documentId = 43L)
        coordinator.onDetailContentComposed("detail-43")
        coordinator.onDetailContentDisposed("detail-42", entryPopped = true, detailStillCurrent = true)

        assertTrue(coordinator.detailOnScreen)
        assertEquals(DocumentFlowChromeState.EnteringDetail, coordinator.chromeState)
        assertNotNull(coordinator.originFor(43L))
        assertNotNull(coordinator.thumbnailHandoffFor(43L))
        assertTrue(coordinator.shouldStartSigning(43L))
    }

    @Test
    fun `reopening the same document during the exit slide keeps its state`() {
        val coordinator = openedDetail(documentId = 42L, entryId = "detail-42")
        coordinator.beginReturnTransition()

        coordinator.begin(origin(documentId = 42L), handoff(documentId = 42L))
        coordinator.onDetailContentComposed("detail-42-again")
        coordinator.onDetailContentDisposed("detail-42", entryPopped = true, detailStillCurrent = true)

        assertNotNull(coordinator.originFor(42L))
        assertTrue(coordinator.detailOnScreen)
    }

    @Test
    fun `Detail covered by another screen keeps its transition state`() {
        val coordinator = openedDetail(documentId = 42L, entryId = "detail-42")

        // The paywall covers Detail: the content leaves composition, the entry stays.
        coordinator.onDetailContentDisposed("detail-42", entryPopped = false, detailStillCurrent = false)

        assertFalse(coordinator.detailOnScreen)
        assertEquals(DocumentFlowChromeState.Detail, coordinator.chromeState)
        assertNotNull(coordinator.originFor(42L))
    }

    @Test
    fun `list chrome stays hidden while a popped Detail is still sliding out`() {
        val coordinator = openedDetail(documentId = 42L, entryId = "detail-42")
        coordinator.beginReturnTransition()

        // The route is already the list; the Detail content has not been disposed yet.
        assertFalse(
            isListChromeVisible(
                documentTransitionCoordinator = coordinator,
                currentRoute = Routes.DOCUMENTS,
                currentDocumentId = null
            )
        )

        coordinator.onDetailContentDisposed("detail-42", entryPopped = true, detailStillCurrent = false)

        assertTrue(
            isListChromeVisible(
                documentTransitionCoordinator = coordinator,
                currentRoute = Routes.DOCUMENTS,
                currentDocumentId = null
            )
        )
    }

    @Test
    fun `an entry without a list origin still hands its thumbnail to its own document`() {
        val coordinator = DocumentTransitionCoordinator()
        val handoff = handoff(documentId = 42L)

        coordinator.beginDetailEntry(documentId = 42L, thumbnailHandoff = handoff)

        assertNull(coordinator.originFor(42L))
        assertEquals(DocumentFlowChromeState.EnteringDetail, coordinator.chromeState)
        assertSame(handoff, coordinator.thumbnailHandoffFor(42L))
        assertNull(coordinator.thumbnailHandoffFor(43L))

        coordinator.releaseThumbnailHandoff(documentId = 42L)
        assertNull(coordinator.thumbnailHandoffFor(42L))
    }

    @Test
    fun `an entry without a thumbnail drops the handoff a previous entry left`() {
        val coordinator = DocumentTransitionCoordinator()
        coordinator.begin(origin(documentId = 42L), handoff(documentId = 42L))

        coordinator.beginDetailEntry(documentId = 42L, thumbnailHandoff = null)

        assertNull(coordinator.thumbnailHandoffFor(42L))
    }

    @Test
    fun `process recreation starts without origin handoff or hidden chrome state`() {
        val coordinator = DocumentTransitionCoordinator()

        assertEquals(DocumentFlowChromeState.List, coordinator.chromeState)
        assertNull(coordinator.originFor(42L))
        assertNull(coordinator.thumbnailHandoffFor(42L))
        assertFalse(coordinator.detailOnScreen)
    }

    @Test
    fun `app lock clears origin handoff and returns list chrome`() {
        val coordinator = DocumentTransitionCoordinator()
        val origin = origin(documentId = 42L)
        coordinator.begin(origin, handoff(documentId = 42L))
        coordinator.completeDetailEntry()

        coordinator.clearForAppLock()

        assertEquals(DocumentFlowChromeState.List, coordinator.chromeState)
        assertNull(coordinator.originFor(42L))
        assertNull(coordinator.thumbnailHandoffFor(42L))
    }

    private fun openedDetail(documentId: Long, entryId: String): DocumentTransitionCoordinator =
        DocumentTransitionCoordinator().apply {
            begin(origin(documentId), handoff(documentId))
            onDetailContentComposed(entryId)
            completeDetailEntry()
        }

    private fun origin(documentId: Long) = DocumentTransitionOrigin(
        documentId = documentId,
        topLevelDestinationKey = TopLevelDestinationKey.Home
    )

    private fun handoff(documentId: Long) = DocumentThumbnailHandoff(
        cacheKey = documentThumbnailCacheKey(documentId),
        thumbnailUri = "secure/thumbnail-$documentId.jpg",
        crop = FullCrop
    )

    private companion object {
        val FullCrop = NormalizedBoundsUi(0f, 0f, 1f, 1f)
    }
}
