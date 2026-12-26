package com.rafaelpaula.beamdocs.documents.ui.list.components

import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentListEmptyStateTest {
    @Test
    fun `concrete folder without query uses folder empty state`() {
        assertEquals(
            DocumentListEmptyStateKind.Folder,
            documentListEmptyStateKind(
                query = "",
                currentFilter = FolderFilter.Folder(id = 7L, name = "test")
            )
        )
    }

    @Test
    fun `query takes search empty state even inside folder`() {
        assertEquals(
            DocumentListEmptyStateKind.SearchResults,
            documentListEmptyStateKind(
                query = "invoice",
                currentFilter = FolderFilter.Folder(id = 7L, name = "test")
            )
        )
    }

    @Test
    fun `non-folder empty views use default empty state`() {
        assertEquals(
            DocumentListEmptyStateKind.Default,
            documentListEmptyStateKind(
                query = "",
                currentFilter = FolderFilter.All
            )
        )
    }

    @Test
    fun `the art follows what the empty list says`() {
        fun art(
            query: String = "",
            list: DocumentListFilter? = null,
            filter: FolderFilter = FolderFilter.All,
            quick: QuickFilter? = null
        ) = filteredEmptyMessage(query, list, filter, quick).art

        assertEquals(FilteredEmptyArt.Search, art(query = "invoice", list = DocumentListFilter.ALL))
        assertEquals(FilteredEmptyArt.Illustration, art(list = DocumentListFilter.ALL))
        assertEquals(FilteredEmptyArt.Folder, art(list = DocumentListFilter.UNASSIGNED, filter = FolderFilter.Unfiled))
        assertEquals(FilteredEmptyArt.Folder, art(quick = QuickFilter.Unfiled))
        assertEquals(FilteredEmptyArt.Folder, art(filter = FolderFilter.Unfiled))
        assertEquals(FilteredEmptyArt.Folder, art(filter = FolderFilter.Folder(id = 7L, name = "test")))
        assertEquals(FilteredEmptyArt.Document, art(quick = QuickFilter.Receipts))
        assertEquals(FilteredEmptyArt.Document, art())
    }

    @Test
    fun `an empty list outside nested lists may offer the reset`() {
        assertTrue(emptyListOffersReset(documentListFilter = null))
    }

    @Test
    fun `an empty nested list offers no reset whatever its route`() {
        DocumentListFilter.entries.forEach { route ->
            assertFalse("nested $route", emptyListOffersReset(documentListFilter = route))
        }
        assertFalse(emptyListOffersReset(DocumentListFilter.ALL))
        assertFalse(emptyListOffersReset(DocumentListFilter.RECENT))
        assertFalse(emptyListOffersReset(DocumentListFilter.UNASSIGNED))
    }
}
