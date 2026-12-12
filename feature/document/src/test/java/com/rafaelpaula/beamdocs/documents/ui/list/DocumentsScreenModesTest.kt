package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentsScreenModesTest {

    @Test
    fun `home root with documents shows the dashboard`() {
        val modes = modesOf(
            topLevelMode = DocumentsTopLevelMode.Home,
            uiState = DocumentsUiState.Success(documents = listOf(document(id = 1L)))
        )

        assertTrue(modes.isHomeRoot)
        assertTrue(modes.showHomeDashboard)
        assertFalse(modes.showHomeEmptyWelcome)
        assertTrue(modes.hasDocumentsForOverflow)
        assertEquals(DocumentsContentState.Success, modes.contentState)
    }

    @Test
    fun `home search keeps the dashboard under the search overlay`() {
        val modes = modesOf(
            topLevelMode = DocumentsTopLevelMode.Home,
            uiState = DocumentsUiState.Success(documents = listOf(document(id = 1L))),
            searchQuery = "invoice"
        )

        assertTrue(modes.isHomeInlineSearchActive)
        assertTrue(modes.showHomeDashboard)
    }

    @Test
    fun `empty home shows the welcome state only outside selection and forced list`() {
        val welcome = modesOf(
            topLevelMode = DocumentsTopLevelMode.Home,
            uiState = DocumentsUiState.Empty()
        )
        val selecting = modesOf(
            topLevelMode = DocumentsTopLevelMode.Home,
            uiState = DocumentsUiState.Empty(),
            selectedIds = setOf(1L)
        )
        val forcedList = modesOf(
            topLevelMode = DocumentsTopLevelMode.Home,
            uiState = DocumentsUiState.Empty(),
            forceDocumentList = true
        )

        assertTrue(welcome.showHomeEmptyWelcome)
        assertFalse(selecting.showHomeEmptyWelcome)
        assertFalse(forcedList.showHomeEmptyWelcome)
    }

    @Test
    fun `loading folders renders the hub instead of a spinner`() {
        val folders = modesOf(
            topLevelMode = DocumentsTopLevelMode.Folders,
            uiState = DocumentsUiState.Loading
        )
        val home = modesOf(
            topLevelMode = DocumentsTopLevelMode.Home,
            uiState = DocumentsUiState.Loading
        )

        assertEquals(DocumentsContentState.Empty, folders.contentState)
        assertTrue(folders.showFoldersRoot)
        assertEquals(DocumentsContentState.HomeLoading, home.contentState)
    }

    @Test
    fun `the dokumenty root renders the segment it is on, the list also while selecting`() {
        val loaded = DocumentsUiState.Success(documents = listOf(document(id = 1L)))
        val all = modesOf(DocumentsTopLevelMode.Folders, loaded, rootSegment = DocumentsSegment.All)
        val allSelecting = modesOf(
            DocumentsTopLevelMode.Folders,
            loaded,
            selectedIds = setOf(1L),
            rootSegment = DocumentsSegment.All
        )
        val hub = modesOf(DocumentsTopLevelMode.Folders, loaded, rootSegment = DocumentsSegment.Folders)
        val hubSelecting = modesOf(
            DocumentsTopLevelMode.Folders,
            loaded,
            selectedIds = setOf(1L),
            rootSegment = DocumentsSegment.Folders
        )

        assertEquals(DocumentsSurface.FoldersHub, all.surface)
        assertTrue(all.isFoldersRoot)
        assertTrue(all.showAllDocumentsRoot)
        assertFalse(all.showFoldersRoot)
        assertTrue(allSelecting.showAllDocumentsRoot)
        assertFalse(allSelecting.isFoldersRoot)
        assertTrue(hub.isFoldersRoot)
        assertTrue(hub.showFoldersRoot)
        assertFalse(hub.showAllDocumentsRoot)
        assertFalse(hubSelecting.showFoldersRoot)
        assertFalse(hubSelecting.showAllDocumentsRoot)
    }

    @Test
    fun `wszystkie keeps loading and empty on its root but leaves an error to the retry page`() {
        fun all(uiState: DocumentsUiState) =
            modesOf(DocumentsTopLevelMode.Folders, uiState, rootSegment = DocumentsSegment.All)

        assertTrue(all(DocumentsUiState.Loading).showAllDocumentsRoot)
        assertEquals(DocumentsContentState.Empty, all(DocumentsUiState.Loading).contentState)
        assertTrue(all(DocumentsUiState.Empty()).showAllDocumentsRoot)
        assertFalse(all(DocumentsUiState.Error(0)).showAllDocumentsRoot)
        assertEquals(DocumentsContentState.Error, all(DocumentsUiState.Error(0)).contentState)
    }

    @Test
    fun `a drill-down and the other tabs never show the dokumenty root`() {
        val loaded = DocumentsUiState.Success(documents = listOf(document(id = 1L)))
        val drillDown = modesOf(
            DocumentsTopLevelMode.Folders,
            loaded,
            currentFilter = FolderFilter.Folder(7L, "Folder"),
            rootSegment = DocumentsSegment.All
        )
        val start = modesOf(DocumentsTopLevelMode.Home, loaded, rootSegment = DocumentsSegment.All)
        listOf(drillDown, start).forEach { modes ->
            assertFalse(modes.showAllDocumentsRoot)
            assertFalse(modes.showFoldersRoot)
        }
    }

    @Test
    fun `loading start keeps the start header without welcome or spinner`() {
        val modes = modesOf(
            topLevelMode = DocumentsTopLevelMode.Home,
            uiState = DocumentsUiState.Loading
        )

        assertEquals(DocumentsContentState.HomeLoading, modes.contentState)
        assertTrue(modes.isHomeRoot)
        assertFalse(modes.showHomeEmptyWelcome)
        assertFalse(modes.showHomeDashboard)
        assertFalse(modes.hasDocumentsForOverflow)
    }

    @Test
    fun `loading outside the start root keeps the list spinner`() {
        val forcedList = modesOf(
            topLevelMode = DocumentsTopLevelMode.Home,
            uiState = DocumentsUiState.Loading,
            forceDocumentList = true
        )
        val search = modesOf(
            topLevelMode = DocumentsTopLevelMode.Home,
            uiState = DocumentsUiState.Loading,
            searchQuery = "invoice"
        )

        assertEquals(DocumentsContentState.Loading, forcedList.contentState)
        assertEquals(DocumentsContentState.Loading, search.contentState)
    }

    @Test
    fun `selection and drill-down leave every root surface`() {
        val drillDown = modesOf(
            topLevelMode = DocumentsTopLevelMode.Folders,
            uiState = DocumentsUiState.Success(documents = emptyList()),
            currentFilter = FolderFilter.Folder(id = 7L, name = "Taxes")
        )
        val selection = modesOf(
            topLevelMode = DocumentsTopLevelMode.Home,
            uiState = DocumentsUiState.Success(documents = emptyList()),
            selectedIds = setOf(3L)
        )

        assertTrue(drillDown.hasActiveHomeDrillDown)
        assertFalse(drillDown.isAtTopLevelRoot)
        assertFalse(drillDown.isFoldersRoot)
        assertFalse(drillDown.showFoldersRoot)
        assertTrue(selection.isSelectionMode)
        assertFalse(selection.isHomeRoot)
    }

    @Test
    fun `category filter counts as a drill-down`() {
        val modes = modesOf(
            topLevelMode = DocumentsTopLevelMode.Home,
            uiState = DocumentsUiState.Success(documents = emptyList()),
            categoryFilter = "receipt"
        )

        assertTrue(modes.hasActiveHomeDrillDown)
        assertFalse(modes.isHomeRoot)
        assertFalse(modes.showHomeDashboard)
    }

    @Test
    fun `a folder list with a folder total of 0 offers no Search`() {
        val modes = folderModesOf(DocumentsUiState.Success(documents = emptyList(), homeViewCounts = HomeViewCounts(inView = 0)))

        assertFalse(modes.folderListOffersSearch)
    }

    @Test
    fun `a folder list with rows offers Search`() {
        val modes = folderModesOf(
            DocumentsUiState.Success(documents = listOf(document(id = 1L)), homeViewCounts = HomeViewCounts(inView = 1))
        )

        assertTrue(modes.folderListOffersSearch)
    }

    @Test
    fun `a no-hit result in a folder with documents keeps Search`() {
        val modes = folderModesOf(
            DocumentsUiState.Success(documents = emptyList(), homeViewCounts = HomeViewCounts(inView = 3)),
            searchQuery = "no hit"
        )

        assertFalse(modes.hasDocumentsForOverflow)
        assertTrue(modes.folderListOffersSearch)
    }

    @Test
    fun `a loading or failed folder list keeps Search`() {
        assertTrue(folderModesOf(DocumentsUiState.Loading).folderListOffersSearch)
        assertTrue(folderModesOf(DocumentsUiState.Error(messageRes = 1)).folderListOffersSearch)
    }

    @Test
    fun `empty folder toolbar stays hidden only outside search`() {
        assertTrue(
            shouldHideHeaderToolbarForEmptyFolder(
                isSearchMode = false,
                currentFilter = FolderFilter.Folder(id = 1L, name = "Taxes"),
                documentCount = 0
            )
        )
        assertFalse(
            shouldHideHeaderToolbarForEmptyFolder(
                isSearchMode = true,
                currentFilter = FolderFilter.Folder(id = 1L, name = "Taxes"),
                documentCount = 0
            )
        )
        assertFalse(
            shouldHideHeaderToolbarForEmptyFolder(
                isSearchMode = false,
                currentFilter = FolderFilter.All,
                documentCount = 0
            )
        )
    }

    private fun modesOf(
        topLevelMode: DocumentsTopLevelMode,
        uiState: DocumentsUiState,
        forceDocumentList: Boolean = false,
        searchQuery: String = "",
        selectedIds: Set<Long> = emptySet(),
        currentFilter: FolderFilter = FolderFilter.All,
        categoryFilter: String? = null,
        quickFilter: QuickFilter? = null,
        rootSegment: DocumentsSegment = DocumentsSegment.Folders
    ): DocumentsScreenModes =
        documentsScreenModesOf(
            topLevelMode = topLevelMode,
            uiState = uiState,
            forceDocumentList = forceDocumentList,
            searchQuery = searchQuery,
            selectedIds = selectedIds,
            currentFilter = currentFilter,
            categoryFilter = categoryFilter,
            quickFilter = quickFilter,
            rootSegment = rootSegment
        )

    private fun folderModesOf(uiState: DocumentsUiState, searchQuery: String = ""): DocumentsScreenModes =
        modesOf(
            topLevelMode = DocumentsTopLevelMode.Folders,
            uiState = uiState,
            forceDocumentList = true,
            searchQuery = searchQuery,
            currentFilter = FolderFilter.Folder(id = 7L, name = "Synthetic folder")
        )

    private fun document(id: Long): DocumentUiModel =
        DocumentUiModel(
            id = id,
            fileName = "Document $id.pdf",
            displayName = "Document $id",
            formattedDate = "today",
            pageCount = 1,
            thumbnailUri = null,
            fileUri = "/tmp/document_$id.pdf",
            formattedSize = "1 KB",
            ocrStatus = OcrStatus.DONE,
            extractedText = null
        )
}
