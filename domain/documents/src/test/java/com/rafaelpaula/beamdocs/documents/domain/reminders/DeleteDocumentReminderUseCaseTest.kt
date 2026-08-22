package com.rafaelpaula.beamdocs.documents.domain.reminders

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class DeleteDocumentReminderUseCaseTest {

    @Test
    fun `deletes reminder and cancels scheduled work`() = runTest {
        val repository = FakeDocumentRemindersRepository()
        val scheduler = FakeReminderScheduler()
        val useCase = DeleteDocumentReminderUseCase(repository, scheduler)

        useCase("reminder-42")

        assertEquals(listOf("reminder-42"), repository.deletedIds)
        assertEquals(listOf("reminder-42"), scheduler.cancelledIds)
    }

    private class FakeDocumentRemindersRepository : DocumentRemindersRepository {
        val deletedIds = mutableListOf<String>()

        override fun observeCommittedReminders(): Flow<List<DocumentReminder>> = emptyFlow()
        override suspend fun getCommittedReminders(): List<DocumentReminder> = emptyList()
        override fun observeDocumentReminders(documentId: Long): Flow<List<DocumentReminder>> = emptyFlow()
        override suspend fun getDocumentReminders(documentId: Long): List<DocumentReminder> = emptyList()
        override suspend fun getReminder(reminderId: String): DocumentReminder? = null
        override suspend fun upsertReminder(reminder: DocumentReminder): List<String> = emptyList()
        override suspend fun commitPendingReminders(documentId: Long) = Unit

        override suspend fun deleteReminder(reminderId: String) {
            deletedIds += reminderId
        }
    }

    private class FakeReminderScheduler : ReminderScheduler {
        val cancelledIds = mutableListOf<String>()

        override fun schedule(reminder: DocumentReminder) = Unit

        override fun cancel(reminderId: String) {
            cancelledIds += reminderId
        }
    }
}
