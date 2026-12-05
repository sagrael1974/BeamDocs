package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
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

    /** AC3: an entering Start that has not taken over yet reads its preview under any foreign filter. */
    @Test
    fun `entering start chooses the preview under the filters of the surface it takes over from`() {
        foreignFilters.forEach { (name, live) ->
            assertTrue(name, collectsHomePreview(start, live, entryResetPending = true, hasTakenOver = false))
        }
    }

    /** AC3: once Start owns the state, its own filter or query reads the library, as before. */
    @Test
    fun `start that took over reads the library under its own filter or query`() {
        foreignFilters.forEach { (name, live) ->
            assertFalse(name, collectsHomePreview(start, live, entryResetPending = false, hasTakenOver = true))
        }
        assertTrue(collectsHomePreview(start, clean, entryResetPending = false, hasTakenOver = true))
    }

    /**
     * AC3: a leaving Start, whose entry is pending again because the next surface took over, chooses
     * from the live filters exactly as the rule without the takeover did.
     */
    @Test
    fun `leaving start chooses from the live filters as before`() {
        (foreignFilters + ("clean" to clean)).forEach { (name, live) ->
            assertEquals(
                name,
                liveChoice(start, live),
                collectsHomePreview(start, live, entryResetPending = true, hasTakenOver = true)
            )
        }
    }

    /** AC3: every nested list and every other tab reads the library, taken over or not. */
    @Test
    fun `nested lists and other tabs always read the library`() {
        val entries = DocumentListFilter.entries.map { filter ->
            DocumentsRouteEntry(DocumentsTopLevelMode.Home, documentListFilter = filter)
        } + listOf(
            DocumentsRouteEntry(DocumentsTopLevelMode.Favorites),
            DocumentsRouteEntry(DocumentsTopLevelMode.Folders)
        )
        val takeovers = listOf(true to false, true to true, false to false, false to true)
        entries.forEach { entry ->
            (foreignFilters + ("clean" to clean)).forEach { (name, live) ->
                takeovers.forEach { (pending, takenOver) ->
                    assertFalse(
                        "$entry $name pending=$pending takenOver=$takenOver",
                        collectsHomePreview(entry, live, entryResetPending = pending, hasTakenOver = takenOver)
                    )
                }
            }
        }
    }

    private val start = DocumentsRouteEntry(DocumentsTopLevelMode.Home)

    private val clean = DocumentsFilterBinding(
        searchQuery = "",
        documentListFilter = null,
        currentFilter = FolderFilter.All,
        categoryFilter = null,
        quickFilter = null,
        sortOrder = SortOrder.DATE_DESC
    )

    private val foreignFilters: List<Pair<String, DocumentsFilterBinding>> = listOf(
        "recent" to clean.copy(quickFilter = QuickFilter.Recent),
        "unfiled" to clean.copy(currentFilter = FolderFilter.Unfiled),
        "folder" to clean.copy(currentFilter = FolderFilter.Folder(id = 7L, name = "test")),
        "query" to clean.copy(searchQuery = "invoice"),
        "category" to clean.copy(categoryFilter = "receipts")
    )

    private fun liveChoice(entry: DocumentsRouteEntry, live: DocumentsFilterBinding): Boolean =
        shouldUseHomeRecentState(
            topLevelMode = entry.topLevelMode,
            documentListFilter = entry.documentListFilter,
            searchQuery = live.searchQuery,
            currentFilter = live.currentFilter,
            categoryFilter = live.categoryFilter,
            quickFilter = live.quickFilter
        )

    private fun folder(id: Long, name: String): FolderItem =
        FolderItem(id = id, name = name, createdAt = 0L)
}
