package com.rafaelpaula.beamdocs.documents.domain.reminders

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class RescheduleDocumentRemindersUseCaseTest {

    @Test
    fun `every committed reminder is handed back to the scheduler`() = runTest {
        val scheduler = RecordingScheduler()
        val useCase = RescheduleDocumentRemindersUseCase(
            remindersRepository = FakeRepository(listOf(reminder("a"), reminder("b"))),
            reminderScheduler = scheduler
        )

        useCase()

        assertEquals(listOf("a", "b"), scheduler.scheduled)
    }

    @Test
    fun `a reminder that cannot be scheduled does not cost the rest their reschedule`() = runTest {
        val scheduler = RecordingScheduler(failFor = "b")
        val useCase = RescheduleDocumentRemindersUseCase(
            remindersRepository = FakeRepository(listOf(reminder("a"), reminder("b"), reminder("c"))),
            reminderScheduler = scheduler
        )

        useCase()

        assertEquals(listOf("a", "c"), scheduler.scheduled)
    }

    @Test
    fun `cancellation ends the sweep instead of being swallowed`() {
        val scheduler = RecordingScheduler(cancelFor = "b")
        val useCase = RescheduleDocumentRemindersUseCase(
            remindersRepository = FakeRepository(listOf(reminder("a"), reminder("b"), reminder("c"))),
            reminderScheduler = scheduler
        )

        assertThrows(CancellationException::class.java) { runBlocking { useCase() } }

        assertEquals(listOf("a"), scheduler.scheduled)
    }

    @Test
    fun `an empty library schedules nothing`() = runTest {
        val scheduler = RecordingScheduler()

        RescheduleDocumentRemindersUseCase(FakeRepository(emptyList()), scheduler)()

        assertEquals(emptyList<String>(), scheduler.scheduled)
    }

    private fun reminder(id: String) = DocumentReminder(
        reminderId = id,
        documentId = 1L,
        title = "Due",
        dueDate = "2026-09-01",
        reminderOption = DocumentReminderOption.ONE_DAY,
        source = DocumentReminderSource.MANUAL,
        createdAt = 1L,
        updatedAt = 1L
    )

    private class RecordingScheduler(
        private val failFor: String? = null,
        private val cancelFor: String? = null
    ) : ReminderScheduler {
        val scheduled = mutableListOf<String>()

        override fun schedule(reminder: DocumentReminder) {
            if (reminder.reminderId == failFor) throw IllegalStateException("no slot")
            if (reminder.reminderId == cancelFor) throw CancellationException("scope cancelled")
            scheduled += reminder.reminderId
        }

        override fun cancel(reminderId: String) = Unit
    }

    private class FakeRepository(
        private val committed: List<DocumentReminder>
    ) : DocumentRemindersRepository {
        override fun observeCommittedReminders(): Flow<List<DocumentReminder>> = flowOf(committed)
        override suspend fun getCommittedReminders(): List<DocumentReminder> = committed
        override fun observeDocumentReminders(documentId: Long): Flow<List<DocumentReminder>> =
            flowOf(emptyList())
        override suspend fun getDocumentReminders(documentId: Long): List<DocumentReminder> =
            emptyList()
        override suspend fun getReminder(reminderId: String): DocumentReminder? = null
        override suspend fun upsertReminder(reminder: DocumentReminder): List<String> = emptyList()
        override suspend fun commitPendingReminders(documentId: Long) = Unit
        override suspend fun deleteReminder(reminderId: String) = Unit
    }
}
