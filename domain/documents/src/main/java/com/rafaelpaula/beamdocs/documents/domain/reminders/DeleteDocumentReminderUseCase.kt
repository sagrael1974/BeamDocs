package com.rafaelpaula.beamdocs.documents.domain.reminders

import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import javax.inject.Inject

class DeleteDocumentReminderUseCase @Inject constructor(
    private val remindersRepository: DocumentRemindersRepository,
    private val reminderScheduler: ReminderScheduler
) {
    suspend operator fun invoke(reminderId: String) {
        remindersRepository.deleteReminder(reminderId)
        reminderScheduler.cancel(reminderId)
    }
}
