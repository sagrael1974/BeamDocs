package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.FolderException
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCommands
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

/**
 * The learning assertions below pin the deliberate asymmetry recorded in slice 2: a move from the
 * document list records the folder preference and nothing else. Correction memory and rule
 * demotion stay with [RecordFolderLearningUseCase], which is why [FolderCommands] does not depend
 * on `CorrectionMemoryRepository` at all.
 */
class FolderCommandsTest {

    private lateinit var foldersRepository: FoldersRepository
    private lateinit var documentsRepository: CommandsAndQueries
    private lateinit var commands: FolderCommands

    @Before
    fun setUp() {
        foldersRepository = mock()
        documentsRepository = mock()
        commands = FolderCommands(foldersRepository, documentsRepository, documentsRepository)
    }

    @Test
    fun `move writes once and records a preference per document`() = runTest {
        stubDocuments(document(1L, folderId = null, category = "invoice"), document(2L, folderId = 3L, category = null))
        whenever(foldersRepository.getFolderById(8L)).thenReturn(folder(8L, "Taxes"))

        val result = commands.move(FolderMoveRequest(listOf(1L, 2L), targetFolderId = 8L))

        assertEquals(FolderMoveResult.Moved(documentCount = 2, folderName = "Taxes"), result)
        inOrder(documentsRepository, foldersRepository) {
            verify(documentsRepository).moveDocumentsToFolder(listOf(1L, 2L), 8L)
            verify(foldersRepository).recordFolderPreference("invoice", 8L)
            verify(foldersRepository).recordFolderPreference(null, 8L)
        }
    }

    @Test
    fun `move into the folder the documents already sit in writes nothing`() = runTest {
        stubDocuments(document(1L, folderId = 8L), document(2L, folderId = 8L))

        val result = commands.move(FolderMoveRequest(listOf(1L, 2L), targetFolderId = 8L))

        assertEquals(FolderMoveResult.AlreadyInTarget(2), result)
        verify(documentsRepository, never()).moveDocumentsToFolder(any(), any())
        verify(foldersRepository, never()).recordFolderPreference(any(), any())
    }

    @Test
    fun `move skips documents that no longer exist`() = runTest {
        whenever(documentsRepository.getDocument(1L)).thenReturn(null)

        val result = commands.move(FolderMoveRequest(listOf(1L), targetFolderId = 8L))

        assertEquals(FolderMoveResult.NothingToMove, result)
        verify(documentsRepository, never()).moveDocumentsToFolder(any(), any())
    }

    @Test
    fun `move without ids touches no repository`() = runTest {
        val result = commands.move(FolderMoveRequest(emptyList(), targetFolderId = 8L))

        assertEquals(FolderMoveResult.NothingToMove, result)
        verifyNoInteractions(documentsRepository)
        verifyNoInteractions(foldersRepository)
    }

    @Test
    fun `move with a known folder name skips the read back`() = runTest {
        stubDocuments(document(1L, folderId = null))

        val result = commands.move(
            FolderMoveRequest(listOf(1L), targetFolderId = 8L, knownFolderName = "Taxes")
        )

        assertEquals(FolderMoveResult.Moved(1, "Taxes"), result)
        verify(foldersRepository, never()).getFolderById(any())
    }

    @Test
    fun `move to unfiled reports no folder name`() = runTest {
        stubDocuments(document(1L, folderId = 8L))

        val result = commands.move(FolderMoveRequest(listOf(1L), targetFolderId = null))

        assertEquals(FolderMoveResult.Moved(1, null), result)
        verify(documentsRepository).moveDocumentsToFolder(listOf(1L), null)
        verify(foldersRepository).recordFolderPreference(null, null)
    }

    @Test
    fun `a failing move is reported, not thrown`() = runTest {
        val failure = IllegalStateException("db down")
        stubDocuments(document(1L, folderId = null))
        whenever(documentsRepository.moveDocumentsToFolder(any(), any())).thenThrow(failure)

        val result = commands.move(FolderMoveRequest(listOf(1L), targetFolderId = 8L))

        assertEquals(FolderMoveResult.Failed(failure), result)
    }

    @Test
    fun `create reads the stored folder back`() = runTest {
        whenever(foldersRepository.createFolder("Taxes")).thenReturn(8L)
        whenever(foldersRepository.getFolderById(8L)).thenReturn(folder(8L, "Taxes"))

        val result = commands.create("Taxes")

        assertEquals(FolderCommandResult.Created(8L, folder(8L, "Taxes")), result)
    }

    @Test
    fun `create reports the id even when the folder cannot be read back`() = runTest {
        whenever(foldersRepository.createFolder("Taxes")).thenReturn(8L)
        whenever(foldersRepository.getFolderById(8L)).thenReturn(null)

        val result = commands.create("Taxes") as FolderCommandResult.Created

        assertEquals(8L, result.folderId)
        assertNull(result.folder)
    }

    @Test
    fun `createForMove does not read the folder back`() = runTest {
        whenever(foldersRepository.createFolder("Taxes")).thenReturn(8L)

        val result = commands.createForMove("Taxes")

        assertEquals(FolderCommandResult.Created(8L, null), result)
        verify(foldersRepository, never()).getFolderById(any())
    }

    @Test
    fun `name conflicts and over-long names are rejections, not failures`() = runTest {
        whenever(foldersRepository.createFolder("Taxes"))
            .thenAnswer { throw FolderException.FolderAlreadyExists("Taxes") }
        whenever(foldersRepository.renameFolder(eq(8L), any()))
            .thenAnswer { throw FolderException.FolderNameTooLong(32) }

        assertEquals(
            FolderCommandResult.Rejected(FolderCommandRejection.NAME_ALREADY_EXISTS),
            commands.create("Taxes")
        )
        assertEquals(
            FolderCommandResult.Rejected(FolderCommandRejection.NAME_TOO_LONG),
            commands.rename(8L, "a".repeat(40))
        )
    }

