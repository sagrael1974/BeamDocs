package com.rafaelpaula.beamdocs.documents.ui.list.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDashboardContentTest {

    @Test
    fun `view all is hidden when all documents fit in the Home preview`() {
        assertFalse(shouldShowViewAllDocuments(totalDocumentCount = 5, visibleDocumentCount = 5))
    }

    @Test
    fun `view all is shown when Home omits documents from the preview`() {
        assertTrue(shouldShowViewAllDocuments(totalDocumentCount = 6, visibleDocumentCount = 5))
    }
}
