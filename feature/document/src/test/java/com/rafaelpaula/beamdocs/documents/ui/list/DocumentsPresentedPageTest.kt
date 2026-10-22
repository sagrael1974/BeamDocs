package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** LIST_ENTRY_MOTION_PLAN.md L1: a route presents only a page whose rows belong to its own view. */
class DocumentsPresentedPageTest {

    private val folders = DocumentsRouteEntry(topLevelMode = DocumentsTopLevelMode.Folders)
    private val favorites = DocumentsRouteEntry(topLevelMode = DocumentsTopLevelMode.Favorites)
    private val start = DocumentsRouteEntry(topLevelMode = DocumentsTopLevelMode.Home)
    private val unfiledList = DocumentsRouteEntry(
        topLevelMode = DocumentsTopLevelMode.Folders,
        documentListFilter = DocumentListFilter.UNASSIGNED
    )

    private val inA = document(id = 1L, folderId = FOLDER_A)
    private val inB = document(id = 2L, folderId = FOLDER_B)
    private val inC = document(id = 3L, folderId = FOLDER_C)
    private val unfiled = document(id = 4L, folderId = null)
    private val favorite = document(id = 5L, folderId = FOLDER_A, isFavorite = true)
    private val library = listOf(inA, inB, inC, unfiled, favorite)

    @Test
    fun `hub to folder never presents a card outside the folder`() {
        val route = RouteHold(folders)
        val hub = route.request(filters()).deliver(result(folders, filters(), library))

        val requested = route.request(filters(folder = folderA()))
        val whileLoading = requested.deliver(result(folders, filters(), library))
        val arrived = requested.deliver(result(folders, filters(folder = folderA()), listOf(inA, favorite)))

        assertSame(hub.uiState, whileLoading.uiState)
        assertEquals(FolderFilter.All, whileLoading.filters.currentFilter)
        assertEquals(folderA(), arrived.filters.currentFilter)
        assertTrue(arrived.documents.all { it.folderId == FOLDER_A })
        listOf(hub, whileLoading, arrived).forEach { page -> assertOwnView(folders, page) }
    }

    @Test
    fun `favorites from another tab never presents a non-favorite card`() {
        val route = RouteHold(favorites)
        val leftByTheList = filters(folder = FolderFilter.Unfiled)

        val firstFrame = route.request(leftByTheList, entryResetPending = true)
            .deliver(result(unfiledList, leftByTheList, listOf(unfiled)))
        val entered = route.request(filters())
        val stillForeign = entered.deliver(result(unfiledList, leftByTheList, listOf(unfiled)))
        val arrived = entered.deliver(result(favorites, filters(), listOf(favorite)))

        assertEquals(DocumentsUiState.Loading, firstFrame.uiState)
        assertEquals(DocumentsUiState.Loading, stillForeign.uiState)
        assertEquals(listOf(favorite), arrived.documents)
        assertTrue(arrived.documents.all { it.isFavorite })
    }

    @Test
    fun `rapid A then B then C keeps A until C's own result`() {
        val route = RouteHold(folders)
        val pageA = route.request(filters(folder = folderA()))
            .deliver(result(folders, filters(folder = folderA()), listOf(inA)))

        route.request(filters(folder = folderB())).deliver(result(folders, filters(folder = folderA()), listOf(inA)))
        val requestC = route.request(filters(folder = folderC()))
        val lateB = requestC.deliver(result(folders, filters(folder = folderB()), listOf(inB)))
        val pageC = requestC.deliver(result(folders, filters(folder = folderC()), listOf(inC)))

        assertSame(pageA.uiState, lateB.uiState)
        assertEquals(folderA(), lateB.filters.currentFilter)
        assertEquals(listOf(inC), pageC.documents)
        assertEquals(folderC(), pageC.filters.currentFilter)
    }

    @Test
    fun `a route's first composition with a foreign result shows its neutral opening state`() {
        val route = RouteHold(unfiledList)
        val leftByStart = filters()

        val firstFrame = route.request(leftByStart, entryResetPending = true)
            .deliver(result(start.copy(documentListFilter = DocumentListFilter.ALL), leftByStart, library))

        assertEquals(DocumentsUiState.Loading, firstFrame.uiState)
        assertEquals(FolderFilter.Unfiled, firstFrame.filters.currentFilter)
        assertNull(route.hold.held)
    }

    @Test
    fun `a new result for the same view replaces the page in place`() {
        val route = RouteHold(folders)
        val request = route.request(filters(folder = folderA()))
        val before = request.deliver(result(folders, filters(folder = folderA()), listOf(inA, favorite)))

        val afterDelete = request.deliver(result(folders, filters(folder = folderA()), listOf(favorite)))

        assertEquals(before.filters, afterDelete.filters)
        assertEquals(listOf(favorite), afterDelete.documents)
        assertSame(afterDelete, route.hold.held)
    }

