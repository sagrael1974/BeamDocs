package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import org.junit.Assert.assertEquals
import org.junit.Test

/** Whether the loading Start keeps its search field (UI System, Start loading). */
class HomeLoadingHeaderTest {

    @Test
    fun `nothing known yet keeps the title alone`() {
        assertEquals(false, after(DocumentsUiState.Loading))
    }

    @Test
    fun `a preview or a query's result with documents keeps the field, also with zero hits`() {
        assertEquals(true, after(success(DocumentsResultIdentity.HomePreview, all = 3), DocumentsUiState.Loading))
        assertEquals(true, after(success(library("beta"), all = 3), DocumentsUiState.Loading))
        assertEquals("zero hits carry the library's count", true, after(success(library("zz"), all = 3, hits = 0), DocumentsUiState.Loading))
    }

    @Test
    fun `an empty library, an empty result and the error clear it`() {
        val positive = success(DocumentsResultIdentity.HomePreview, all = 3)
        assertEquals(false, after(positive, DocumentsUiState.Empty(DocumentsResultIdentity.HomePreview), DocumentsUiState.Loading))
        assertEquals(false, after(positive, DocumentsUiState.Empty(library("beta")), DocumentsUiState.Loading))
        assertEquals(false, after(positive, success(DocumentsResultIdentity.HomePreview, all = 0), DocumentsUiState.Loading))
        assertEquals(false, after(positive, success(library("beta"), all = 0, hits = 0), DocumentsUiState.Loading))
        assertEquals(false, after(positive, DocumentsUiState.Error(0), DocumentsUiState.Loading))
    }

    @Test
    fun `a result of another view or without identity does not count`() {
        val favorites = library("", topLevelMode = DocumentsTopLevelMode.Favorites)
        assertEquals(false, after(success(favorites, all = 3), DocumentsUiState.Loading))
        assertEquals(false, after(success(null, all = 3), DocumentsUiState.Loading))
    }

    @Test
    fun `the Start loading header stands in for the plain list's only in selection on a Start known to have documents`() {
        val selected = setOf(1L)
        val loadingStart = startModes(DocumentsUiState.Loading, selectedIds = emptySet())
        val loadingSelection = startModes(DocumentsUiState.Loading, selectedIds = selected)

        assertEquals(true, loadingStart.showsStartLoadingHeader(startHasDocuments = false))
        assertEquals(true, loadingSelection.showsStartLoadingHeader(startHasDocuments = true))
        assertEquals(false, loadingSelection.showsStartLoadingHeader(startHasDocuments = false))
        assertEquals(
            false,
            startModes(success(DocumentsResultIdentity.HomePreview, all = 3), selected).showsStartLoadingHeader(true)
        )
        val favorites = documentsScreenModesOf(
            topLevelMode = DocumentsTopLevelMode.Favorites,
            uiState = DocumentsUiState.Loading,
            forceDocumentList = false,
            searchQuery = "",
            selectedIds = selected,
            currentFilter = FolderFilter.All,
            categoryFilter = null,
            quickFilter = null,
            rootSegment = DocumentsSegment.All
        )
        assertEquals(false, favorites.showsStartLoadingHeader(startHasDocuments = true))
    }

    private fun startModes(uiState: DocumentsUiState, selectedIds: Set<Long>) = documentsScreenModesOf(
        topLevelMode = DocumentsTopLevelMode.Home,
        uiState = uiState,
        forceDocumentList = false,
        searchQuery = "",
        selectedIds = selectedIds,
        currentFilter = FolderFilter.All,
        categoryFilter = null,
        quickFilter = null,
        rootSegment = DocumentsSegment.All
    )

    private fun after(vararg states: DocumentsUiState): Boolean =
        states.fold(false) { remembered, state -> startLibraryHasDocumentsAfter(remembered, state) }

    private fun success(identity: DocumentsResultIdentity?, all: Int, hits: Int = all) = DocumentsUiState.Success(
        documents = List(hits) { index -> document(index.toLong()) },
        homeViewCounts = HomeViewCounts(all = all),
        identity = identity
    )

    private fun library(query: String, topLevelMode: DocumentsTopLevelMode = DocumentsTopLevelMode.Home) =
        DocumentsResultIdentity.Library(
            topLevelMode = topLevelMode,
            folder = FolderFilter.All,
            quickFilter = null,
            categoryFilter = null,
            searchQuery = query,
            sortOrder = SortOrder.DATE_DESC
        )

    private fun document(id: Long) = DocumentUiModel(
        id = id,
        fileName = "document-$id.pdf",
        displayName = "Synthetic document $id",
        formattedDate = "1. Jan 2026",
        pageCount = 1,
        thumbnailUri = null,
        fileUri = "file:///document-$id.pdf",
        formattedSize = "1 MB",
        ocrStatus = com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus.DONE,
        extractedText = null,
        folderName = null,
        folderId = null,
        isFavorite = false
    )
}
