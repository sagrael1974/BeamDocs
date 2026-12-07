package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * LIST_ENTRY_MOTION_PLAN.md L2: only a change of the page key is a new page. Everything else is an
 * in-list change of the page on screen, which may move its rows.
 */
class DocumentsPageKeyTest {

    @Test
    fun `typing, renaming the open folder and selecting stay on the same page`() {
        val open = binding(filters(folder = FolderFilter.Folder(FOLDER_A, "Old")))

        val typing = open.copy(filters = open.filters.copy(searchQuery = "inv"))
        val renamed = open.copy(filters = open.filters.copy(currentFilter = FolderFilter.Folder(FOLDER_A, "New")))

        assertEquals(open.pageKey, typing.pageKey)
        assertEquals(open.pageKey, renamed.pageKey)
        assertEquals(
            open.pageKey.surface,
            open.modesOf(DocumentsUiState.Loading, selectedIds = setOf(1L), DocumentsSegment.All).surface
        )
    }

    @Test
    fun `every other view input is a new page`() {
        val folderA = binding(filters(folder = FolderFilter.Folder(FOLDER_A, "A")))

        listOf(
            folderA.copy(filters = folderA.filters.copy(sortOrder = SortOrder.NAME_ASC)),
            folderA.copy(filters = folderA.filters.copy(currentFilter = FolderFilter.Folder(FOLDER_B, "B"))),
            folderA.copy(filters = folderA.filters.copy(quickFilter = QuickFilter.Recent)),
            folderA.copy(filters = folderA.filters.copy(categoryFilter = "category")),
            folderA.copy(topLevelMode = DocumentsTopLevelMode.Home)
        ).forEach { other -> assertNotEquals(folderA.pageKey, other.pageKey) }
    }

    @Test
    fun `a dashboard or hub and a list over the same view are different pages`() {
        val start = binding(filters(), mode = DocumentsTopLevelMode.Home)
        val allDocuments = start.copy(forceDocumentList = true)
        val hub = binding(filters())
        val unfiled = binding(filters(folder = FolderFilter.Unfiled))

        assertEquals(DocumentsSurface.Start, start.pageKey.surface)
        assertEquals(DocumentsSurface.DocumentList, allDocuments.pageKey.surface)
        assertNotEquals(start.pageKey, allDocuments.pageKey)
        assertEquals(DocumentsSurface.FoldersHub, hub.pageKey.surface)
        assertEquals(DocumentsSurface.DocumentList, unfiled.pageKey.surface)
    }

    @Test
    fun `a held page keeps its key until the requested page is presented`() {
        val entry = DocumentsRouteEntry(topLevelMode = DocumentsTopLevelMode.Folders)
        val hold = DocumentsPageHold()
        fun present(requested: DocumentsFilterBinding, resultFilters: DocumentsFilterBinding): DocumentsPageKey {
            val result = DocumentsUiState.Success(documents = emptyList(), identity = requestedIdentityOf(entry, resultFilters))
            val page = hold.present(requestedIdentityOf(entry, requested), requested, result).also(hold::onPresented)
            return binding(requested).presenting(page).pageKey
        }
        val folderA = filters(folder = FolderFilter.Folder(FOLDER_A, "A"))
        val folderB = filters(folder = FolderFilter.Folder(FOLDER_B, "B"))

        val keyA = present(requested = folderA, resultFilters = folderA)
        val whileHeld = present(requested = folderB, resultFilters = folderA)
        val keyB = present(requested = folderB, resultFilters = folderB)

        assertEquals(keyA, whileHeld)
        assertEquals(binding(folderB).pageKey, keyB)
        assertNotEquals(keyA, keyB)
    }

    @Test
    fun `the key does not print the category`() {
        assertEquals("[documents-page-key]", binding(filters(category = "category")).pageKey.toString())
    }

    private fun filters(
        folder: FolderFilter = FolderFilter.All,
        category: String? = null
    ): DocumentsFilterBinding =
        DocumentsFilterBinding(
            searchQuery = "",
            documentListFilter = null,
            currentFilter = folder,
            categoryFilter = category,
            quickFilter = null,
            sortOrder = SortOrder.DATE_DESC
        )

    private fun binding(
        filters: DocumentsFilterBinding,
        mode: DocumentsTopLevelMode = DocumentsTopLevelMode.Folders
    ): DocumentsScreenBinding =
        DocumentsScreenBinding(
            topLevelMode = mode,
            forceDocumentList = false,
            sortOrder = filters.sortOrder,
            folders = emptyList(),
            filters = filters,
            importAction = DocumentsImportAction(enabled = true, onClick = {}),
            folderSearch = FolderHubSearchBinding(
                query = "",
                uiState = FolderHubSearchUiState(rawQuery = ""),
                createdFromSearch = null,
                tabReselectionVersion = 0,
                onQueryChange = {}
            ),
            callbacks = DocumentsListCallbacks(
                onAction = {},
                onDocumentPressStart = {},
                thumbnails = ThumbnailCallbacks(onRequest = { _, _ -> }, onLoadFailed = { _, _ -> }),
                onDocumentMenuExpandedChange = {}
            ),
            canNavigateBackFromDocumentList = false,
            onNavigateBack = {}
        )

    private companion object {
        const val FOLDER_A = 10L
        const val FOLDER_B = 20L
    }
}
