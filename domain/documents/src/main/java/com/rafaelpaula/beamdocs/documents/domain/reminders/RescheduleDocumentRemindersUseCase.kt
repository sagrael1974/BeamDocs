package com.rafaelpaula.beamdocs.documents.domain.reminders

import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import javax.inject.Inject

/**
 * Re-derives every committed reminder's moment and hands it back to the scheduler.
 *
 * A reminder is stored as a local date and a local time, so the instant it means depends on the
 * device's current zone. Enqueued work, by contrast, carries a fixed delay: moving the clock or the
 * time zone shifts what the reminder means without shifting the work. This use case closes that gap
 * - the scheduler recomputes the moment in the zone that is current now, and cancels work whose
 * moment is no longer reachable.
 *
 * Pending reminders are deliberately absent: their document is still under review, and the post-scan
 * save is what schedules them once it is committed.
 *
 * **Best effort per reminder.** One reminder that cannot be scheduled must not cost the rest their
 * reschedule, so a failure is swallowed here rather than aborting the sweep.
 */
class RescheduleDocumentRemindersUseCase @Inject constructor(
    private val remindersRepository: DocumentRemindersRepository,
    private val reminderScheduler: ReminderScheduler
) {
    suspend operator fun invoke() {
        remindersRepository.getCommittedReminders().forEach { reminder ->
            runCatching { reminderScheduler.schedule(reminder) }
        }
    }
}
