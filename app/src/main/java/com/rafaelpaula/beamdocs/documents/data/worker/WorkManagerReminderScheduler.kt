package com.rafaelpaula.beamdocs.documents.data.worker

import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderSchedulePolicy
import java.time.Clock
import java.time.Duration
import java.util.concurrent.TimeUnit
import javax.inject.Inject

class WorkManagerReminderScheduler(
    private val workManager: WorkManager,
    private val clock: Clock
) : ReminderScheduler {

    // The zone has to be read at scheduling time, not at construction: this is bound as a
    // @Singleton, so a clock with a baked-in zone would keep re-deriving reminders in whatever
    // zone the process started in - the reschedule after a zone change would then either move
    // nothing or move every reminder by the wrong offset.
    @Inject
    constructor(workManager: WorkManager) : this(workManager, SystemDefaultZoneClock)

    override fun schedule(reminder: DocumentReminder) {
        val now = clock.instant()
        val reminderAt = ReminderSchedulePolicy.scheduleAt(
            dueDate = reminder.dueDate,
            option = reminder.reminderOption,
            reminderTime = reminder.reminderTime,
            now = now,
            zone = clock.zone
        )
        if (reminderAt == null) {
            cancel(reminder.reminderId)
            return
        }
        val delayMillis = Duration.between(now, reminderAt).toMillis()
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
}
