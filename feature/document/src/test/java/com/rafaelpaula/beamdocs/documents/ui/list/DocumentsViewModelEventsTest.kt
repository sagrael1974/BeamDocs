package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.folders.domain.model.FolderFilter
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import com.rafaelpaula.beamdocs.folders.domain.usecase.MAX_PINNED_FOLDERS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * Characterization of the events [DocumentsViewModel] emits and the state they are emitted
 * against (maintainability plan F1, criteria 2, 3, 4 and 6).
 *
 * The order tests read the selection or filter inside the emitting call (see
 * [recordDeliveredEvents]), so they fail when an action announces itself after changing that
 * state instead of before, or the other way round.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DocumentsViewModelEventsTest {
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
    fun `a successful bulk move is announced while the selection is still set and then clears it`() = runTest(dispatcher) {
        val viewModel = createDocumentsViewModel(
            dispatcher,
            FakeDocumentsRepository(unfiledDocuments()),
            foldersRepository = FakeFoldersRepository(foldersById = mapOf(10L to folder(10L, "Folder 1")))
        )
        val delivered = recordDeliveredEvents(viewModel)
        select(viewModel, 1L, 2L)

        viewModel.onAction(DocumentsAction.MoveToFolder(folderId = 10L))
        runCurrent()

        val moved = delivered.single()
        assertEquals(DocumentsEvent.DocumentsMoved(2, "Folder 1", 10L), moved.event)
        assertEquals(setOf(1L, 2L), moved.selection)
        assertEquals(emptySet<Long>(), viewModel.selectedDocumentIds.value)
    }

    @Test
    fun `a bulk move into the folder the documents already sit in clears the selection silently`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(
            listOf(
                viewModelTestDocument(id = 1L, thumbnailRef = null, folderId = 10L),
                viewModelTestDocument(id = 2L, thumbnailRef = null, folderId = 10L)
            )
        )
        val viewModel = createDocumentsViewModel(dispatcher, repository)
        val delivered = recordDeliveredEvents(viewModel)
        select(viewModel, 1L, 2L)

        viewModel.onAction(DocumentsAction.MoveToFolder(folderId = 10L))
        runCurrent()

        assertEquals(emptyList<DeliveredEvent>(), delivered)
        assertEquals(emptySet<Long>(), viewModel.selectedDocumentIds.value)
    }

    @Test
    fun `a failed bulk move keeps the selection and reports the move failure`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(unfiledDocuments())
        repository.moveFailure = IllegalStateException("synthetic write failure")
        val viewModel = createDocumentsViewModel(dispatcher, repository)
        val delivered = recordDeliveredEvents(viewModel)
        select(viewModel, 1L, 2L)

        viewModel.onAction(DocumentsAction.MoveToFolder(folderId = 10L))
        runCurrent()

        assertEquals(listOf<DocumentsEvent>(DocumentsEvent.Error(R.string.error_move_failed)), delivered.map { it.event })
        assertEquals(setOf(1L, 2L), viewModel.selectedDocumentIds.value)
    }

    @Test
    fun `deleting the folder the list is filtered on leaves the filter before announcing the delete`() = runTest(dispatcher) {
        val viewModel = createDocumentsViewModel(dispatcher, FakeDocumentsRepository(unfiledDocuments()))
        val delivered = recordDeliveredEvents(viewModel)
        viewModel.onAction(DocumentsAction.SetFilter(FolderFilter.Folder(7L, "Folder 1")))

        viewModel.onAction(DocumentsAction.ConfirmDeleteFolder(folderId = 7L))
        runCurrent()

        val deleted = delivered.single()
        assertEquals(DocumentsEvent.FolderDeleted(0), deleted.event)
        assertEquals(FolderFilter.All, deleted.filter)
        assertEquals(FolderFilter.All, viewModel.currentFilter.value)
    }

    @Test
    fun `deleting another folder keeps the current folder filter`() = runTest(dispatcher) {
        val viewModel = createDocumentsViewModel(dispatcher, FakeDocumentsRepository(unfiledDocuments()))
        val delivered = recordDeliveredEvents(viewModel)
        val filter = FolderFilter.Folder(8L, "Folder 2")
        viewModel.onAction(DocumentsAction.SetFilter(filter))

        viewModel.onAction(DocumentsAction.ConfirmDeleteFolder(folderId = 7L))
        runCurrent()

        val deleted = delivered.single()
        assertEquals(DocumentsEvent.FolderDeleted(0), deleted.event)
        assertEquals(filter, deleted.filter)
        assertEquals(filter, viewModel.currentFilter.value)
    }

    @Test
    fun `confirming a delete drops only the deleted ids from the selection before announcing the count`() = runTest(dispatcher) {
        val viewModel = createDocumentsViewModel(dispatcher, FakeDocumentsRepository(unfiledDocuments()))
        val delivered = recordDeliveredEvents(viewModel)
        select(viewModel, 1L, 2L, 3L)

        viewModel.onAction(DocumentsAction.ConfirmDelete(listOf(1L, 2L)))
        runCurrent()

        val deleted = delivered.single()
        assertEquals(DocumentsEvent.DocumentsDeleted(2), deleted.event)
        assertEquals(setOf(3L), deleted.selection)
        assertEquals(setOf(3L), viewModel.selectedDocumentIds.value)
    }

    @Test
    fun `DeleteClick asks to confirm the one document`() = runTest(dispatcher) {
        assertEquals(
            DocumentsEvent.RequestDeleteConfirmation(listOf(2L)),
            singleEventAfter(DocumentsAction.DeleteClick(2L))
        )
    }

    @Test
    fun `ShareClick shares the document re-read from the repository`() = runTest(dispatcher) {
        val event = singleEventAfter(DocumentsAction.ShareClick(uiModel(id = 2L)))

        assertEquals(DocumentsEvent.ShareDocument(unfiledDocuments()[1]), event)
    }

    @Test
    fun `SignNow navigates to signing with the row thumbnail`() = runTest(dispatcher) {
        assertEquals(
            DocumentsEvent.NavigateToSignDocument(2L, "secure/thumb-2.bdthumb"),
            singleEventAfter(DocumentsAction.SignNow(2L, "secure/thumb-2.bdthumb"))
        )
    }

    @Test
    fun `DeleteReminder announces the deleted reminder`() = runTest(dispatcher) {
        assertEquals(DocumentsEvent.ReminderDeleted, singleEventAfter(DocumentsAction.DeleteReminder("reminder-1")))
    }

    @Test
    fun `CreateFolder announces the folder read back after creating it`() = runTest(dispatcher) {
        val created = folder(1L, "Folder 1")
        val event = singleEventAfter(
            DocumentsAction.CreateFolder("Folder 1"),
            foldersRepository = FakeFoldersRepository(foldersById = mapOf(1L to created))
        )

        assertEquals(DocumentsEvent.FolderCreated(created), event)
    }

    @Test
    fun `CreateFolderFromSearch announces a folder named from the normalized query`() = runTest(dispatcher) {
        val event = singleEventAfter(DocumentsAction.CreateFolderFromSearch("  Folder   2 "))

        val folder = (event as DocumentsEvent.FolderCreatedFromSearch).folder
        assertEquals(1L to "Folder 2", folder.id to folder.name)
    }

    @Test
    fun `RenameFolder announces the rename`() = runTest(dispatcher) {
        assertEquals(DocumentsEvent.FolderRenamed, singleEventAfter(DocumentsAction.RenameFolder(7L, "Folder 2")))
    }

    @Test
    fun `SetFolderPinned announces the new pin state below the pin limit`() = runTest(dispatcher) {
        val folders = MutableStateFlow(listOf(folder(7L, "Folder 1")))

        val event = singleEventAfter(
            DocumentsAction.SetFolderPinned(7L, pinned = true),
            foldersRepository = FakeFoldersRepository(folders),
            observeFolders = true
        )

        assertEquals(DocumentsEvent.FolderPinnedChanged(true), event)
    }

    @Test
    fun `SetFolderPinned counts the pinned folders the list currently holds`() = runTest(dispatcher) {
        val pinned = (1L..MAX_PINNED_FOLDERS.toLong()).map { id -> folder(id, "Folder $id", isPinned = true) }
        val folders = MutableStateFlow(pinned + folder(9L, "Folder 9"))

        val event = singleEventAfter(
            DocumentsAction.SetFolderPinned(9L, pinned = true),
            foldersRepository = FakeFoldersRepository(folders),
            observeFolders = true
        )

        assertEquals(DocumentsEvent.Error(R.string.folder_pin_limit_reached), event)
    }

    @Test
    fun `RequestDeleteFolder shows the folder options with its document count`() = runTest(dispatcher) {
        val target = folder(7L, "Folder 1")

        assertEquals(
            DocumentsEvent.ShowFolderOptions(target, 0),
            singleEventAfter(DocumentsAction.RequestDeleteFolder(target))
        )
    }

    /** The new folder is announced only through the move; no `FolderCreated` is emitted. */
    @Test
    fun `CreateAndMoveToFolder moves the selection into the new folder and announces only the move`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(unfiledDocuments())
        val viewModel = createDocumentsViewModel(dispatcher, repository)
        val delivered = recordDeliveredEvents(viewModel)
        select(viewModel, 1L, 2L)

        viewModel.onAction(DocumentsAction.CreateAndMoveToFolder("Folder 3"))
        runCurrent()

        val moved = delivered.single()
        assertEquals(DocumentsEvent.DocumentsMoved(2, "Folder 3", 1L), moved.event)
        assertEquals(setOf(1L, 2L), moved.selection)
        assertEquals(listOf(1L, 1L, null), repository.documents.value.map { it.folderId })
        assertEquals(emptySet<Long>(), viewModel.selectedDocumentIds.value)
    }

    @Test
    fun `CreateAndMoveDocumentToFolder moves one document and leaves the selection alone`() = runTest(dispatcher) {
        val repository = FakeDocumentsRepository(unfiledDocuments())
        val viewModel = createDocumentsViewModel(dispatcher, repository)
        val delivered = recordDeliveredEvents(viewModel)
        select(viewModel, 1L)

        viewModel.onAction(DocumentsAction.CreateAndMoveDocumentToFolder(documentId = 3L, name = "Folder 3"))
        runCurrent()

        assertEquals(
            listOf<DocumentsEvent>(DocumentsEvent.DocumentsMoved(1, "Folder 3", 1L)),
            delivered.map { it.event }
        )
        assertEquals(listOf(null, null, 1L), repository.documents.value.map { it.folderId })
        assertEquals(setOf(1L), viewModel.selectedDocumentIds.value)
    }

    private fun TestScope.singleEventAfter(
        action: DocumentsAction,
        foldersRepository: FakeFoldersRepository = FakeFoldersRepository(),
        observeFolders: Boolean = false
    ): DocumentsEvent {
        val viewModel = createDocumentsViewModel(
            dispatcher,
            FakeDocumentsRepository(unfiledDocuments()),
            foldersRepository = foldersRepository
        )
        if (observeFolders) {
            backgroundScope.launch { viewModel.folders.collect {} }
            runCurrent()
        }
        val delivered = recordDeliveredEvents(viewModel)

        viewModel.onAction(action)
        runCurrent()

        return delivered.single().event
    }

    private fun select(viewModel: DocumentsViewModel, vararg ids: Long) {
        ids.forEach { id -> viewModel.onAction(DocumentsAction.ToggleSelection(id)) }
    }

    private fun unfiledDocuments() = listOf(
        viewModelTestDocument(id = 1L, thumbnailRef = null),
        viewModelTestDocument(id = 2L, thumbnailRef = null),
        viewModelTestDocument(id = 3L, thumbnailRef = null)
    )

    private fun folder(id: Long, name: String, isPinned: Boolean = false) =
        FolderItem(id = id, name = name, createdAt = id, isPinned = isPinned)

    private fun uiModel(id: Long) = DocumentUiModel(
        id = id,
        fileName = "Document $id.pdf",
        displayName = "Document $id",
        formattedDate = "",
        pageCount = 1,
        thumbnailUri = null,
        fileUri = "secure/document-$id.bdpdf",
        formattedSize = "",
        ocrStatus = OcrStatus.PENDING,
        extractedText = null
    )
}
