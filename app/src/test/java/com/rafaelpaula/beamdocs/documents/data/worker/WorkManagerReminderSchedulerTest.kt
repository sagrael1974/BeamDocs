package com.rafaelpaula.beamdocs.documents.data.worker

import androidx.work.ExistingWorkPolicy
import androidx.work.Operation
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class WorkManagerReminderSchedulerTest {

    private val workManager: WorkManager = mock()
    private val zone: ZoneId = ZoneId.of("Europe/Warsaw")
    private val scheduler = WorkManagerReminderScheduler(
        workManager,
        Clock.fixed(warsaw("2026-06-01T08:00"), zone)
    )

    @Test
    fun `schedule uses reminder id as unique replace key`() {
        whenever(
            workManager.enqueueUniqueWork(
                any<String>(),
                any<ExistingWorkPolicy>(),
                any<OneTimeWorkRequest>()
            )
        ).thenReturn(mock<Operation>())
        val reminder = reminder("reminder-1")

        scheduler.schedule(reminder)

        verify(workManager).enqueueUniqueWork(
            eq(DocumentReminderWorker.getWorkName("reminder-1")),
            eq(ExistingWorkPolicy.REPLACE),
            any<OneTimeWorkRequest>()
        )
    }

    @Test
    fun `cancel uses reminder id as unique work key`() {
        whenever(workManager.cancelUniqueWork(any())).thenReturn(mock<Operation>())

        scheduler.cancel("reminder-2")

        verify(workManager).cancelUniqueWork(DocumentReminderWorker.getWorkName("reminder-2"))
    }

    @Test
    fun `none reminder option cancels existing work without enqueueing new work`() {
        whenever(workManager.cancelUniqueWork(any())).thenReturn(mock<Operation>())
        val reminder = reminder("reminder-3", DocumentReminderOption.NONE)

        scheduler.schedule(reminder)

        verify(workManager).cancelUniqueWork(DocumentReminderWorker.getWorkName("reminder-3"))
        org.mockito.kotlin.verify(workManager, org.mockito.kotlin.never()).enqueueUniqueWork(
            any<String>(),
            any<ExistingWorkPolicy>(),
            any<OneTimeWorkRequest>()
        )
    }

    @Test
    fun `past reminder moment cancels existing work without enqueueing new work`() {
        whenever(workManager.cancelUniqueWork(any())).thenReturn(mock<Operation>())
        val pastScheduler = WorkManagerReminderScheduler(
            workManager,
            Clock.fixed(warsaw("2026-06-15T09:01"), zone)
        )

        pastScheduler.schedule(reminder("reminder-4", DocumentReminderOption.SAME_DAY))

        verify(workManager).cancelUniqueWork(DocumentReminderWorker.getWorkName("reminder-4"))
        org.mockito.kotlin.verify(workManager, org.mockito.kotlin.never()).enqueueUniqueWork(
            any<String>(),
            any<ExistingWorkPolicy>(),
            any<OneTimeWorkRequest>()
        )
    }

    private fun warsaw(localDateTime: String): Instant =
        LocalDateTime.parse(localDateTime).atZone(zone).toInstant()

    private fun reminder(
        id: String,
        option: DocumentReminderOption = DocumentReminderOption.ONE_DAY
    ) = DocumentReminder(
        reminderId = id,
        documentId = 10L,
        title = "Invoice due",
        dueDate = "2026-06-15",
        reminderOption = option,
        source = DocumentReminderSource.MANUAL,
        isPending = false,
        createdAt = 1L,
        updatedAt = 1L
    )
}
