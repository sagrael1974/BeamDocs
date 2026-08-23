package com.rafaelpaula.beamdocs.reminders

import android.content.Intent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderRescheduleTriggerTest {

    @Test
    fun `a reboot, a clock change and a zone change each trigger a reschedule`() {
        listOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED
        ).forEach { action ->
            assertTrue(action, ReminderRescheduleTrigger.isRescheduleAction(action))
        }
    }

    @Test
    fun `the accepted actions are exactly the strings the manifest filters on`() {
        assertTrue(ReminderRescheduleTrigger.isRescheduleAction("android.intent.action.BOOT_COMPLETED"))
        assertTrue(ReminderRescheduleTrigger.isRescheduleAction("android.intent.action.TIME_SET"))
        assertTrue(ReminderRescheduleTrigger.isRescheduleAction("android.intent.action.TIMEZONE_CHANGED"))
    }

    @Test
    fun `anything else is ignored`() {
        listOf(
            null,
            "",
            "android.intent.action.SCREEN_ON",
            "com.rafaelpaula.beamdocs.action.OPEN_REMINDER"
        ).forEach { action ->
            assertFalse("$action", ReminderRescheduleTrigger.isRescheduleAction(action))
        }
    }
}
