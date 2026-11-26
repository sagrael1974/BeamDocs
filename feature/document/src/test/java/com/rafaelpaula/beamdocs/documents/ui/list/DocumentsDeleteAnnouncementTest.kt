package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.usecase.DeleteDocumentUseCase
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

/**
 * The `documents_deleted` plural and the `delete_documents_confirm_*` plurals are never asked for
 * 0: fr and pt map 0 to "one", whose text has no number, and their `tools:ignore="ImpliedQuantity"`
 * rests on this invariant.
 */
class DocumentsDeleteAnnouncementTest {

    private val deleteDocument: DeleteDocumentUseCase = mock()
    private val events = DocumentsListEventEmitter()
    private val actions = DocumentsDocumentActions(
        documentCommands = mock(),
        documentQueries = mock(),
        deleteDocument = deleteDocument,
        deleteDocumentReminder = mock(),
        errorTracker = mock()
    )

    @Test
    fun `an empty selection deletes nothing and announces nothing`() = runTest {
        val received = mutableListOf<DocumentsEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            events.events.collect { received += it }
        }

        actions.confirmDelete(events, ids = emptyList()) { }

        assertEquals(emptyList<DocumentsEvent>(), received)
        verify(deleteDocument, never()).invoke(any<Collection<Long>>())
        verify(deleteDocument, never()).invoke(any<Long>())
    }

    @Test
    fun `an empty selection asks for no delete confirmation`() = runTest {
        val received = mutableListOf<DocumentsEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            events.events.collect { received += it }
        }

        actions.requestDeleteConfirmation(events, ids = emptyList())

        assertEquals(emptyList<DocumentsEvent>(), received)
    }

    @Test
    fun `a delete announces the number of deleted documents`() = runTest {
        val received = mutableListOf<DocumentsEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            events.events.collect { received += it }
        }

        actions.confirmDelete(events, ids = listOf(1L)) { }

        assertEquals(listOf(DocumentsEvent.DocumentsDeleted(1)), received)
    }
}
