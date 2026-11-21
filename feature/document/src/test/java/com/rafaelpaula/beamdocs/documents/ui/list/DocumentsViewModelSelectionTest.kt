package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.analytics.AnalyticsTracker
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions

/**
 * Characterization of top-level entry, selection and selection analytics in [DocumentsViewModel]
 * (maintainability plan F1, criteria 1, 5 and 8). Pins today's behaviour before the ViewModel is
 * split per destination; nested-list and Home entry are pinned in [DocumentsViewModelThumbnailTest].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DocumentsViewModelSelectionTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `entering Folders clears query and selection and starts with the full library filters`() = runTest(dispatcher) {
        val viewModel = createDocumentsViewModel(dispatcher, FakeDocumentsRepository(threeDocuments()))
        narrowTheList(viewModel)

        viewModel.enterTopLevel(DocumentsTopLevelMode.Folders)

        assertTopLevelEntryState(viewModel)
    }

    @Test
    fun `entering Favorites clears query and selection and lists only favorites`() = runTest(dispatcher) {
        val viewModel = createDocumentsViewModel(dispatcher, FakeDocumentsRepository(threeDocuments()))
        narrowTheList(viewModel)

        viewModel.enterTopLevel(DocumentsTopLevelMode.Favorites)

        assertTopLevelEntryState(viewModel)
        val state = viewModel.uiState.filterIsInstance<DocumentsUiState.Success>().first()
        assertEquals(listOf(2L), state.documents.map { it.id })
    }

    @Test
    fun `toggling a document adds it and toggling it again removes it`() = runTest(dispatcher) {
        val viewModel = createDocumentsViewModel(dispatcher, FakeDocumentsRepository(threeDocuments()))

        viewModel.onAction(DocumentsAction.ToggleSelection(1L))
        assertEquals(setOf(1L), viewModel.selectedDocumentIds.value)
        viewModel.onAction(DocumentsAction.ToggleSelection(2L))
        assertEquals(setOf(1L, 2L), viewModel.selectedDocumentIds.value)
        viewModel.onAction(DocumentsAction.ToggleSelection(1L))
        assertEquals(setOf(2L), viewModel.selectedDocumentIds.value)
    }

    @Test
    fun `ClearSelection empties the selection`() = runTest(dispatcher) {
        val viewModel = createDocumentsViewModel(dispatcher, FakeDocumentsRepository(threeDocuments()))
        viewModel.onAction(DocumentsAction.ToggleSelection(1L))
        viewModel.onAction(DocumentsAction.ToggleSelection(2L))

        viewModel.onAction(DocumentsAction.ClearSelection)

        assertEquals(emptySet<Long>(), viewModel.selectedDocumentIds.value)
    }

    @Test
    fun `DeleteSelected asks to confirm the selection read at dispatch`() = runTest(dispatcher) {
        val viewModel = createDocumentsViewModel(dispatcher, FakeDocumentsRepository(threeDocuments()))
        val delivered = recordDeliveredEvents(viewModel)
        viewModel.onAction(DocumentsAction.ToggleSelection(1L))
        viewModel.onAction(DocumentsAction.ToggleSelection(2L))

        viewModel.onAction(DocumentsAction.DeleteSelected)
        changeSelectionBeforeTheActionRuns(viewModel)
        runCurrent()

        assertEquals(
            listOf<DocumentsEvent>(DocumentsEvent.RequestDeleteConfirmation(listOf(1L, 2L))),
            delivered.map { it.event }
        )
    }

    @Test
    fun `ShareSelected shares the selection read at dispatch`() = runTest(dispatcher) {
        val viewModel = createDocumentsViewModel(dispatcher, FakeDocumentsRepository(threeDocuments()))
        val delivered = recordDeliveredEvents(viewModel)
        viewModel.onAction(DocumentsAction.ToggleSelection(1L))
        viewModel.onAction(DocumentsAction.ToggleSelection(2L))

        viewModel.onAction(DocumentsAction.ShareSelected)
        changeSelectionBeforeTheActionRuns(viewModel)
        runCurrent()

        val shared = delivered.single().event as DocumentsEvent.ShareSelectedDocuments
        assertEquals(listOf(1L, 2L), shared.documents.map { it.id })
    }

    /**
     * Only the rows selected at dispatch move, but the selection is cleared as a whole afterwards,
     * so a row selected while the move ran is deselected without being moved.
     */
    @Test
    fun `MoveToFolder moves the selection read at dispatch and then clears the whole selection`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(threeDocuments())
        val viewModel = createDocumentsViewModel(dispatcher, repository)
        viewModel.onAction(DocumentsAction.ToggleSelection(1L))
        viewModel.onAction(DocumentsAction.ToggleSelection(2L))

        viewModel.onAction(DocumentsAction.MoveToFolder(folderId = 10L))
        changeSelectionBeforeTheActionRuns(viewModel)
        runCurrent()

        val folderById = repository.documents.value.associate { it.id to it.folderId }
        assertEquals(mapOf(1L to 10L, 2L to 10L, 3L to null), folderById)
        assertEquals(emptySet<Long>(), viewModel.selectedDocumentIds.value)
    }

    @Test
    fun `selection analytics report the first selected row and the count that was cleared`() = runTest(dispatcher) {
        val analytics = mock<AnalyticsTracker>()
        val viewModel = createDocumentsViewModel(dispatcher, FakeDocumentsRepository(threeDocuments()), analytics = analytics)

        viewModel.onAction(DocumentsAction.ToggleSelection(1L))
        viewModel.onAction(DocumentsAction.ToggleSelection(2L))
        viewModel.onAction(DocumentsAction.ClearSelection)
        viewModel.onAction(DocumentsAction.ClearSelection)
        viewModel.onAction(DocumentsAction.ToggleSelection(3L))
        viewModel.onAction(DocumentsAction.ToggleSelection(3L))

        inOrder(analytics) {
            verify(analytics).trackSelectionStarted(1)
            verify(analytics).trackSelectionCleared(2)
            verify(analytics).trackSelectionStarted(1)
            verify(analytics).trackSelectionCleared(1)
        }
        verifyNoMoreInteractions(analytics)
    }

    @Test
    fun `entering a top level with a selection reports the selection as cleared`() = runTest(dispatcher) {
        val analytics = mock<AnalyticsTracker>()
        val viewModel = createDocumentsViewModel(dispatcher, FakeDocumentsRepository(threeDocuments()), analytics = analytics)
        viewModel.onAction(DocumentsAction.ToggleSelection(1L))
        viewModel.onAction(DocumentsAction.ToggleSelection(2L))

        viewModel.enterTopLevel(DocumentsTopLevelMode.Folders)

        inOrder(analytics) {
            verify(analytics).trackSelectionStarted(1)
            verify(analytics).trackSelectionCleared(2)
        }
        verifyNoMoreInteractions(analytics)
    }

    @Test
    fun `a successful bulk move reports the completed move and then the cleared selection`() = runTest(dispatcher) {
        val analytics = mock<AnalyticsTracker>()
        val viewModel = createDocumentsViewModel(dispatcher, FakeDocumentsRepository(threeDocuments()), analytics = analytics)
        viewModel.onAction(DocumentsAction.ToggleSelection(1L))
        viewModel.onAction(DocumentsAction.ToggleSelection(2L))

        viewModel.onAction(DocumentsAction.MoveToFolder(folderId = 10L))
        runCurrent()

        inOrder(analytics) {
            verify(analytics).trackSelectionStarted(1)
            verify(analytics).trackBulkMoveCompleted(2, "folder")
            verify(analytics).trackSelectionCleared(2)
        }
        verifyNoMoreInteractions(analytics)
    }

    @Test
    fun `opening the bulk move reports the selection count and the single move reports no count`() = runTest(dispatcher) {
        val analytics = mock<AnalyticsTracker>()
        val viewModel = createDocumentsViewModel(dispatcher, FakeDocumentsRepository(threeDocuments()), analytics = analytics)
        viewModel.onAction(DocumentsAction.ToggleSelection(1L))
        viewModel.onAction(DocumentsAction.ToggleSelection(2L))

        viewModel.onAction(DocumentsAction.BulkMoveOpened)
        viewModel.onAction(DocumentsAction.SingleMoveOpened(documentId = 3L))

        inOrder(analytics) {
            verify(analytics).trackSelectionStarted(1)
            verify(analytics).trackBulkMoveOpened(2)
            verify(analytics).trackSingleMoveOpened()
        }
        verifyNoMoreInteractions(analytics)
    }

    private fun narrowTheList(viewModel: DocumentsViewModel) {
        viewModel.setSearchQuery("Invoice")
        viewModel.onAction(DocumentsAction.SetFilter(FolderFilter.Folder(7L, "Folder 1")))
        viewModel.onAction(DocumentsAction.SetCategoryFilter("invoice"))
        viewModel.onAction(DocumentsAction.SetQuickFilter(QuickFilter.Receipts))
        viewModel.onAction(DocumentsAction.ToggleSelection(1L))
        viewModel.onAction(DocumentsAction.ToggleSelection(2L))
    }

    private fun assertTopLevelEntryState(viewModel: DocumentsViewModel) {
        assertEquals("", viewModel.searchQuery.value)
        assertEquals(emptySet<Long>(), viewModel.selectedDocumentIds.value)
        assertEquals(FolderFilter.All, viewModel.currentFilter.value)
        assertNull(viewModel.categoryFilter.value)
        assertNull(viewModel.quickFilter.value)
    }

    /** Runs between the dispatch and the action's coroutine: deselects 1, selects 3. */
    private fun changeSelectionBeforeTheActionRuns(viewModel: DocumentsViewModel) {
        viewModel.onAction(DocumentsAction.ToggleSelection(1L))
        viewModel.onAction(DocumentsAction.ToggleSelection(3L))
    }

    private fun threeDocuments() = listOf(
        viewModelTestDocument(id = 1L, thumbnailRef = null),
        viewModelTestDocument(id = 2L, thumbnailRef = null, folderId = 7L, isFavorite = true),
        viewModelTestDocument(id = 3L, thumbnailRef = null)
    )
}
