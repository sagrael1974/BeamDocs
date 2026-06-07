package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.documents.data.local.DocumentReminderDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentReminderEntity
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.mockito.kotlin.argThat
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

class DocumentRemindersRepositoryImplTest {

    private val dao: DocumentReminderDao = mock()
    private val repository = DocumentRemindersRepositoryImpl(dao)

    @Test
    fun `upsert stores pending reminder draft`() = runTest {
        repository.upsertReminder(reminder(isPending = true))

        verify(dao).upsert(
            argThat<DocumentReminderEntity> {
                reminderId == "reminder-1" &&
                    documentId == 42L &&
                    dueDate == "2026-06-15" &&
                    reminderOption == DocumentReminderOption.ONE_DAY &&
                    isPending
            }
        )
    }

    @Test
    fun `commit pending reminders targets document`() = runTest {
        repository.commitPendingReminders(42L)

        verify(dao).commitPendingForDocument(
            org.mockito.kotlin.eq(42L),
            org.mockito.kotlin.any()
        )
    }

    private fun reminder(isPending: Boolean) = DocumentReminder(
        reminderId = "reminder-1",
        documentId = 42L,
        title = "Invoice due",
        dueDate = "2026-06-15",
        reminderOption = DocumentReminderOption.ONE_DAY,
        source = DocumentReminderSource.MANUAL,
        isPending = isPending,
        createdAt = 100L,
        updatedAt = 100L
    )
}
