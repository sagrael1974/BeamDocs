package com.rafaelpaula.beamdocs.documents.ui.list.home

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
        assertFalse(shouldShowViewAllDocuments(totalDocumentCount = 7, visibleDocumentCount = 7))
    }

    @Test
    fun `view all is shown when Home omits documents from the preview`() {
        assertTrue(shouldShowViewAllDocuments(totalDocumentCount = 8, visibleDocumentCount = 7))
    }

    @Test
    fun `scroll action pill appears once Home header crosses its 16 dp threshold`() {
        assertFalse(hasHomeHeaderPassed(0, firstVisibleItemScrollOffset = 15, thresholdPx = 16f))
        assertTrue(hasHomeHeaderPassed(0, firstVisibleItemScrollOffset = 16, thresholdPx = 16f))
        assertTrue(hasHomeHeaderPassed(1, firstVisibleItemScrollOffset = 0, thresholdPx = 16f))
    }
}
