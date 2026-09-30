package com.rafaelpaula.beamdocs.documents.ui.reminders

import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderDueWordingTest {

    @Test
    fun `overdue is named in words, not only by colour`() {
        assertEquals(ReminderDueWording.Overdue, reminderDueWording(ReminderStatus.OVERDUE))
    }

    @Test
    fun `today and tomorrow read as words`() {
        assertEquals(ReminderDueWording.Today, reminderDueWording(ReminderStatus.TODAY))
        assertEquals(ReminderDueWording.Tomorrow, reminderDueWording(ReminderStatus.TOMORROW))
    }

    @Test
    fun `anything later names the compact date`() {
        assertEquals(ReminderDueWording.OnDate, reminderDueWording(ReminderStatus.UPCOMING))
        assertEquals(ReminderDueWording.OnDate, reminderDueWording(ReminderStatus.LATER))
    }
}
