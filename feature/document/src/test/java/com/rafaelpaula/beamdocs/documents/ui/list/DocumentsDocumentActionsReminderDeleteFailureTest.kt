package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.reminders.DeleteDocumentReminderUseCase
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * Removing a due date from a list surface (Terminy, scope S4a item 5i): when the write fails, the
 * due date and its notification are kept and the screen gets the delete-failed error, not the
 * success message.
 */
class DocumentsDocumentActionsReminderDeleteFailureTest {

    private val errorTracker: ErrorTracker = mock()
    private val remindersRepository: DocumentRemindersRepository = mock()
    private val reminderScheduler: ReminderScheduler = mock()
    private val events = DocumentsListEventEmitter()

    private val actions = DocumentsDocumentActions(
        documentCommands = mock(),
        documentQueries = mock(),
        deleteDocument = mock(),
        deleteDocumentReminder = DeleteDocumentReminderUseCase(remindersRepository, reminderScheduler),
        errorTracker = errorTracker
    )

    @Test
    fun `a reminder delete whose write fails keeps the notification and reports the delete failure`() = runTest {
        whenever(remindersRepository.deleteReminder(any())).thenThrow(IllegalStateException("synthetic write failure"))
        val received = collectEvents()

        actions.deleteReminder(events, reminderId = "reminder-1")

        assertEquals(listOf<DocumentsEvent>(DocumentsEvent.Error(R.string.error_delete_failed)), received)
        verify(reminderScheduler, never()).cancel(any())
        verify(errorTracker).logNonFatal(any(), anyOrNull())
    }

    private fun TestScope.collectEvents(): List<DocumentsEvent> {
        val received = mutableListOf<DocumentsEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            events.events.collect { received += it }
        }
        return received
    }
}
