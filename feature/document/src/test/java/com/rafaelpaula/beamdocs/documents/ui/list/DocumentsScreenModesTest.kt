package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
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
    fun `home search hides the dashboard and keeps the inline search surface`() {
        val modes = modesOf(
            topLevelMode = DocumentsTopLevelMode.Home,
            uiState = DocumentsUiState.Success(documents = listOf(document(id = 1L))),
            searchQuery = "invoice"
        )

        assertTrue(modes.isHomeInlineSearchActive)
        assertFalse(modes.showHomeDashboard)
    }

    @Test
    fun `empty home shows the welcome state only outside selection and forced list`() {
        val welcome = modesOf(
            topLevelMode = DocumentsTopLevelMode.Home,
            uiState = DocumentsUiState.Empty
        )
        val selecting = modesOf(
            topLevelMode = DocumentsTopLevelMode.Home,
            uiState = DocumentsUiState.Empty,
            selectedIds = setOf(1L)
        )
        val forcedList = modesOf(
            topLevelMode = DocumentsTopLevelMode.Home,
            uiState = DocumentsUiState.Empty,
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
        assertEquals(DocumentsContentState.Loading, home.contentState)
    }

    @Test
    fun `selection and drill-down leave every root surface`() {
        val drillDown = modesOf(
            topLevelMode = DocumentsTopLevelMode.Folders,
            uiState = DocumentsUiState.Success(documents = emptyList()),
            currentFilter = FolderFilter.Folder(id = 7L, name = "Taxes")
        )
        val selection = modesOf(
            topLevelMode = DocumentsTopLevelMode.Favorites,
            uiState = DocumentsUiState.Success(documents = emptyList()),
            selectedIds = setOf(3L)
        )

        assertTrue(drillDown.hasActiveHomeDrillDown)
        assertFalse(drillDown.isAtTopLevelRoot)
        assertFalse(drillDown.isFoldersRoot)
        assertFalse(drillDown.showFoldersRoot)
        assertTrue(selection.isSelectionMode)
        assertFalse(selection.isFavoritesRoot)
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
        quickFilter: QuickFilter? = null
    ): DocumentsScreenModes =
        documentsScreenModesOf(
            topLevelMode = topLevelMode,
            uiState = uiState,
            forceDocumentList = forceDocumentList,
            searchQuery = searchQuery,
            selectedIds = selectedIds,
            currentFilter = currentFilter,
            categoryFilter = categoryFilter,
            quickFilter = quickFilter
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
