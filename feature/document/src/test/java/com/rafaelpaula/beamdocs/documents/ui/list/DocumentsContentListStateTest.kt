package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which results a covered Start tab draws on a throwaway scroll state (App Flow, search overlay). */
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
    fun `Folders, a drill-down and a nested list always draw on the saved state`() {
        val query = library(query = "beta")
        val folders = documentsSearchSurfaceOf(DocumentsTopLevelMode.Folders, forceDocumentList = false, hasActiveViewFilter = false)
        val drillDown = documentsSearchSurfaceOf(DocumentsTopLevelMode.Home, forceDocumentList = false, hasActiveViewFilter = true)
        val nested = documentsSearchSurfaceOf(DocumentsTopLevelMode.Home, forceDocumentList = true, hasActiveViewFilter = false)
        listOf(folders, drillDown, nested).forEach { surface ->
            assertFalse("$surface", drawsCoveredQueryResult(surface, query))
        }
    }

    private fun library(query: String) = DocumentsResultIdentity.Library(
        topLevelMode = DocumentsTopLevelMode.Home,
        folder = FolderFilter.All,
        quickFilter = null,
        categoryFilter = null,
        searchQuery = query,
        sortOrder = SortOrder.DATE_DESC
    )

    private fun filters(query: String) = DocumentsFilterBinding(
        searchQuery = query,
        documentListFilter = null,
        currentFilter = FolderFilter.All,
        categoryFilter = null,
        quickFilter = null,
        sortOrder = SortOrder.DATE_DESC
    )
}
