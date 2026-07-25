package com.rafaelpaula.beamdocs.documents.ui.list.home

import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.HomeViewCounts
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDashboardContentTest {

    @Test
    fun `empty Home state is used when no documents exist even if folders do`() {
        assertEquals(HomeContentState.Empty, homeContentStateFor(documentCount = 0))
    }

    @Test
    fun `single document Home state shows the contextual next-step helper`() {
        assertEquals(HomeContentState.SingleDocument, homeContentStateFor(documentCount = 1))
    }

    @Test
    fun `two or more documents hide the onboarding helper`() {
        assertEquals(HomeContentState.Populated, homeContentStateFor(documentCount = 2))
        assertEquals(HomeContentState.Populated, homeContentStateFor(documentCount = 12))
    }

    @Test
    fun `view all is hidden when all documents fit in the Home preview`() {
        assertFalse(shouldShowViewAllDocuments(totalDocumentCount = 5, visibleDocumentCount = 5))
    }

    @Test
    fun `view all is shown when Home omits documents from the preview`() {
        assertTrue(shouldShowViewAllDocuments(totalDocumentCount = 6, visibleDocumentCount = 5))
    }

    @Test
    fun `quick access stays hidden without folders or unfiled documents`() {
        assertFalse(
            shouldShowHomeQuickAccess(
                folders = emptyList(),
                counts = HomeViewCounts(unfiled = 0)
            )
        )
    }

    @Test
    fun `quick access appears when folders exist`() {
        assertTrue(
            shouldShowHomeQuickAccess(
                folders = listOf(FolderItem(id = 1L, name = "Work", createdAt = 1L)),
                counts = HomeViewCounts(unfiled = 0)
            )
        )
    }

    @Test
    fun `quick access appears when unfiled documents exist`() {
        assertTrue(
            shouldShowHomeQuickAccess(
                folders = emptyList(),
                counts = HomeViewCounts(unfiled = 2)
            )
        )
    }
}
