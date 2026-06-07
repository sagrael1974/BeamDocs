package com.rafaelpaula.beamdocs.documents.domain.reminders

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder

interface ReminderScheduler {
    fun schedule(reminder: DocumentReminder)
    fun cancel(reminderId: String)
}
