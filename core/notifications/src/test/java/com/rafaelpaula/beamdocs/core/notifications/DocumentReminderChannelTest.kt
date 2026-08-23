package com.rafaelpaula.beamdocs.core.notifications

import android.app.NotificationManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentReminderChannelTest {

    @Test
    fun belowOreoTheChannelIsEnabledWithoutLookingOneUp() {
        var asked = false

        val enabled = DocumentReminderChannel.isEnabled(sdkInt = 25) {
            asked = true
            NotificationManager.IMPORTANCE_NONE
        }

        assertTrue(enabled)
        assertFalse("notification channels do not exist below API 26", asked)
    }

    @Test
    fun aChannelThatWasNeverCreatedCountsAsEnabled() {
        assertTrue(DocumentReminderChannel.isEnabled(sdkInt = 33) { null })
    }

    @Test
    fun aChannelTheUserTurnedOffCountsAsDisabled() {
        assertFalse(
            DocumentReminderChannel.isEnabled(sdkInt = 33) { NotificationManager.IMPORTANCE_NONE }
        )
    }

    @Test
    fun aChannelLoweredToTheQuietestLevelStillCountsAsEnabled() {
        assertTrue(
            DocumentReminderChannel.isEnabled(sdkInt = 33) { NotificationManager.IMPORTANCE_MIN }
        )
    }
}
