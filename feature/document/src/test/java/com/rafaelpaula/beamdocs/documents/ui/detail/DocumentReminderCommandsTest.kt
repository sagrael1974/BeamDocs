package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.reminders.DeleteDocumentReminderUseCase
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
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
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class DocumentReminderCommandsTest {

    private lateinit var remindersRepository: DocumentRemindersRepository
    private lateinit var reminderScheduler: ReminderScheduler
    private lateinit var commands: DocumentReminderCommands

    @Before
    fun setUp() {
        // A suspend function erases to `Any?`, so Mockito cannot infer an empty list for the
        // displaced ids the way it would for a blocking `List` return.
        remindersRepository = mock {
            onBlocking { upsertReminder(any()) } doReturn emptyList()
        }
        reminderScheduler = mock()
        commands = DocumentReminderCommands(
            remindersRepository = remindersRepository,
            reminderScheduler = reminderScheduler,
            deleteDocumentReminderUseCase = DeleteDocumentReminderUseCase(
                remindersRepository = remindersRepository,
                reminderScheduler = reminderScheduler
            ),
            // createdAt and updatedAt come from this clock, not from a parameter of upsert.
            clock = Clock.fixed(Instant.ofEpochMilli(NOW), ZoneOffset.UTC)
        )
    }

    @Test
    fun `new reminder is persisted and scheduled`() = runTest {
        val result = commands.upsert(request())

        assertEquals(DocumentReminderCommandResult.Saved, result)
        val saved = captureSaved()
        assertEquals(DOCUMENT_ID, saved.documentId)
        assertEquals("Pay the invoice", saved.title)
        assertEquals(NOW, saved.createdAt)
        assertEquals(NOW, saved.updatedAt)
        assertTrue(saved.reminderId.isNotBlank())
        verify(reminderScheduler).schedule(saved)
    }

    @Test
    fun `updating an existing reminder keeps its id and creation time`() = runTest {
        whenever(remindersRepository.getReminder("reminder-1")).thenReturn(
            DocumentReminder(
                reminderId = "reminder-1",
                documentId = DOCUMENT_ID,
                title = "Old title",
                dueDate = "2026-01-01",
                reminderOption = DocumentReminderOption.NONE,
                source = DocumentReminderSource.MANUAL,
                createdAt = 1_000L,
                updatedAt = 1_000L
            )
        )

        commands.upsert(request(existingReminderId = "reminder-1"))

        val saved = captureSaved()
        assertEquals("reminder-1", saved.reminderId)
        assertEquals(1_000L, saved.createdAt)
        assertEquals(NOW, saved.updatedAt)
    }

    @Test
    fun `the chosen reminder time is persisted, and its absence stays absent`() = runTest {
        commands.upsert(request(reminderTime = "07:15"))

        assertEquals("07:15", captureSaved().reminderTime)
    }

    @Test
    fun `a reminder without a chosen time is persisted without one`() = runTest {
        commands.upsert(request())

        assertNull(captureSaved().reminderTime)
    }

    @Test
    fun `a blank title falls back to the document name`() = runTest {
        commands.upsert(request(title = "   "))

        assertEquals("Invoice", captureSaved().title)
    }

    @Test
    fun `a pending document is persisted but not scheduled`() = runTest {
        val result = commands.upsert(request(isPending = true))

        assertEquals(DocumentReminderCommandResult.Saved, result)
        verify(remindersRepository).upsertReminder(any())
        verify(reminderScheduler, never()).schedule(any())
    }

    @Test
    fun `a scheduling failure does not fail the write`() = runTest {
        whenever(reminderScheduler.schedule(any())).thenThrow(IllegalStateException("no alarm slot"))

        val result = commands.upsert(request())

        assertEquals(DocumentReminderCommandResult.Saved, result)
        verify(remindersRepository).upsertReminder(any())
    }

    @Test
    fun `a failed write is reported`() = runTest {
        whenever(remindersRepository.upsertReminder(any()))
            .thenThrow(IllegalStateException("database closed"))

        val result = commands.upsert(request())

        assertTrue(result is DocumentReminderCommandResult.Failed)
        verify(reminderScheduler, never()).schedule(any())
    }

    @Test
    fun `work displaced by the write is cancelled`() = runTest {
        whenever(remindersRepository.upsertReminder(any()))
            .thenReturn(listOf("stale-1", "stale-2"))

        val result = commands.upsert(request())

        assertEquals(DocumentReminderCommandResult.Saved, result)
        val saved = captureSaved()
        verify(reminderScheduler).cancel("stale-1")
        verify(reminderScheduler).cancel("stale-2")
        verify(reminderScheduler).schedule(saved)
    }

    @Test
    fun `a failed cancellation of displaced work does not fail the write`() = runTest {
        whenever(remindersRepository.upsertReminder(any())).thenReturn(listOf("stale-1"))
        whenever(reminderScheduler.cancel("stale-1"))
            .thenThrow(IllegalStateException("work manager unavailable"))

        val result = commands.upsert(request())

        assertEquals(DocumentReminderCommandResult.Saved, result)
        val saved = captureSaved()
        verify(reminderScheduler).schedule(saved)
    }

    @Test
    fun `a pending document still cancels the work it displaced`() = runTest {
        whenever(remindersRepository.upsertReminder(any())).thenReturn(listOf("stale-1"))

        commands.upsert(request(isPending = true))

        verify(reminderScheduler).cancel("stale-1")
        verify(reminderScheduler, never()).schedule(any())
    }

    @Test
    fun `delete removes the reminder and its alarm`() = runTest {
        val result = commands.delete("reminder-1")

        assertEquals(DocumentReminderCommandResult.Deleted, result)
        verify(remindersRepository).deleteReminder("reminder-1")
        verify(reminderScheduler).cancel("reminder-1")
    }

    @Test
    fun `a failed delete is reported`() = runTest {
        whenever(remindersRepository.deleteReminder("reminder-1"))
            .thenThrow(IllegalStateException("database closed"))

        assertTrue(commands.delete("reminder-1") is DocumentReminderCommandResult.Failed)
    }

    @Test
    fun `a cancelled save is not reported as a failed one`() = runTest {
        lateinit var caller: Job
        var result: DocumentReminderCommandResult? = null
        remindersRepository.stub {
            onBlocking { upsertReminder(any()) } doSuspendableAnswer {
                caller.cancel()
                throw IllegalStateException("database closed")
            }
        }

        caller = launch { result = commands.upsert(request()) }
        caller.join()

        assertTrue(caller.isCancelled)
        assertNull(result)
        verify(reminderScheduler, never()).schedule(any())
    }

    /**
     * Pins a kept limit rather than a fix: scheduling does not suspend, so the only cancellation the
     * command can see after a write is the one the repository reports once that write committed.
     * The reminder then stays stored without an alarm until the next reschedule.
     */
    @Test
    fun `a save cancelled after its write committed leaves the reminder unscheduled`() = runTest {
        lateinit var caller: Job
        var result: DocumentReminderCommandResult? = null
        remindersRepository.stub {
            onBlocking { upsertReminder(any()) } doSuspendableAnswer {
                caller.cancel()
                throw CancellationException("reported after the commit")
            }
        }

        caller = launch { result = commands.upsert(request()) }
        caller.join()

        assertTrue(caller.isCancelled)
        assertNull(result)
        verify(remindersRepository).upsertReminder(any())
        verify(reminderScheduler, never()).schedule(any())
    }

    @Test
    fun `a cancelled delete is not reported as a failed one`() = runTest {
        lateinit var caller: Job
        var result: DocumentReminderCommandResult? = null
        remindersRepository.stub {
            onBlocking { deleteReminder("reminder-1") } doSuspendableAnswer {
                caller.cancel()
                throw IllegalStateException("database closed")
            }
        }

        caller = launch { result = commands.delete("reminder-1") }
        caller.join()

        assertTrue(caller.isCancelled)
        assertNull(result)
    }

    /** A cancellation that is not the caller's stays an ordinary failure while the caller runs. */
    @Test
    fun `a foreign cancellation in a delete is reported as a failure`() = runTest {
        val failure = CancellationException("someone else's")
        whenever(remindersRepository.deleteReminder("reminder-1")).thenThrow(failure)

        assertEquals(DocumentReminderCommandResult.Failed(failure), commands.delete("reminder-1"))
    }

    private suspend fun captureSaved(): DocumentReminder {
        val captor = argumentCaptor<DocumentReminder>()
        verify(remindersRepository).upsertReminder(captor.capture())
        return captor.firstValue
    }

    private fun request(
        existingReminderId: String? = null,
        title: String = "Pay the invoice",
        isPending: Boolean = false,
        reminderTime: String? = null
    ) = DocumentReminderRequest(
        documentId = DOCUMENT_ID,
        existingReminderId = existingReminderId,
        title = title,
        fallbackTitle = "Invoice",
        dueDate = "2026-03-01",
        reminderTime = reminderTime,
        reminderOption = DocumentReminderOption.THREE_DAYS,
        source = DocumentReminderSource.MANUAL,
        isPending = isPending
    )

    private companion object {
        const val DOCUMENT_ID = 42L
        const val NOW = 5_000L
    }
}