    @Test
    fun `the top bar shows the held folder until the requested folder is presented`() {
        val route = RouteHold(folders)
        route.request(filters(folder = folderA(), sort = SortOrder.NAME_ASC))
            .deliver(result(folders, filters(folder = folderA(), sort = SortOrder.NAME_ASC), listOf(inA)))
        val requestB = route.request(filters(folder = folderB()))

        val held = binding(filters(folder = folderB())).presenting(
            requestB.deliver(result(folders, filters(folder = folderA(), sort = SortOrder.NAME_ASC), listOf(inA)))
        )
        val presented = binding(filters(folder = folderB())).presenting(
            requestB.deliver(result(folders, filters(folder = folderB()), listOf(inB)))
        )

        assertEquals(folderA(), held.filters.currentFilter)
        assertEquals(SortOrder.NAME_ASC, held.sortOrder)
        assertEquals(folderB(), presented.filters.currentFilter)
        assertEquals(SortOrder.DATE_DESC, presented.sortOrder)
    }

    @Test
    fun `back before the folder result returns the hub at once and the late result is never presented`() {
        val route = RouteHold(folders)
        val hubResult = result(folders, filters(), library)
        route.request(filters()).deliver(hubResult)
        route.request(filters(folder = folderA())).deliver(hubResult)

        val backAgain = route.request(filters())
        val atOnce = backAgain.deliver(hubResult)
        val late = backAgain.deliver(result(folders, filters(folder = folderA()), listOf(inA)))

        assertSame(hubResult, atOnce.uiState)
        assertSame(hubResult, late.uiState)
        assertEquals(FolderFilter.All, late.filters.currentFilter)
    }

    @Test
    fun `a folder renamed while open stays the same page under its new name`() {
        val route = RouteHold(folders)
        val open = result(folders, filters(folder = FolderFilter.Folder(FOLDER_A, "Old")), listOf(inA))
        route.request(filters(folder = FolderFilter.Folder(FOLDER_A, "Old"))).deliver(open)

        val renamed = route.request(filters(folder = FolderFilter.Folder(FOLDER_A, "New"))).deliver(open)

        assertSame(open, renamed.uiState)
        assertEquals(FolderFilter.Folder(FOLDER_A, "New"), renamed.filters.currentFilter)
    }

    @Test
    fun `typing keeps presenting the same view's latest result under the live query`() {
        val route = RouteHold(unfiledList)
        val unfiltered = result(unfiledList, filters(folder = FolderFilter.Unfiled), listOf(unfiled))
        route.request(filters(folder = FolderFilter.Unfiled)).deliver(unfiltered)

        val typing = route.request(filters(folder = FolderFilter.Unfiled, query = "inv")).deliver(unfiltered)

        assertSame(unfiltered, typing.uiState)
        assertEquals("inv", typing.filters.searchQuery)
    }

    @Test
    fun `start's preview is never held as results of a search`() {
        val route = RouteHold(start)
        route.request(filters()).deliver(homeResult(listOf(inA)))
        val leftByAFolder = result(folders, filters(folder = folderB()), listOf(inB))

        val typing = route.request(filters(query = "inv")).deliver(leftByAFolder)

        assertEquals(DocumentsUiState.Loading, typing.uiState)
        assertEquals("inv", typing.filters.searchQuery)
    }

    @Test
    fun `an empty result is a page of its own view only`() {
        val route = RouteHold(favorites)
        val emptyLibrary = DocumentsUiState.Empty(requestedIdentityOf(folders, filters()))

        val foreign = route.request(filters()).deliver(emptyLibrary)
        val own = route.request(filters()).deliver(DocumentsUiState.Empty(requestedIdentityOf(favorites, filters())))

        assertEquals(DocumentsUiState.Loading, foreign.uiState)
        assertTrue(own.uiState is DocumentsUiState.Empty)
    }

    @Test
    fun `the error replaces any page and a retry starts from the neutral state`() {
        val route = RouteHold(folders)
        route.request(filters(folder = folderA())).deliver(result(folders, filters(folder = folderA()), listOf(inA)))
        val error = DocumentsUiState.Error(R.string.error_load_failed)

        val failed = route.request(filters(folder = folderB())).deliver(error)
        val retrying = route.request(filters(folder = folderB())).deliver(DocumentsUiState.Loading)

        assertSame(error, failed.uiState)
        assertNull(route.hold.held)
        assertEquals(DocumentsUiState.Loading, retrying.uiState)
        assertEquals(folderB(), retrying.filters.currentFilter)
    }

