package com.rafaelpaula.beamdocs.documents.data.worker

import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeParseException
import java.util.concurrent.TimeUnit
import javax.inject.Inject

class WorkManagerReminderScheduler @Inject constructor(
    private val workManager: WorkManager
) : ReminderScheduler {

    override fun schedule(reminder: DocumentReminder) {
        if (reminder.reminderOffsetDays == null) {
            cancel(reminder.reminderId)
            return
        }
        val delayMillis = reminder.delayMillisUntilReminder()
        val work = OneTimeWorkRequestBuilder<DocumentReminderWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(DocumentReminderWorker.KEY_REMINDER_ID to reminder.reminderId))
            .build()

        workManager.enqueueUniqueWork(
            DocumentReminderWorker.getWorkName(reminder.reminderId),
            ExistingWorkPolicy.REPLACE,
            work
        )
    }

    override fun cancel(reminderId: String) {
        workManager.cancelUniqueWork(DocumentReminderWorker.getWorkName(reminderId))
    }

    private fun DocumentReminder.delayMillisUntilReminder(): Long {
        val reminderAt = try {
            LocalDate.parse(dueDate)
                .minusDays(requireNotNull(reminderOffsetDays).toLong())
                .atTime(DEFAULT_REMINDER_TIME)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        } catch (_: DateTimeParseException) {
            System.currentTimeMillis()
        }
        return (reminderAt - System.currentTimeMillis()).coerceAtLeast(0L)
    }

    private companion object {
        val DEFAULT_REMINDER_TIME: LocalTime = LocalTime.of(9, 0)
    }
}