    @Test
    fun `an empty name stays a failure, as it always was`() = runTest {
        whenever(foldersRepository.createFolder("")).thenAnswer { throw FolderException.FolderNameEmpty() }

        val result = commands.create("")

        assertTrue(result is FolderCommandResult.Failed)
    }

    @Test
    fun `rename reports success`() = runTest {
        assertEquals(FolderCommandResult.Renamed, commands.rename(8L, "Taxes"))
        verify(foldersRepository).renameFolder(8L, "Taxes")
    }

    @Test
    fun `pinning stops at the limit without touching the repository`() = runTest {
        val result = commands.setPinned(8L, pinned = true, currentPinnedCount = MAX_PINNED_FOLDERS)

        assertEquals(FolderCommandResult.Rejected(FolderCommandRejection.PIN_LIMIT_REACHED), result)
        verify(foldersRepository, never()).setFolderPinned(any(), any())
    }

    @Test
    fun `pinning below the limit succeeds`() = runTest {
        val result = commands.setPinned(8L, pinned = true, currentPinnedCount = MAX_PINNED_FOLDERS - 1)

        assertEquals(FolderCommandResult.PinChanged(true), result)
        verify(foldersRepository).setFolderPinned(8L, true)
    }

    @Test
    fun `unpinning is never blocked by the limit`() = runTest {
        val result = commands.setPinned(8L, pinned = false, currentPinnedCount = MAX_PINNED_FOLDERS)

        assertEquals(FolderCommandResult.PinChanged(false), result)
        verify(foldersRepository).setFolderPinned(8L, false)
    }

    @Test
    fun `delete counts the documents before removing the folder`() = runTest {
        whenever(documentsRepository.getDocumentCountByFolder(8L)).thenReturn(3)

        val result = commands.deleteKeepingDocuments(8L)

        assertEquals(FolderCommandResult.Deleted(3), result)
        inOrder(documentsRepository, foldersRepository) {
            verify(documentsRepository).getDocumentCountByFolder(8L)
            verify(foldersRepository).deleteFolderKeepingDocuments(8L)
        }
    }

    @Test
    fun `a failing delete is reported, not thrown`() = runTest {
        val failure = IllegalStateException("db down")
        whenever(documentsRepository.getDocumentCountByFolder(8L)).thenThrow(failure)

        assertEquals(FolderCommandResult.Failed(failure), commands.deleteKeepingDocuments(8L))
    }

    @Test
    fun `document count failures are reported`() = runTest {
        val failure = IllegalStateException("db down")
        whenever(documentsRepository.getDocumentCountByFolder(8L)).thenThrow(failure)

        assertEquals(FolderCountResult.Failed(failure), commands.documentCountIn(8L))
    }

    @Test
    fun `a cancelled move is not reported as a failed one`() = runTest {
        lateinit var caller: Job
        var result: FolderMoveResult? = null
        documentsRepository.stub {
            onBlocking { getDocument(1L) } doSuspendableAnswer {
                caller.cancel()
                throw IllegalStateException("db closed")
            }
        }

        caller = launch { result = commands.move(FolderMoveRequest(listOf(1L), targetFolderId = 8L)) }
        caller.join()

        assertTrue(caller.isCancelled)
        assertNull(result)
    }

    @Test
    fun `a cancelled folder command is not reported as a failed one`() = runTest {
        lateinit var caller: Job
        var result: FolderCommandResult? = null
        foldersRepository.stub {
            onBlocking { renameFolder(8L, "Taxes") } doSuspendableAnswer {
                caller.cancel()
                throw IllegalStateException("db closed")
            }
        }

        caller = launch { result = commands.rename(8L, "Taxes") }
        caller.join()

        assertTrue(caller.isCancelled)
        assertNull(result)
    }

    @Test
    fun `a cancelled document count is not reported as a failed one`() = runTest {
        lateinit var caller: Job
        var result: FolderCountResult? = null
        documentsRepository.stub {
            onBlocking { getDocumentCountByFolder(8L) } doSuspendableAnswer {
                caller.cancel()
                throw IllegalStateException("db closed")
            }
        }

        caller = launch { result = commands.documentCountIn(8L) }
        caller.join()

        assertTrue(caller.isCancelled)
        assertNull(result)
    }

    /** A cancellation that is not the caller's stays an ordinary failure while the caller runs. */
    @Test
    fun `a foreign cancellation in a move is reported as a failure`() = runTest {
        val failure = CancellationException("someone else's")
        stubDocuments(document(1L, folderId = null))
        whenever(documentsRepository.moveDocumentsToFolder(any(), any())).thenThrow(failure)

        val result = commands.move(FolderMoveRequest(listOf(1L), targetFolderId = 8L))

        assertEquals(FolderMoveResult.Failed(failure), result)
    }

    private suspend fun stubDocuments(vararg documents: DocumentItem) {
        documents.forEach { document ->
            whenever(documentsRepository.getDocument(document.id)).thenReturn(document)
        }
    }

    private fun document(id: Long, folderId: Long?, category: String? = null): DocumentItem =
        DocumentItem(
            id = id,
            fileName = "doc-$id.pdf",
            fileUri = "uri-$id",
            thumbnailUri = null,
            createdAt = 0L,
            pageCount = 1,
            folderId = folderId,
            category = category
        )

    private fun folder(id: Long, name: String): FolderItem =
        FolderItem(id = id, name = name, createdAt = 0L)
}

/** One mock for the roles the subject reaches, so stubs and verifications stay on one object. */
private interface CommandsAndQueries : DocumentCommands, DocumentQueries