    @Test
    fun `the requested view is the entry's own until its entry effect has reset the state`() {
        val live = filters(folder = folderA(), query = "left", quick = QuickFilter.Recent, category = "cat")

        val pending = requestedFiltersOf(unfiledList, live, entryResetPending = true)

        assertEquals(filters(folder = FolderFilter.Unfiled), pending)
        assertSame(live, requestedFiltersOf(unfiledList, live, entryResetPending = false))
        assertEquals(
            DocumentsTopLevelMode.Home,
            (requestedIdentityOf(unfiledList, pending) as DocumentsResultIdentity.Library).topLevelMode
        )
    }

    @Test
    fun `an identity answers only its own view`() {
        val view = requestedIdentityOf(folders, filters(folder = FolderFilter.Folder(FOLDER_A, "Old")))

        assertTrue(view.answers(requestedIdentityOf(folders, filters(folder = FolderFilter.Folder(FOLDER_A, "New")))))
        assertTrue(view.answers(requestedIdentityOf(folders, filters(folder = folderA(), query = "x"))))
        assertFalse(view.answers(requestedIdentityOf(folders, filters(folder = folderB()))))
        assertFalse(view.answers(requestedIdentityOf(folders, filters(folder = folderA(), sort = SortOrder.NAME_ASC))))
        assertFalse(view.answers(requestedIdentityOf(favorites, filters(folder = folderA()))))
        assertFalse(view.answers(DocumentsResultIdentity.HomePreview))
        assertEquals(DocumentsResultIdentity.HomePreview, requestedIdentityOf(start, filters()))
        assertEquals("[documents-result-identity]", view.toString())
    }

    /** A route's hold driven frame by frame, as the composition and its side effect drive it. */
    private class RouteHold(val entry: DocumentsRouteEntry) {
        val hold = DocumentsPageHold()

        fun request(live: DocumentsFilterBinding, entryResetPending: Boolean = false): Request =
            Request(requestedFiltersOf(entry, live, entryResetPending))

        inner class Request(private val filters: DocumentsFilterBinding) {
            fun deliver(result: DocumentsUiState): DocumentsPresentedPage =
                hold.present(requestedIdentityOf(entry, filters), filters, result).also(hold::onPresented)
        }
    }

    private fun assertOwnView(entry: DocumentsRouteEntry, page: DocumentsPresentedPage) {
        val identity = page.uiState.resultIdentity ?: return
        assertTrue(identity.answers(requestedIdentityOf(entry, page.filters)))
    }

    private val DocumentsPresentedPage.documents: List<DocumentUiModel>
        get() = (uiState as DocumentsUiState.Success).documents

    private fun result(
        entry: DocumentsRouteEntry,
        filters: DocumentsFilterBinding,
        documents: List<DocumentUiModel>
    ): DocumentsUiState.Success =
        DocumentsUiState.Success(documents = documents, identity = requestedIdentityOf(entry, filters))

    private fun homeResult(documents: List<DocumentUiModel>): DocumentsUiState.Success =
        DocumentsUiState.Success(documents = documents, identity = DocumentsResultIdentity.HomePreview)

    private fun filters(
        folder: FolderFilter = FolderFilter.All,
        query: String = "",
        quick: QuickFilter? = null,
        category: String? = null,
        sort: SortOrder = SortOrder.DATE_DESC
    ): DocumentsFilterBinding =
        DocumentsFilterBinding(
            searchQuery = query,
            documentListFilter = null,
            currentFilter = folder,
            categoryFilter = category,
            quickFilter = quick,
            sortOrder = sort
        )

    private fun binding(filters: DocumentsFilterBinding): DocumentsScreenBinding =
        DocumentsScreenBinding(
            topLevelMode = DocumentsTopLevelMode.Folders,
            forceDocumentList = false,
            sortOrder = filters.sortOrder,
            folders = emptyList(),
            filters = filters,
            importAction = DocumentsImportAction(enabled = true, onClick = {}),
            folderSearch = FolderHubSearchBinding(
                query = "",
                uiState = com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubSearchUiState(rawQuery = ""),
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

    private fun folderA() = FolderFilter.Folder(FOLDER_A, "A")
    private fun folderB() = FolderFilter.Folder(FOLDER_B, "B")
    private fun folderC() = FolderFilter.Folder(FOLDER_C, "C")

    private fun document(id: Long, folderId: Long?, isFavorite: Boolean = false): DocumentUiModel =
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
            extractedText = null,
            folderId = folderId,
            isFavorite = isFavorite
        )

    private companion object {
        const val FOLDER_A = 10L
        const val FOLDER_B = 20L
        const val FOLDER_C = 30L
    }
}
