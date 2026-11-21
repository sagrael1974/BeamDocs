package com.rafaelpaula.beamdocs.documents.data.repository

import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.documents.data.local.DocumentReminderDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentReminderEntity
import com.rafaelpaula.beamdocs.documents.data.local.toEntity
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.argThat
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.mockito.kotlin.verify

class DocumentRemindersRepositoryImplTest {

    private val dao: DocumentReminderDao = mock()
    private val repository = DocumentRemindersRepositoryImpl(dao, clock = SystemDefaultZoneClock)

    @Test
    fun `upsert stores pending reminder draft as the document's only reminder`() = runTest {
        repository.upsertReminder(reminder(isPending = true))

        verify(dao).replaceForDocument(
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
    fun `upsert reports the reminders the write displaced`() = runTest {
        whenever(dao.replaceForDocument(org.mockito.kotlin.any()))
            .thenReturn(listOf("older-reminder"))

        val displaced = repository.upsertReminder(reminder(isPending = false))

        assertEquals(listOf("older-reminder"), displaced)
    }

    @Test
    fun `commit pending reminders targets document`() = runTest {
        repository.commitPendingReminders(42L)

        verify(dao).commitPendingForDocument(
            org.mockito.kotlin.eq(42L),
            org.mockito.kotlin.any()
        )
    }

    @Test
    fun `observe committed reminders maps dao entities`() = runTest {
        whenever(dao.observeCommitted()).thenReturn(flowOf(listOf(reminder(isPending = false).toEntity())))

        val reminders = repository.observeCommittedReminders().first()

        assertEquals(listOf("reminder-1"), reminders.map { it.reminderId })
        assertEquals(false, reminders.single().isPending)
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
