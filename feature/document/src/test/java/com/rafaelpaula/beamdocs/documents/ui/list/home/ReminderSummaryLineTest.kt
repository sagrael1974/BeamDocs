package com.rafaelpaula.beamdocs.documents.ui.list.home

import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderSummaryLineTest {

    @Test
    fun `overdue is named in words, not only by colour`() {
        assertEquals(ReminderSummaryLine.Overdue, reminderSummaryLine(ReminderStatus.OVERDUE))
    }

    @Test
    fun `today and tomorrow read as words`() {
        assertEquals(ReminderSummaryLine.Today, reminderSummaryLine(ReminderStatus.TODAY))
        assertEquals(ReminderSummaryLine.Tomorrow, reminderSummaryLine(ReminderStatus.TOMORROW))
    }

    @Test
    fun `anything later names the compact date`() {
        assertEquals(ReminderSummaryLine.OnDate, reminderSummaryLine(ReminderStatus.UPCOMING))
        assertEquals(ReminderSummaryLine.OnDate, reminderSummaryLine(ReminderStatus.LATER))
    }
}
