package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Which results a covered Start tab draws on a throwaway scroll state (App Flow, search overlay), and
 * when a folder list draws on its search state (App Flow, folder interior item 7).
 */
class DocumentsContentListStateTest {

    @Test
    fun `a query's result on Start draws on the throwaway state`() {
        listOf(DocumentsSearchSurface.Home).forEach { surface ->
            assertTrue(drawsCoveredQueryResult(surface, library(query = "beta")))
            assertTrue("spaces are a query", drawsCoveredQueryResult(surface, library(query = "  ")))
        }
    }

    @Test
    fun `the tab's own view and the states without a result draw on the saved state`() {
        listOf(DocumentsSearchSurface.Home).forEach { surface ->
            assertFalse(drawsCoveredQueryResult(surface, library(query = "")))
            assertFalse(drawsCoveredQueryResult(surface, DocumentsResultIdentity.HomePreview))
            assertFalse("loading and the error have no identity", drawsCoveredQueryResult(surface, null))
        }
        assertFalse(drawsCoveredQueryResult(DocumentsSearchSurface.Home, DocumentsUiState.Loading.resultIdentity))
        assertFalse(drawsCoveredQueryResult(DocumentsSearchSurface.Home, DocumentsUiState.Error(0).resultIdentity))
    }

    @Test
    fun `a zero-hit query's empty result draws on the throwaway state`() {
        val empty = DocumentsUiState.Empty(identity = library(query = "beta"))

        assertTrue(drawsCoveredQueryResult(DocumentsSearchSurface.Home, empty.resultIdentity))
    }

    @Test
    fun `a folder list draws on its search state while Search is open, also with no query`() {
        folderLists.forEach { (name, list) ->
            DocumentsTopLevelMode.entries.forEach { mode ->
                assertTrue("$name $mode", drawsFolderSearchState(list, isSearchMode = true, identity = library(query = "", mode = mode)))
                assertTrue("$name $mode, no identity", drawsFolderSearchState(list, isSearchMode = true, identity = null))
            }
        }
    }

    @Test
    fun `a folder list draws a query's result on its search state, also with Search closed`() {
        folderLists.forEach { (name, list) ->
            DocumentsTopLevelMode.entries.forEach { mode ->
                listOf(true, false).forEach { searchOpen ->
                    assertTrue("$name $mode $searchOpen", drawsFolderSearchState(list, searchOpen, library(query = "beta", mode = mode)))
                    assertTrue("$name $mode $searchOpen: spaces are a query", drawsFolderSearchState(list, searchOpen, library(query = "  ", mode = mode)))
                    val empty = DocumentsUiState.Empty(identity = library(query = "beta", mode = mode))
                    assertTrue("$name $mode $searchOpen: zero hits", drawsFolderSearchState(list, searchOpen, empty.resultIdentity))
                }
            }
        }
    }

    @Test
    fun `a folder list draws its own view on the saved state once Search is closed and the query gone`() {
        folderLists.forEach { (name, list) ->
            DocumentsTopLevelMode.entries.forEach { mode ->
                assertFalse("$name $mode", drawsFolderSearchState(list, isSearchMode = false, identity = library(query = "", mode = mode)))
            }
            assertFalse("$name loading", drawsFolderSearchState(list, false, DocumentsUiState.Loading.resultIdentity))
            assertFalse("$name error", drawsFolderSearchState(list, false, DocumentsUiState.Error(0).resultIdentity))
        }
    }

    @Test
    fun `the rule reads the result's identity, never the live query field`() {
        folderLists.forEach { (name, list) ->
            val typed = list.copy(searchQuery = "beta")
            assertFalse("$name: typed, result still blank", drawsFolderSearchState(typed, isSearchMode = false, identity = library(query = "")))
            assertTrue("$name: field cleared, result still filtered", drawsFolderSearchState(list, isSearchMode = false, identity = library(query = "beta")))
        }
    }

    @Test
    fun `nested lists, drill-downs and the Dokumenty root always draw on the saved state`() {
        val otherLists = listOf(
            "nested Wszystkie" to filters(documentListFilter = DocumentListFilter.ALL),
            "nested Ostatnie" to filters(documentListFilter = DocumentListFilter.RECENT),
            "quick filter Bez folderu" to filters(quickFilter = QuickFilter.Unfiled),
            "quick filter Ostatnie" to filters(quickFilter = QuickFilter.Recent),
            "category" to filters(categoryFilter = "invoice"),
            "Dokumenty root" to filters()
        )
        otherLists.forEach { (name, list) ->
            listOf(true, false).forEach { searchOpen ->
                listOf("", "beta").forEach { query ->
                    assertFalse("$name $searchOpen '$query'", drawsFolderSearchState(list, searchOpen, library(query)))
                }
            }
        }
        val root = documentsSearchSurfaceOf(DocumentsTopLevelMode.Folders, forceDocumentList = false, hasActiveViewFilter = false)
        val drillDown = documentsSearchSurfaceOf(DocumentsTopLevelMode.Home, forceDocumentList = false, hasActiveViewFilter = true)
        val nested = documentsSearchSurfaceOf(DocumentsTopLevelMode.Home, forceDocumentList = true, hasActiveViewFilter = false)
        assertEquals(DocumentsSearchSurface.Folders, root)
        listOf(root, drillDown, nested).forEach { surface ->
            assertFalse("$surface: no covered result", drawsCoveredQueryResult(surface, library(query = "beta")))
        }
    }

    private val folderLists = listOf(
        "folder" to filters(currentFilter = FolderFilter.Folder(id = 7, name = "Dom")),
        "unfiled of Pokaż" to filters(currentFilter = FolderFilter.Unfiled),
        "nested Bez folderu" to filters(documentListFilter = DocumentListFilter.UNASSIGNED)
    )

    private fun library(
        query: String,
        mode: DocumentsTopLevelMode = DocumentsTopLevelMode.Home
    ) = DocumentsResultIdentity.Library(
        topLevelMode = mode,
        folder = FolderFilter.All,
        quickFilter = null,
        categoryFilter = null,
        searchQuery = query,
        sortOrder = SortOrder.DATE_DESC
    )

    private fun filters(
        currentFilter: FolderFilter = FolderFilter.All,
        documentListFilter: DocumentListFilter? = null,
        quickFilter: QuickFilter? = null,
        categoryFilter: String? = null
    ) = DocumentsFilterBinding(
        searchQuery = "",
        documentListFilter = documentListFilter,
        currentFilter = currentFilter,
        categoryFilter = categoryFilter,
        quickFilter = quickFilter,
        sortOrder = SortOrder.DATE_DESC
    )
}
