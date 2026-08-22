package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    fun `each bulk move request raises the version the screen watches`() {
        val state = DocumentsRouteState()

        assertEquals(0, state.bulkMoveRequestVersion)
        state.requestBulkMove()
        state.requestBulkMove()

        assertEquals(2, state.bulkMoveRequestVersion)
    }

    @Test
    fun `folders created from search are announced with rising versions`() {
        val state = DocumentsRouteState()

        assertNull(state.folderCreatedFromSearch)
        state.onFolderCreatedFromSearch(folder(id = 1L, name = "Invoices"))
        val first = checkNotNull(state.folderCreatedFromSearch)
        state.onFolderCreatedFromSearch(folder(id = 2L, name = "Receipts"))
        val second = checkNotNull(state.folderCreatedFromSearch)

        assertEquals(1, first.version)
        assertEquals(2, second.version)
        assertEquals(2L, second.folder.id)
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

    private fun folder(id: Long, name: String): FolderItem =
        FolderItem(id = id, name = name, createdAt = 0L)
}
