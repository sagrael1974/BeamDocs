package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class DocumentsViewModelThumbnailTest {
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
    fun `first success emits placeholder without resolving thumbnails`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(document(id = 1L, thumbnailRef = "secure/one.bdthumb"))
        )
        val viewModel = createViewModel(repository)

        val state = viewModel.uiState.filterIsInstance<DocumentsUiState.Success>().first()

        assertEquals(0, repository.resolveCallCount)
        assertEquals("secure/one.bdthumb", state.documents.single().thumbnailRef)
        assertNull(state.documents.single().thumbnailUri)
    }

    @Test
    fun `startup emits document content while maintenance cleanup and thumbnail resolves are pending`() = runTest(dispatcher) {
        val blockedCleanup = CompletableDeferred<List<Long>>()
        val documents = (1L..12L).map { id ->
            document(id = id, thumbnailRef = "secure/document-$id.bdthumb")
        }
        val repository = FakeDocumentsRepository(
            initialDocuments = documents,
            expiredDraftIdsResult = blockedCleanup
        )
        val thumbnailRepairScheduler = FakeThumbnailRepairScheduler()
        val viewModel = createViewModel(repository, thumbnailRepairScheduler = thumbnailRepairScheduler)

        val state = viewModel.uiState.filterIsInstance<DocumentsUiState.Success>().first()

        assertEquals(0, repository.expiredDraftSelectionCallCount)
        assertEquals(0, thumbnailRepairScheduler.enqueueCallCount)
        assertFalse(blockedCleanup.isCompleted)
        assertEquals(0, repository.resolveCallCount)
        assertEquals(documents.size, state.documents.size)
        state.documents.forEach { document ->
            assertNull(document.thumbnailUri)
            assertEquals("secure/document-${document.id}.bdthumb", document.thumbnailRef)
        }

        advanceTimeBy(2_500L)
        runCurrent()

        assertEquals(1, repository.expiredDraftSelectionCallCount)
        assertEquals(0, thumbnailRepairScheduler.enqueueCallCount)

        blockedCleanup.complete(emptyList())
        runCurrent()

        assertEquals(1, thumbnailRepairScheduler.enqueueCallCount)
    }

    @Test
    fun `home state uses recent documents query without loading full document list`() = runTest(dispatcher) {
        val documents = (1L..12L).map { id ->
            document(id = id, thumbnailRef = "secure/document-$id.bdthumb")
        }
        val repository = FakeDocumentsRepository(initialDocuments = documents)
        val viewModel = createViewModel(repository)

        val state = viewModel.homeUiState
            .filterIsInstance<DocumentsUiState.Success>()
            .first { it.documents.isNotEmpty() }

        assertEquals(0, repository.getDocumentsCallCount)
        assertEquals(listOf(6, 10), repository.recentDocumentLimits)
        assertEquals((1L..6L).toList(), state.documents.map { it.id })
        assertEquals(10, state.homeViewCounts.recent)
        state.documents.forEach { document ->
            assertNull(document.thumbnailUri)
            assertEquals("secure/document-${document.id}.bdthumb", document.thumbnailRef)
        }
    }

    @Test
    fun `home state includes active reminder for document outside recent query`() = runTest(dispatcher) {
        val documents = (1L..12L).map { id ->
            document(id = id, thumbnailRef = "secure/document-$id.bdthumb")
        }
        val repository = FakeDocumentsRepository(initialDocuments = documents)
        val remindersRepository = FakeDocumentRemindersRepository(
            initialReminders = listOf(
                reminder(id = "older-active", documentId = 12L, dueDate = LocalDate.now().toString())
            )
        )
        val viewModel = createViewModel(repository, remindersRepository)

        val state = viewModel.homeUiState
            .filterIsInstance<DocumentsUiState.Success>()
            .first { it.reminderSummary != null }

        assertEquals(0, repository.getDocumentsCallCount)
        assertEquals(listOf(6, 10), repository.recentDocumentLimits)
        assertEquals(12L, state.reminderSummary?.mostUrgent?.documentId)
        assertEquals("", state.reminderSummary?.mostUrgent?.documentName)
        assertEquals(1, state.allReminders.size)
    }

    @Test
    fun `home state shows active reminder widget even when there are no documents`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(initialDocuments = emptyList())
        val remindersRepository = FakeDocumentRemindersRepository(
            initialReminders = listOf(
                reminder(id = "active-without-visible-document", documentId = 42L, dueDate = LocalDate.now().toString())
            )
        )
        val viewModel = createViewModel(repository, remindersRepository)

        val state = viewModel.homeUiState
            .filterIsInstance<DocumentsUiState.Success>()
            .first { it.reminderSummary != null }

        assertEquals(emptyList<DocumentUiModel>(), state.documents)
        assertEquals(42L, state.reminderSummary?.mostUrgent?.documentId)
        assertEquals(1, state.allReminders.size)
    }

    @Test
    fun `home state summarizes a reminder due later than a week`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(document(id = 1L, thumbnailRef = null))
        )
        val remindersRepository = FakeDocumentRemindersRepository(
            initialReminders = listOf(
                reminder(id = "later-reminder", documentId = 1L, dueDate = LocalDate.now().plusDays(10).toString())
            )
        )
        val viewModel = createViewModel(repository, remindersRepository)

        val state = viewModel.homeUiState
            .filterIsInstance<DocumentsUiState.Success>()
            .first { it.allReminders.isNotEmpty() }

        assertEquals(1, state.reminderSummary?.count)
        assertEquals("later-reminder", state.reminderSummary?.mostUrgent?.reminderId)
    }

    @Test
    fun `folder state keeps later saved reminders in all reminders count`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(document(id = 1L, thumbnailRef = null))
        )
        val remindersRepository = FakeDocumentRemindersRepository(
            initialReminders = listOf(
                reminder(id = "later-reminder", documentId = 1L, dueDate = LocalDate.now().plusDays(10).toString())
            )
        )
        val viewModel = createViewModel(repository, remindersRepository)

        viewModel.setTopLevelMode(DocumentsTopLevelMode.Folders)

        val state = viewModel.uiState
            .filterIsInstance<DocumentsUiState.Success>()
            .first { it.allReminders.isNotEmpty() }

        assertEquals(1, state.reminderSummary?.count)
        assertEquals(1, state.allReminders.size)
        assertEquals("later-reminder", state.allReminders.single().reminderId)
    }

    @Test
    fun `favorites mode emits only favorite documents across folders`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(
                document(id = 1L, thumbnailRef = null, folderId = 10L, isFavorite = true),
                document(id = 2L, thumbnailRef = null, folderId = null, isFavorite = false),
                document(id = 3L, thumbnailRef = null, folderId = 20L, isFavorite = true)
            )
        )
        val viewModel = createViewModel(repository)

        viewModel.setTopLevelMode(DocumentsTopLevelMode.Favorites)

        val state = viewModel.uiState.filterIsInstance<DocumentsUiState.Success>().first()

        assertEquals(listOf(3L, 1L), state.documents.map { it.id })
        assertEquals(listOf(true, true), state.documents.map { it.isFavorite })
    }

    @Test
    fun `moving favorite document to folder preserves favorite flag`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(
                document(id = 1L, thumbnailRef = null, folderId = null, isFavorite = true)
            )
        )
        val viewModel = createViewModel(repository)

        viewModel.onAction(DocumentsAction.MoveDocumentToFolder(documentId = 1L, folderId = 10L))
        runCurrent()
        viewModel.setTopLevelMode(DocumentsTopLevelMode.Favorites)

        val state = viewModel.uiState.filterIsInstance<DocumentsUiState.Success>().first()

        assertEquals(listOf(1L), state.documents.map { it.id })
        assertEquals(10L, state.documents.single().folderId)
        assertEquals(true, state.documents.single().isFavorite)
    }

    @Test
    fun `favorite toggle updates repository state without changing folder`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(
                document(id = 1L, thumbnailRef = null, folderId = 10L, isFavorite = false)
            )
        )
        val viewModel = createViewModel(repository)
        viewModel.uiState.filterIsInstance<DocumentsUiState.Success>().first()

        viewModel.onAction(DocumentsAction.ToggleFavorite(id = 1L, isFavorite = true))
        runCurrent()
        viewModel.setTopLevelMode(DocumentsTopLevelMode.Favorites)

        val state = viewModel.uiState.filterIsInstance<DocumentsUiState.Success>().first()

        assertEquals(listOf(1L), state.documents.map { it.id })
        assertEquals(10L, state.documents.single().folderId)
        assertEquals(true, state.documents.single().isFavorite)
    }

    @Test
    fun `favorite toggle updates home recent state`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(
                document(id = 1L, thumbnailRef = null, folderId = null, isFavorite = false)
            )
        )
        val viewModel = createViewModel(repository)
        viewModel.homeUiState
            .filterIsInstance<DocumentsUiState.Success>()
            .first { it.documents.isNotEmpty() }

        viewModel.onAction(DocumentsAction.ToggleFavorite(id = 1L, isFavorite = true))
        runCurrent()

        val state = viewModel.homeUiState
            .filterIsInstance<DocumentsUiState.Success>()
            .first { it.documents.single().isFavorite }

        assertEquals(true, state.documents.single().isFavorite)
    }

    @Test
    fun `bulk move moves selected documents and clears selection`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(
                document(id = 1L, thumbnailRef = null, folderId = null, isFavorite = true),
                document(id = 2L, thumbnailRef = null, folderId = null, isFavorite = false),
                document(id = 3L, thumbnailRef = null, folderId = 7L, isFavorite = false)
            )
        )
        val viewModel = createViewModel(repository)
        viewModel.uiState.filterIsInstance<DocumentsUiState.Success>().first()

        viewModel.onAction(DocumentsAction.ToggleSelection(1L))
        viewModel.onAction(DocumentsAction.ToggleSelection(2L))
        viewModel.onAction(DocumentsAction.MoveToFolder(folderId = 10L))
        runCurrent()

        val moved = repository.documents.value.associateBy { it.id }

        assertEquals(emptySet<Long>(), viewModel.selectedDocumentIds.value)
        assertEquals(10L, moved.getValue(1L).folderId)
        assertEquals(true, moved.getValue(1L).isFavorite)
        assertEquals(10L, moved.getValue(2L).folderId)
        assertEquals(7L, moved.getValue(3L).folderId)
    }

    @Test
    fun `document list entry resets shared search filters and selection between drill downs`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(
                document(id = 1L, thumbnailRef = null, folderId = null),
                document(id = 2L, thumbnailRef = null, folderId = 7L)
            )
        )
        val viewModel = createViewModel(repository)

        viewModel.setTopLevelMode(DocumentsTopLevelMode.Folders)
        viewModel.setSearchQuery("invoice")
        viewModel.onAction(DocumentsAction.SetFilter(FolderFilter.Folder(7L, "Bills")))
        viewModel.onAction(DocumentsAction.SetCategoryFilter("invoice"))
        viewModel.onAction(DocumentsAction.SetQuickFilter(QuickFilter.Receipts))
        viewModel.onAction(DocumentsAction.ToggleSelection(2L))

        viewModel.enterDocumentList(DocumentListFilter.UNASSIGNED)

        assertEquals("", viewModel.searchQuery.value)
        assertEquals(FolderFilter.Unfiled, viewModel.currentFilter.value)
        assertNull(viewModel.categoryFilter.value)
        assertNull(viewModel.quickFilter.value)
        assertTrue(viewModel.selectedDocumentIds.value.isEmpty())

        viewModel.setTopLevelMode(DocumentsTopLevelMode.Favorites)
        viewModel.setSearchQuery("receipt")
        viewModel.onAction(DocumentsAction.SetFilter(FolderFilter.Unfiled))
        viewModel.onAction(DocumentsAction.SetCategoryFilter("receipt"))
        viewModel.onAction(DocumentsAction.SetQuickFilter(QuickFilter.Recent))
        viewModel.onAction(DocumentsAction.ToggleSelection(1L))

        viewModel.enterDocumentList(DocumentListFilter.ALL)

        assertEquals("", viewModel.searchQuery.value)
        assertEquals(FolderFilter.All, viewModel.currentFilter.value)
        assertNull(viewModel.categoryFilter.value)
        assertNull(viewModel.quickFilter.value)
        assertTrue(viewModel.selectedDocumentIds.value.isEmpty())
    }

    @Test
    fun `top level entry clears shared drill down state and selection`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(
                document(id = 1L, thumbnailRef = null, folderId = null),
                document(id = 2L, thumbnailRef = null, folderId = 7L)
            )
        )
        val viewModel = createViewModel(repository)

        viewModel.enterDocumentList(DocumentListFilter.UNASSIGNED)
        viewModel.setSearchQuery("invoice")
        viewModel.onAction(DocumentsAction.SetCategoryFilter("invoice"))
        viewModel.onAction(DocumentsAction.SetQuickFilter(QuickFilter.Recent))
        viewModel.onAction(DocumentsAction.ToggleSelection(1L))

        viewModel.enterTopLevel(DocumentsTopLevelMode.Home)

        assertEquals("", viewModel.searchQuery.value)
        assertEquals(FolderFilter.All, viewModel.currentFilter.value)
        assertNull(viewModel.categoryFilter.value)
        assertNull(viewModel.quickFilter.value)
        assertTrue(viewModel.selectedDocumentIds.value.isEmpty())
    }

    @Test
    fun `recent document list entry emits exactly top 10 newest documents`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = (1L..12L).map { id ->
                document(id = id, thumbnailRef = null)
            }
        )
        val viewModel = createViewModel(repository)

        viewModel.enterDocumentList(DocumentListFilter.RECENT)

        val state = viewModel.uiState.filterIsInstance<DocumentsUiState.Success>().first()

        assertEquals(10, state.documents.size)
        assertEquals((12L downTo 3L).toList(), state.documents.map { it.id })
    }

    @Test
    fun `requestThumbnail dedupes repeated requests and stores resolved result`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(document(id = 1L, thumbnailRef = "secure/one.bdthumb"))
        )
        val viewModel = createViewModel(repository)
        val collection = keepUiStateActive(viewModel)
        viewModel.uiState.filterIsInstance<DocumentsUiState.Success>().first()

        viewModel.requestThumbnail(1L, "secure/one.bdthumb")
        viewModel.requestThumbnail(1L, "secure/one.bdthumb")
        runCurrent()

        assertEquals(1, repository.resolveCallCount)
        assertEquals(setOf(ThumbnailRequestKey(1L, "secure/one.bdthumb")), viewModel.inFlightThumbnails.value)

        repository.completeResolve("secure/one.bdthumb", "cache/one.jpg")
        runCurrent()

        assertEquals(ResolvedThumbnail("secure/one.bdthumb", "cache/one.jpg"), viewModel.resolvedThumbnails.value[1L])
        assertEquals(emptySet<ThumbnailRequestKey>(), viewModel.inFlightThumbnails.value)
        collection.cancel()
    }

    @Test
    fun `requestThumbnail ignores stale result when document ref changes`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(document(id = 1L, thumbnailRef = "secure/old.bdthumb"))
        )
        val viewModel = createViewModel(repository)
        val collection = keepUiStateActive(viewModel)
        viewModel.uiState.filterIsInstance<DocumentsUiState.Success>().first()

        viewModel.requestThumbnail(1L, "secure/old.bdthumb")
        runCurrent()
        repository.documents.value = listOf(document(id = 1L, thumbnailRef = "secure/new.bdthumb"))
        runCurrent()
        repository.completeResolve("secure/old.bdthumb", "cache/old.jpg")
        runCurrent()

        assertNull(viewModel.resolvedThumbnails.value[1L])
        assertEquals(emptySet<ThumbnailRequestKey>(), viewModel.inFlightThumbnails.value)
        collection.cancel()
    }

    @Test
    fun `document emissions clean resolved and in-flight thumbnail state for removed documents`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(document(id = 1L, thumbnailRef = "secure/one.bdthumb"))
        )
        val viewModel = createViewModel(repository)
        val collection = keepUiStateActive(viewModel)
        viewModel.uiState.filterIsInstance<DocumentsUiState.Success>().first()

        viewModel.requestThumbnail(1L, "secure/one.bdthumb")
        runCurrent()
        repository.completeResolve("secure/one.bdthumb", "cache/one.jpg")
        runCurrent()
        assertEquals(ResolvedThumbnail("secure/one.bdthumb", "cache/one.jpg"), viewModel.resolvedThumbnails.value[1L])

        viewModel.requestThumbnail(1L, "secure/slow.bdthumb")
        runCurrent()
        repository.documents.value = emptyList()
        runCurrent()

        assertEquals(emptyMap<Long, ResolvedThumbnail>(), viewModel.resolvedThumbnails.value)
        assertEquals(emptySet<ThumbnailRequestKey>(), viewModel.inFlightThumbnails.value)
        collection.cancel()
    }

    @Test
    fun `failed load resolves the readable copy again and bumps the generation`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(document(id = 1L, thumbnailRef = "secure/one.bdthumb"))
        )
        val viewModel = createViewModel(repository)
        val collection = keepUiStateActive(viewModel)
        viewModel.uiState.filterIsInstance<DocumentsUiState.Success>().first()

        viewModel.requestThumbnail(1L, "secure/one.bdthumb")
        runCurrent()
        repository.completeResolve("secure/one.bdthumb", "cache/one.jpg")
        runCurrent()
        assertEquals(
            ResolvedThumbnail("secure/one.bdthumb", "cache/one.jpg", generation = 0),
            viewModel.resolvedThumbnails.value[1L]
        )

        viewModel.onThumbnailLoadFailed(1L, "secure/one.bdthumb")
        runCurrent()
        assertEquals(2, repository.resolveCallCount)
        // The readable cache name is derived from the source, so the path is the same one again.
        repository.completeResolve("secure/one.bdthumb", "cache/one.jpg")
        runCurrent()

        assertEquals(
            ResolvedThumbnail("secure/one.bdthumb", "cache/one.jpg", generation = 1),
            viewModel.resolvedThumbnails.value[1L]
        )
        assertEquals(emptySet<ThumbnailRequestKey>(), viewModel.inFlightThumbnails.value)
        collection.cancel()
    }

    @Test
    fun `second failed load for the same ref does not resolve again`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(document(id = 1L, thumbnailRef = "secure/one.bdthumb"))
        )
        val viewModel = createViewModel(repository)
        val collection = keepUiStateActive(viewModel)
        viewModel.uiState.filterIsInstance<DocumentsUiState.Success>().first()

        viewModel.requestThumbnail(1L, "secure/one.bdthumb")
        runCurrent()
        repository.completeResolve("secure/one.bdthumb", "cache/one.jpg")
        runCurrent()
        viewModel.onThumbnailLoadFailed(1L, "secure/one.bdthumb")
        runCurrent()
        repository.completeResolve("secure/one.bdthumb", "cache/one.jpg")
        runCurrent()
        assertEquals(2, repository.resolveCallCount)

        viewModel.onThumbnailLoadFailed(1L, "secure/one.bdthumb")
        viewModel.onThumbnailLoadFailed(1L, "secure/one.bdthumb")
        runCurrent()

        assertEquals(2, repository.resolveCallCount)
        assertEquals(
            ResolvedThumbnail("secure/one.bdthumb", "cache/one.jpg", generation = 1),
            viewModel.resolvedThumbnails.value[1L]
        )
        collection.cancel()
    }

    @Test
    fun `coming back to the foreground keeps a loaded thumbnail without reading it again`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(document(id = 1L, thumbnailRef = "secure/one.bdthumb"))
        )
        val viewModel = createViewModel(repository)
        val collection = keepUiStateActive(viewModel)
        try {
            viewModel.uiState.filterIsInstance<DocumentsUiState.Success>().first()
            viewModel.requestThumbnail(1L, "secure/one.bdthumb")
            runCurrent()
            repository.completeResolve("secure/one.bdthumb", "cache/one.jpg")
            runCurrent()

            viewModel.onListForegrounded()
            runCurrent()
            // The card asks again on every recomposition; an already resolved ref is not read again.
            viewModel.requestThumbnail(1L, "secure/one.bdthumb")
            runCurrent()

            assertEquals(1, repository.resolveCallCount)
            assertEquals(
                ResolvedThumbnail("secure/one.bdthumb", "cache/one.jpg", generation = 0),
                viewModel.resolvedThumbnails.value[1L]
            )
        } finally {
            // A failed assertion must not leave the collection running: the test would hang.
            collection.cancel()
        }
    }

    @Test
    fun `coming back to the foreground gives a spent re-resolve back`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(document(id = 1L, thumbnailRef = "secure/one.bdthumb"))
        )
        val viewModel = createViewModel(repository)
        val collection = keepUiStateActive(viewModel)
        try {
            viewModel.uiState.filterIsInstance<DocumentsUiState.Success>().first()
            viewModel.requestThumbnail(1L, "secure/one.bdthumb")
            runCurrent()
            repository.completeResolve("secure/one.bdthumb", "cache/one.jpg")
            runCurrent()
            viewModel.onThumbnailLoadFailed(1L, "secure/one.bdthumb")
            runCurrent()
            repository.completeResolve("secure/one.bdthumb", "cache/one.jpg")
            runCurrent()

            viewModel.onListForegrounded()
            runCurrent()
            viewModel.onThumbnailLoadFailed(1L, "secure/one.bdthumb")
            runCurrent()
            repository.completeResolve("secure/one.bdthumb", "cache/one.jpg")
            runCurrent()

            assertEquals(3, repository.resolveCallCount)
            assertEquals(
                ResolvedThumbnail("secure/one.bdthumb", "cache/one.jpg", generation = 2),
                viewModel.resolvedThumbnails.value[1L]
            )
        } finally {
            // A failed assertion must not leave the collection running: the test would hang.
            collection.cancel()
        }
    }

    @Test
    fun `coming back to the foreground restarts a thumbnail whose re-resolve failed too`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(document(id = 1L, thumbnailRef = "secure/one.bdthumb"))
        )
        val viewModel = createViewModel(repository)
        val collection = keepUiStateActive(viewModel)
        try {
            viewModel.uiState.filterIsInstance<DocumentsUiState.Success>().first()
            viewModel.requestThumbnail(1L, "secure/one.bdthumb")
            runCurrent()
            repository.completeResolve("secure/one.bdthumb", "cache/one.jpg")
            runCurrent()
            viewModel.onThumbnailLoadFailed(1L, "secure/one.bdthumb")
            runCurrent()
            repository.completeResolve("secure/one.bdthumb", "cache/one.jpg")
            runCurrent()
            viewModel.onThumbnailLoadFailed(1L, "secure/one.bdthumb")
            runCurrent()

            // Its card stays composed in the failed state; only a new generation restarts the load.
            viewModel.onListForegrounded()
            runCurrent()
            repository.completeResolve("secure/one.bdthumb", "cache/one.jpg")
            runCurrent()

            assertEquals(3, repository.resolveCallCount)
            assertEquals(
                ResolvedThumbnail("secure/one.bdthumb", "cache/one.jpg", generation = 2),
                viewModel.resolvedThumbnails.value[1L]
            )
        } finally {
            // A failed assertion must not leave the collection running: the test would hang.
            collection.cancel()
        }
    }

    @Test
    fun `repeated request for an already resolved ref does not restart the load`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(document(id = 1L, thumbnailRef = "secure/one.bdthumb"))
        )
        val viewModel = createViewModel(repository)
        val collection = keepUiStateActive(viewModel)
        viewModel.uiState.filterIsInstance<DocumentsUiState.Success>().first()

        viewModel.requestThumbnail(1L, "secure/one.bdthumb")
        runCurrent()
        repository.completeResolve("secure/one.bdthumb", "cache/one.jpg")
        runCurrent()

        repeat(5) { viewModel.requestThumbnail(1L, "secure/one.bdthumb") }
        runCurrent()

        assertEquals(1, repository.resolveCallCount)
        assertEquals(
            ResolvedThumbnail("secure/one.bdthumb", "cache/one.jpg", generation = 0),
            viewModel.resolvedThumbnails.value[1L]
        )
        collection.cancel()
    }

    @Test
    fun `failed load for a ref the document no longer carries is ignored`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(document(id = 1L, thumbnailRef = "secure/one.bdthumb"))
        )
        val viewModel = createViewModel(repository)
        val collection = keepUiStateActive(viewModel)
        viewModel.uiState.filterIsInstance<DocumentsUiState.Success>().first()

        viewModel.requestThumbnail(1L, "secure/one.bdthumb")
        runCurrent()
        repository.completeResolve("secure/one.bdthumb", "cache/one.jpg")
        runCurrent()

        viewModel.onThumbnailLoadFailed(1L, "secure/other.bdthumb")
        runCurrent()

        assertEquals(1, repository.resolveCallCount)
        collection.cancel()
    }

    @Test
    fun `home preview emissions keep resolved thumbnails for documents outside the preview`() = runTest(dispatcher) {
        val documents = (1L..12L).map { id ->
            document(id = id, thumbnailRef = "secure/document-$id.bdthumb")
        }
        val repository = FakeDocumentsRepository(initialDocuments = documents)
        val viewModel = createViewModel(repository)
        val listCollection = keepUiStateActive(viewModel)
        val homeCollection = kotlinx.coroutines.CoroutineScope(dispatcher).launch {
            viewModel.homeUiState.collect {}
        }
        viewModel.uiState.filterIsInstance<DocumentsUiState.Success>().first()
        // The preview asks for its own thumbnails first and holds the resolve permits until they finish.
        (1L..6L).forEach { id ->
            repository.completeResolve("secure/document-$id.bdthumb", "cache/document-$id.jpg")
            runCurrent()
        }

        viewModel.requestThumbnail(12L, "secure/document-12.bdthumb")
        runCurrent()
        repository.completeResolve("secure/document-12.bdthumb", "cache/document-12.jpg")
        runCurrent()

        assertEquals(
            ResolvedThumbnail("secure/document-12.bdthumb", "cache/document-12.jpg"),
            viewModel.resolvedThumbnails.value[12L]
        )
        val state = viewModel.uiState.filterIsInstance<DocumentsUiState.Success>().first()
        assertEquals("cache/document-12.jpg", state.documents.first { it.id == 12L }.thumbnailUri)
        homeCollection.cancel()
        listCollection.cancel()
    }

    @Test
    fun `home preview is first emitted with its thumbnails resolved in list order`() = runTest(dispatcher) {
        val documents = (1L..12L).map { id ->
            document(id = id, thumbnailRef = "secure/document-$id.bdthumb")
        }
        val repository = FakeDocumentsRepository(initialDocuments = documents)
        val viewModel = createViewModel(repository)
        val states = mutableListOf<DocumentsUiState>()
        backgroundScope.launch { viewModel.homeUiState.collect { states += it } }
        runCurrent()

        // Three resolves run at a time; the rest wait for a permit in list order.
        assertEquals((1L..3L).map { id -> "secure/document-$id.bdthumb" }, repository.resolveRequests)
        assertEquals(DocumentsUiState.Loading, viewModel.homeUiState.value)

        // One at a time: a resolve still waiting for its permit cannot be completed ahead.
        (1L..6L).forEach { id ->
            repository.completeResolve("secure/document-$id.bdthumb", "cache/document-$id.jpg")
            runCurrent()
        }

        assertEquals((1L..6L).map { id -> "secure/document-$id.bdthumb" }, repository.resolveRequests)
        val results = states.filterIsInstance<DocumentsUiState.Success>()
        assertEquals(1, results.size)
        assertEquals((1L..6L).map { id -> "cache/document-$id.jpg" }, results.single().documents.map { it.thumbnailUri })
    }

    @Test
    fun `home preview waits for its thumbnails only up to the cap`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(document(id = 1L, thumbnailRef = "secure/slow.bdthumb"))
        )
        val viewModel = createViewModel(repository)
        backgroundScope.launch { viewModel.homeUiState.collect {} }
        runCurrent()

        advanceTimeBy(PREVIEW_THUMBNAIL_WAIT_MILLIS - 1)
        runCurrent()
        assertEquals(DocumentsUiState.Loading, viewModel.homeUiState.value)

        advanceTimeBy(1)
        runCurrent()
        val placeholder = viewModel.homeUiState.value as DocumentsUiState.Success
        assertNull(placeholder.documents.single().thumbnailUri)

        // The resolve kept running and still reaches the list.
        repository.completeResolve("secure/slow.bdthumb", "cache/slow.jpg")
        runCurrent()
        val resolved = viewModel.homeUiState.value as DocumentsUiState.Success
        assertEquals("cache/slow.jpg", resolved.documents.single().thumbnailUri)
        assertEquals(1, repository.resolveCallCount)
    }

    @Test
    fun `home preview emission does not resolve again a ref that resolved to nothing`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(
                document(id = 1L, thumbnailRef = "secure/missing.bdthumb"),
                document(id = 2L, thumbnailRef = "secure/two.bdthumb")
            )
        )
        val viewModel = createViewModel(repository)
        backgroundScope.launch { viewModel.homeUiState.collect {} }
        runCurrent()
        repository.completeResolve("secure/missing.bdthumb", null)
        repository.completeResolve("secure/two.bdthumb", "cache/two.jpg")
        runCurrent()
        assertEquals(2, repository.resolveCallCount)

        // A new emission with the same refs, e.g. after a favorite toggle.
        repository.documents.value = listOf(
            document(id = 1L, thumbnailRef = "secure/missing.bdthumb", isFavorite = true),
            document(id = 2L, thumbnailRef = "secure/two.bdthumb")
        )
        runCurrent()

        assertEquals(2, repository.resolveCallCount)
        val state = viewModel.homeUiState.value as DocumentsUiState.Success
        assertNull(state.documents.first { it.id == 1L }.thumbnailUri)
        assertEquals("cache/two.jpg", state.documents.first { it.id == 2L }.thumbnailUri)
    }

    @Test
    fun `home state stays loading until the folders are read`() = runTest(dispatcher) {
        val folders = MutableSharedFlow<List<FolderItem>>(replay = 1)
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(document(id = 1L, thumbnailRef = null, folderId = 7L))
        )
        val viewModel = createViewModel(repository, foldersRepository = FakeFoldersRepository(folders))
        backgroundScope.launch { viewModel.homeUiState.collect {} }
        runCurrent()

        assertEquals(DocumentsUiState.Loading, viewModel.homeUiState.value)

        folders.tryEmit(listOf(FolderItem(id = 7L, name = "Folder", createdAt = 1L)))
        runCurrent()

        val state = viewModel.homeUiState.value as DocumentsUiState.Success
        assertEquals("Folder", state.documents.single().folderName)
    }

    @Test
    fun `empty home is reported only after documents and folders are read`() = runTest(dispatcher) {
        val folders = MutableSharedFlow<List<FolderItem>>(replay = 1)
        val viewModel = createViewModel(
            FakeDocumentsRepository(initialDocuments = emptyList()),
            foldersRepository = FakeFoldersRepository(folders)
        )
        backgroundScope.launch { viewModel.homeUiState.collect {} }
        runCurrent()

        assertEquals(DocumentsUiState.Loading, viewModel.homeUiState.value)

        folders.tryEmit(emptyList())
        runCurrent()

        assertEquals(DocumentsUiState.Empty(DocumentsResultIdentity.HomePreview), viewModel.homeUiState.value)
    }

    @Test
    fun `home read failure becomes the error state`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = emptyList(),
            recentDocumentsFailure = IllegalStateException("read failed")
        )
        val viewModel = createViewModel(repository)

        val state = viewModel.homeUiState.filterIsInstance<DocumentsUiState.Error>().first()

        assertEquals(com.rafaelpaula.beamdocs.core.ui.R.string.error_load_failed, state.messageRes)
    }

    @Test
    fun `retry after a failed read reads again`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(document(id = 1L, thumbnailRef = null)),
            recentDocumentsFailure = IllegalStateException("read failed")
        )
        val viewModel = createViewModel(repository)
        backgroundScope.launch { viewModel.homeUiState.collect {} }
        viewModel.homeUiState.filterIsInstance<DocumentsUiState.Error>().first()

        repository.recentDocumentsFailure = null
        viewModel.onAction(DocumentsAction.RetryClick)
        val state = viewModel.homeUiState.filterIsInstance<DocumentsUiState.Success>().first()

        assertEquals(listOf(1L), state.documents.map { it.id })
        assertEquals(DocumentsResultIdentity.HomePreview, state.identity)
    }

    @Test
    fun `a library result carries the view it was computed for`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            initialDocuments = listOf(
                document(id = 1L, thumbnailRef = null, folderId = 7L),
                document(id = 2L, thumbnailRef = null)
            )
        )
        val viewModel = createViewModel(repository)
        backgroundScope.launch { viewModel.uiState.collect {} }
        viewModel.enterTopLevel(DocumentsTopLevelMode.Folders)
        viewModel.onAction(DocumentsAction.SetFilter(FolderFilter.Folder(7L, "Folder")))
        val expected = DocumentsResultIdentity.Library(
            topLevelMode = DocumentsTopLevelMode.Folders,
            folder = FolderFilter.Folder(7L, ""),
            quickFilter = null,
            categoryFilter = null,
            searchQuery = "",
            sortOrder = SortOrder.DATE_DESC
        )

        val state = viewModel.uiState.filterIsInstance<DocumentsUiState.Success>().first { it.identity == expected }

        assertEquals(listOf(1L), state.documents.map { it.id })
    }

    @Test
    fun `library state waits for the folders before its first result`() = runTest(dispatcher) {
        val folders = MutableSharedFlow<List<FolderItem>>(replay = 1)
        val viewModel = createViewModel(
            FakeDocumentsRepository(initialDocuments = emptyList()),
            foldersRepository = FakeFoldersRepository(folders)
        )
        backgroundScope.launch { viewModel.uiState.collect {} }
        advanceTimeBy(1_000L)
        runCurrent()

        assertEquals(DocumentsUiState.Loading, viewModel.uiState.value)

        folders.tryEmit(listOf(FolderItem(id = 7L, name = "Folder", createdAt = 1L)))

        assertTrue(viewModel.uiState.first { it !is DocumentsUiState.Loading } is DocumentsUiState.Success)
    }

    @Test
    fun `public folders read as an empty list until the folders are read`() = runTest(dispatcher) {
        val folders = MutableSharedFlow<List<FolderItem>>(replay = 1)
        val viewModel = createViewModel(
            FakeDocumentsRepository(initialDocuments = emptyList()),
            foldersRepository = FakeFoldersRepository(folders)
        )
        backgroundScope.launch { viewModel.folders.collect {} }
        runCurrent()

        assertEquals(emptyList<FolderItem>(), viewModel.folders.value)

        val read = listOf(FolderItem(id = 7L, name = "Folder", createdAt = 1L))
        folders.tryEmit(read)
        runCurrent()

        assertEquals(read, viewModel.folders.value)
    }

    private fun keepUiStateActive(viewModel: DocumentsViewModel): Job =
        kotlinx.coroutines.CoroutineScope(dispatcher).launch {
            viewModel.uiState.collect {}
        }

    private fun createViewModel(
        repository: FakeDocumentsRepository,
        remindersRepository: FakeDocumentRemindersRepository = FakeDocumentRemindersRepository(),
        thumbnailRepairScheduler: FakeThumbnailRepairScheduler = FakeThumbnailRepairScheduler(),
        foldersRepository: FakeFoldersRepository = FakeFoldersRepository()
    ): DocumentsViewModel = createDocumentsViewModel(
        dispatcher = dispatcher,
        repository = repository,
        remindersRepository = remindersRepository,
        thumbnailRepairScheduler = thumbnailRepairScheduler,
        foldersRepository = foldersRepository
    )

    private fun document(
        id: Long,
        thumbnailRef: String?,
        folderId: Long? = null,
        isFavorite: Boolean = false
    ): DocumentItem = viewModelTestDocument(id, thumbnailRef, folderId, isFavorite)
}

private fun reminder(id: String, documentId: Long, dueDate: String): DocumentReminder =
    DocumentReminder(
        reminderId = id,
        documentId = documentId,
        title = id,
        dueDate = dueDate,
        reminderOption = com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption.ONE_DAY,
        source = com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource.MANUAL,
        isPending = false,
        createdAt = 1L,
        updatedAt = 1L
    )
