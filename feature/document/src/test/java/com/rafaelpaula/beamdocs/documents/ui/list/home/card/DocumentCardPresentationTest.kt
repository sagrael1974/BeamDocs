package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentCardPresentationTest {

    @Test
    fun aFolderDrillDownDrawsNoFolderBadge() {
        val presentation = documentCardPresentationForList(
            base = DocumentCardPresentation.Standard,
            currentFilter = FolderFilter.Folder(id = 2L, name = "Finanse"),
            documentListFilter = null
        )

        assertEquals(DocumentCardPresentation.FolderScoped, presentation)
        assertFalse(presentation.showsFolder)
    }

    @Test
    fun theNestedUnfiledRouteDrawsNoFolderBadge() {
        val presentation = documentCardPresentationForList(
            base = DocumentCardPresentation.Standard,
            currentFilter = FolderFilter.Unfiled,
            documentListFilter = DocumentListFilter.UNASSIGNED
        )

        assertFalse(presentation.showsFolder)
    }

    @Test
    fun theWholeLibraryAndItsChipsKeepTheBadge() {
        listOf(null, DocumentListFilter.ALL, DocumentListFilter.RECENT).forEach { listFilter ->
            val presentation = documentCardPresentationForList(
                base = DocumentCardPresentation.Standard,
                currentFilter = FolderFilter.All,
                documentListFilter = listFilter
            )
            assertEquals("list $listFilter", DocumentCardPresentation.Standard, presentation)
            assertTrue("list $listFilter", presentation.showsFolder)
        }
    }

    @Test
    fun scopingKeepsTheFavoriteMarkerAndTheFullMenu() {
        val scoped = DocumentCardPresentation.FolderScoped

        assertEquals(DocumentCardPresentation.Standard.showsFavoriteMarker, scoped.showsFavoriteMarker)
        assertEquals(DocumentCardPresentation.Standard.menuScope, scoped.menuScope)
    }

    @Test
    fun aSurfaceOtherThanStandardIsNeverReplaced() {
        val presentation = documentCardPresentationForList(
            base = DocumentCardPresentation.RemindersList,
            currentFilter = FolderFilter.Folder(id = 2L, name = "Finanse"),
            documentListFilter = null
        )

        assertEquals(DocumentCardPresentation.RemindersList, presentation)
    }
}
