package com.rafaelpaula.beamdocs.documents.ui.list.components

import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import org.junit.Assert.assertEquals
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
}
