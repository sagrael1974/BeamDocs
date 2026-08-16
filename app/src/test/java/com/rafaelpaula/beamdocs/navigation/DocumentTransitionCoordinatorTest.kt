package com.rafaelpaula.beamdocs.navigation

import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSharedElement
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentThumbnailHandoff
import com.rafaelpaula.beamdocs.documents.ui.contract.NormalizedBoundsUi
import com.rafaelpaula.beamdocs.documents.ui.contract.documentThumbnailCacheKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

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
    fun `a cancelled return restores Detail chrome`() {
        val coordinator = DocumentTransitionCoordinator()
        coordinator.beginDetailEntry()
        coordinator.completeDetailEntry()

        coordinator.beginReturnTransition(documentId = 42L)
        coordinator.cancelReturnTransition()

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
    fun `a long source card identity remains intact in the shared thumbnail key`() {
        val longItemKey = "documents-search-unassigned-document-42-with-a-deliberately-long-card-title"
        val origin = origin(documentId = 42L, sourceItemKey = longItemKey)

        assertEquals(longItemKey, origin.sharedThumbnailKey.sourceItemKey)
        assertEquals(DocumentSharedElement.Thumbnail, origin.sharedThumbnailKey.element)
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

        coordinator.beginReturnTransition(documentId = 42L)
        coordinator.completeDetailEntry()

        assertEquals(DocumentFlowChromeState.ExitingDetail, coordinator.chromeState)
        assertTrue(coordinator.originFor(42L) != null)
    }

    @Test
    fun `return never activates the shared transition even when the exact source remains placed`() {
        val coordinator = DocumentTransitionCoordinator()
        val origin = origin(documentId = 42L)
        coordinator.begin(origin, handoff(documentId = 42L))
        coordinator.onSourceThumbnailBoundsChanged(origin.sharedThumbnailKey, hasValidBounds = true)

        assertTrue(!coordinator.beginReturnTransition(documentId = 42L))
        assertNull(coordinator.activeSharedThumbnailKeyFor(42L))
    }

    @Test
    fun `destroyed source entry still falls back to a local Detail fade`() {
        val coordinator = DocumentTransitionCoordinator()
        val origin = origin(
            documentId = 42L,
            sourceState = Lifecycle.State.DESTROYED
        )
        coordinator.begin(origin, handoff(documentId = 42L))
        coordinator.onSourceThumbnailBoundsChanged(origin.sharedThumbnailKey, hasValidBounds = true)

        assertTrue(!coordinator.beginReturnTransition(documentId = 42L))
        assertNull(coordinator.activeSharedThumbnailKeyFor(42L))
        assertEquals(DocumentFlowChromeState.ExitingDetail, coordinator.chromeState)
    }

    @Test
    fun `entry keeps thumbnail shared element inactive until return`() {
        val coordinator = DocumentTransitionCoordinator()
        val origin = origin(documentId = 42L, sourceItemKey = "home-document-42")
        coordinator.begin(origin, handoff(documentId = 42L))

        assertNull(coordinator.activeSharedThumbnailKeyFor(42L))
        assertNull(coordinator.activeSharedThumbnailKeyFor(43L))
    }

    @Test
    fun `process recreation starts without origin handoff or hidden chrome state`() {
        val coordinator = DocumentTransitionCoordinator()

        assertEquals(DocumentFlowChromeState.List, coordinator.chromeState)
        assertNull(coordinator.originFor(42L))
        assertNull(coordinator.thumbnailHandoffFor(42L))
        assertNull(coordinator.activeSharedThumbnailKeyFor(42L))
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
        assertNull(coordinator.activeSharedThumbnailKeyFor(42L))
    }

    private fun origin(
        documentId: Long,
        sourceItemKey: String = "start-document-$documentId",
        sourceState: Lifecycle.State = Lifecycle.State.CREATED
    ) = DocumentTransitionOrigin(
        documentId = documentId,
        sourceBackStackEntry = sourceEntry(documentId, sourceState),
        sourceItemKey = sourceItemKey,
        contentScale = ContentScale.Crop,
        topLevelDestinationKey = TopLevelDestinationKey.Home
    )

    private fun handoff(documentId: Long) = DocumentThumbnailHandoff(
        cacheKey = documentThumbnailCacheKey(documentId),
        thumbnailUri = "secure/thumbnail-$documentId.jpg",
        crop = FullCrop
    )

    private fun sourceEntry(documentId: Long, sourceState: Lifecycle.State): NavBackStackEntry {
        val lifecycle = mock<Lifecycle> {
            on { currentState } doReturn sourceState
        }
        return mock {
            on { id } doReturn "document-source-$documentId"
            on { this.lifecycle } doReturn lifecycle
        }
    }

    private companion object {
        val FullCrop = NormalizedBoundsUi(0f, 0f, 1f, 1f)
    }
}
