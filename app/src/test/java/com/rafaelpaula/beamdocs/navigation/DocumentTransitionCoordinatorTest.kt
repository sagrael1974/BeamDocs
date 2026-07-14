package com.rafaelpaula.beamdocs.navigation

import androidx.compose.ui.layout.ContentScale
import androidx.navigation.NavBackStackEntry
import com.rafaelpaula.beamdocs.documents.ui.viewer.DocumentThumbnailHandoff
import com.rafaelpaula.beamdocs.documents.ui.viewer.NormalizedBoundsUi
import com.rafaelpaula.beamdocs.documents.ui.viewer.documentThumbnailCacheKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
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

        coordinator.beginReturnTransition()
        coordinator.cancelReturnTransition()

        assertEquals(DocumentFlowChromeState.Detail, coordinator.chromeState)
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
    fun `cache miss keeps the handoff and matching first render releases it`() {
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

    private fun origin(documentId: Long) = DocumentTransitionOrigin(
        documentId = documentId,
        sourceBackStackEntry = mock<NavBackStackEntry>(),
        sourceItemKey = "start-document-$documentId",
        contentScale = ContentScale.Crop
    )

    private fun handoff(documentId: Long) = DocumentThumbnailHandoff(
        cacheKey = documentThumbnailCacheKey(documentId),
        crop = FullCrop
    )

    private companion object {
        val FullCrop = NormalizedBoundsUi(0f, 0f, 1f, 1f)
    }
}
