package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCommands
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * A list action whose caller is cancelled is not a failed action: it shows no error, logs no
 * non-fatal and hands the cancellation on. A cancellation that is not the caller's stays a failure.
 */
class DocumentsDocumentActionsCancellationTest {

    private lateinit var caller: Job
    private val errorTracker: ErrorTracker = mock()
    private val events = DocumentsListEventEmitter()

    private val actions = DocumentsDocumentActions(
        documentCommands = cancellingTheCaller(),
        documentQueries = cancellingTheCaller(),
        deleteDocument = cancellingTheCaller(),
        deleteDocumentReminder = cancellingTheCaller(),
        errorTracker = errorTracker
    )

    /** The event stream is the only thing [DocumentsDocumentActions.sign] can be cancelled in. */
    @Test
    fun `a sign request cancelled while the event stream is full reports nothing`() = runTest {
        backgroundScope.launch { events.events.collect { awaitCancellation() } }
        runCurrent()
        repeat(EVENT_STREAM_SLOTS) { events.send(DocumentsEvent.ReminderDeleted) }

        caller = launch { actions.sign(events, id = 1L, thumbnailUri = null) }
        runCurrent()
        caller.cancel()
        caller.join()

        assertTrue(caller.isCancelled)
        verify(errorTracker, never()).logNonFatal(any(), anyOrNull())
    }

    @Test
    fun `a cancelled favorite toggle reports nothing`() = runTest {
        val received = collectEvents()

        caller = launch { actions.toggleFavorite(events, id = 1L, isFavorite = true) }
        caller.join()

        assertCancelledSilently(received)
    }

    @Test
    fun `a cancelled share reports nothing`() = runTest {
        val received = collectEvents()

        caller = launch { actions.share(events, ids = listOf(1L), asSelection = false) }
        caller.join()

        assertCancelledSilently(received)
    }

    @Test
    fun `a cancelled delete keeps the selection and reports nothing`() = runTest {
        val received = collectEvents()
        val deleted = mutableListOf<List<Long>>()

        caller = launch { actions.confirmDelete(events, ids = listOf(1L, 2L)) { deleted += it } }
        caller.join()

        assertCancelledSilently(received)
        assertEquals(emptyList<List<Long>>(), deleted)
    }

    @Test
    fun `a cancelled reminder delete reports nothing`() = runTest {
        val received = collectEvents()

        caller = launch { actions.deleteReminder(events, reminderId = "reminder-1") }
        caller.join()

        assertCancelledSilently(received)
    }

    @Test
    fun `a foreign cancellation in a favorite toggle is reported as a failure`() = runTest {
        val repository: DocumentsDocumentActionsCancellationDocumentRoles = mock()
        whenever(repository.updateFavorite(any(), any())).thenThrow(CancellationException("someone else's"))
        val actions = DocumentsDocumentActions(
            documentCommands = repository,
            documentQueries = repository,
            deleteDocument = mock(),
            deleteDocumentReminder = mock(),
            errorTracker = errorTracker
        )
        val received = collectEvents()

        actions.toggleFavorite(events, id = 1L, isFavorite = true)

        assertEquals(listOf(DocumentsEvent.Error(R.string.error_save_changes_failed)), received)
        verify(errorTracker).logNonFatal(any(), anyOrNull())
    }

    private fun TestScope.collectEvents(): List<DocumentsEvent> {
        val received = mutableListOf<DocumentsEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            events.events.collect { received += it }
        }
        return received
    }

    private fun assertCancelledSilently(received: List<DocumentsEvent>) {
        assertTrue(caller.isCancelled)
        assertEquals(emptyList<DocumentsEvent>(), received)
        verify(errorTracker, never()).logNonFatal(any(), anyOrNull())
    }

    private inline fun <reified T : Any> cancellingTheCaller(): T = mock(defaultAnswer = {
        caller.cancel()
        throw IllegalStateException("db closed")
    })

    private companion object {
        /** One event held by the stuck collector plus the emitter's ten buffered ones. */
        const val EVENT_STREAM_SLOTS = 11
    }
}

/** The document roles the subject under test is built from, behind one mock. */
private interface DocumentsDocumentActionsCancellationDocumentRoles : DocumentCommands, DocumentQueries
