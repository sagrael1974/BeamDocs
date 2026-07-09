package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentsRouteStateTest {
    @Test
    fun `document list all never uses home preview state`() {
        val actualResult = shouldUseHomeRecentState(
            topLevelMode = DocumentsTopLevelMode.Home,
            documentListFilter = DocumentListFilter.ALL,
            searchQuery = "",
            selectedIds = emptySet(),
            currentFilter = FolderFilter.All,
            categoryFilter = null,
            quickFilter = null
        )

        assertFalse(actualResult)
    }

    @Test
    fun `home root uses home preview state when navigation state is clean`() {
        val actualResult = shouldUseHomeRecentState(
            topLevelMode = DocumentsTopLevelMode.Home,
            documentListFilter = null,
            searchQuery = "",
            selectedIds = emptySet(),
            currentFilter = FolderFilter.All,
            categoryFilter = null,
            quickFilter = null
        )

        assertTrue(actualResult)
    }

    @Test
    fun `home root does not use home preview state when search is active`() {
        val actualResult = shouldUseHomeRecentState(
            topLevelMode = DocumentsTopLevelMode.Home,
            documentListFilter = null,
            searchQuery = "invoice",
            selectedIds = emptySet(),
            currentFilter = FolderFilter.All,
            categoryFilter = null,
            quickFilter = null
        )

        assertFalse(actualResult)
    }
}
