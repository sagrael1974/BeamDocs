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
            currentFilter = FolderFilter.All,
            categoryFilter = null,
            quickFilter = null
        )

        assertFalse(actualResult)
    }

    @Test
    fun `empty concrete folder hides document header toolbar`() {
        assertTrue(
            shouldHideHeaderToolbarForEmptyFolder(
                isSearchMode = false,
                currentFilter = FolderFilter.Folder(id = 7L, name = "test"),
                documentCount = 0
            )
        )
        assertFalse(
            shouldHideHeaderToolbarForEmptyFolder(
                isSearchMode = true,
                currentFilter = FolderFilter.Folder(id = 7L, name = "test"),
                documentCount = 0
            )
        )
        assertFalse(
            shouldHideHeaderToolbarForEmptyFolder(
                isSearchMode = false,
                currentFilter = FolderFilter.Folder(id = 7L, name = "test"),
                documentCount = 1
            )
        )
    }
}
