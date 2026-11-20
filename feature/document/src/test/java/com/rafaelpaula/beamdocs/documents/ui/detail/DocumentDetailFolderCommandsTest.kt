package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.documents.domain.model.FolderException
import com.rafaelpaula.beamdocs.documents.domain.repository.CorrectionMemoryRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCommands
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.FolderLearningInput
import com.rafaelpaula.beamdocs.documents.domain.usecase.RecordFolderLearningUseCase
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
import org.mockito.kotlin.whenever

/**
 * Pins the detail-side learning contract: unlike the document list, an explicit move here records
 * correction memory as well as the folder preference, and it demotes a corrected rule *after* the
 * document has moved.
 */
class DocumentDetailFolderCommandsTest {

    private lateinit var foldersRepository: FoldersRepository
    private lateinit var documentsRepository: DocumentDetailFolderCommandsDocumentRoles
    private lateinit var correctionMemoryRepository: CorrectionMemoryRepository
    private lateinit var commands: DocumentDetailFolderCommands

    @Before
    fun setUp() {
        foldersRepository = mock()
        documentsRepository = mock()
        correctionMemoryRepository = mock()
        commands = DocumentDetailFolderCommands(
            foldersRepository = foldersRepository,
            recordFolderLearning = RecordFolderLearningUseCase(
                documentsRepository = documentsRepository,
                foldersRepository = foldersRepository,
                correctionMemoryRepository = correctionMemoryRepository
            )
        )
    }

    @Test
    fun `move records preference and correction memory`() = runTest {
        val result = commands.move(learningInput(selectedFolderId = 9L))

        assertEquals(DetailFolderCommandResult.Moved, result)
        verify(documentsRepository).moveDocumentsToFolder(listOf(DOCUMENT_ID), 9L)
        verify(foldersRepository).recordFolderPreference("invoice", 9L)
        verify(correctionMemoryRepository).recordFolderCorrection(
            analysisType = "INVOICE",
            issuer = "Acme",
            folderId = 9L,
            confidence = 0.9f
        )
    }

    @Test
    fun `an explicit move does not demote a rule that was not reviewed`() = runTest {
        commands.move(
            learningInput(
                selectedFolderId = 9L,
                preferredFolderId = 3L,
                preferredFolderMemoryRuleId = "rule-1"
            )
        )

        verify(documentsRepository).moveDocumentsToFolder(listOf(DOCUMENT_ID), 9L)
        verify(correctionMemoryRepository, never()).demoteRule(any(), any())
    }

    @Test
    fun `a move into the already preferred folder demotes nothing`() = runTest {
        commands.move(
            learningInput(
                selectedFolderId = 3L,
                preferredFolderId = 3L,
                preferredFolderMemoryRuleId = "rule-1"
            )
        )

        verify(correctionMemoryRepository, never()).demoteRule(any(), any())
    }

    @Test
    fun `a failed move is reported`() = runTest {
        whenever(documentsRepository.moveDocumentsToFolder(any(), any()))
            .thenThrow(IllegalStateException("database closed"))

        assertTrue(commands.move(learningInput(selectedFolderId = 9L)) is DetailFolderCommandResult.Failed)
    }

    @Test
    fun `create returns the new folder id and moves nothing`() = runTest {
        whenever(foldersRepository.createFolder("Bills")).thenReturn(11L)

        assertEquals(DetailFolderCommandResult.Created(11L), commands.create("Bills"))
        verify(documentsRepository, never()).moveDocumentsToFolder(any(), any())
    }

    @Test
    fun `create reports a duplicate name as a rejection, not a failure`() = runTest {
        whenever(foldersRepository.createFolder("Bills"))
            .thenAnswer { throw FolderException.FolderAlreadyExists("Bills") }

        assertEquals(DetailFolderCommandResult.NameAlreadyExists, commands.create("Bills"))
    }

    @Test
    fun `create reports an overlong name as a rejection`() = runTest {
        whenever(foldersRepository.createFolder("Bills"))
            .thenAnswer { throw FolderException.FolderNameTooLong(32) }

        assertEquals(DetailFolderCommandResult.NameTooLong, commands.create("Bills"))
    }

    @Test
    fun `createAndMove moves the document into the folder it just created`() = runTest {
        whenever(foldersRepository.createFolder("Bills")).thenReturn(11L)

        val result = commands.createAndMove("Bills", learningInput(selectedFolderId = null))

        assertEquals(DetailFolderCommandResult.Moved, result)
        verify(documentsRepository).moveDocumentsToFolder(listOf(DOCUMENT_ID), 11L)
        verify(foldersRepository).recordFolderPreference("invoice", 11L)
    }

    @Test
    fun `createAndMove reports a duplicate name as a rejection`() = runTest {
        whenever(foldersRepository.createFolder("Bills"))
            .thenAnswer { throw FolderException.FolderAlreadyExists("Bills") }

        assertEquals(
            DetailFolderCommandResult.NameAlreadyExists,
            commands.createAndMove("Bills", learningInput(selectedFolderId = null))
        )
        verify(documentsRepository, never()).moveDocumentsToFolder(any(), any())
    }

    @Test
    fun `a cancelled move is not reported as a failed one`() = runTest {
        lateinit var caller: Job
        var result: DetailFolderCommandResult? = null
        documentsRepository.stub {
            onBlocking { moveDocumentsToFolder(listOf(DOCUMENT_ID), 9L) } doSuspendableAnswer {
                caller.cancel()
                throw IllegalStateException("db closed")
            }
        }

        caller = launch { result = commands.move(learningInput(selectedFolderId = 9L)) }
        caller.join()

        assertTrue(caller.isCancelled)
        assertNull(result)
    }

    @Test
    fun `a cancelled folder creation is not reported as a failed one`() = runTest {
        lateinit var caller: Job
        var result: DetailFolderCommandResult? = null
        foldersRepository.stub {
            onBlocking { createFolder("Bills") } doSuspendableAnswer {
                caller.cancel()
                throw IllegalStateException("db closed")
            }
        }

        caller = launch { result = commands.create("Bills") }
        caller.join()

        assertTrue(caller.isCancelled)
        assertNull(result)
    }

    /** A cancellation that is not the caller's stays an ordinary failure while the caller runs. */
    @Test
    fun `a foreign cancellation in a move is reported as a failure`() = runTest {
        val failure = CancellationException("someone else's")
        whenever(documentsRepository.moveDocumentsToFolder(listOf(DOCUMENT_ID), 9L)).thenThrow(failure)

        assertEquals(
            DetailFolderCommandResult.Failed(failure),
            commands.move(learningInput(selectedFolderId = 9L))
        )
    }

    private fun learningInput(
        selectedFolderId: Long?,
        preferredFolderId: Long? = null,
        preferredFolderMemoryRuleId: String? = null
    ) = FolderLearningInput(
        documentId = DOCUMENT_ID,
        category = "invoice",
        analysisType = "INVOICE",
        issuer = "Acme",
        confidence = 0.9f,
        selectedFolderId = selectedFolderId,
        preferredFolderId = preferredFolderId,
        preferredFolderMemoryRuleId = preferredFolderMemoryRuleId
    )

    private companion object {
        const val DOCUMENT_ID = 42L
    }
}

/** The document roles the subject under test is built from, behind one mock. */
private interface DocumentDetailFolderCommandsDocumentRoles : DocumentCommands, DocumentQueries
