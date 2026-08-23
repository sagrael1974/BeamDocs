package com.rafaelpaula.beamdocs.core.notifications

import com.rafaelpaula.beamdocs.core.notifications.NotificationSettingsTarget.AppDetails
import com.rafaelpaula.beamdocs.core.notifications.NotificationSettingsTarget.AppNotifications
import com.rafaelpaula.beamdocs.core.notifications.NotificationSettingsTarget.Channel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderNotificationSettingsTest {

    @Test
    fun theChannelScreenIsOfferedFirstOnlyWhenTheChannelIsTheSwitchThatIsOff() {
        assertEquals(
            listOf(Channel, AppNotifications, AppDetails),
            ReminderNotificationSettings.targets(sdkInt = 33, deepLinkToChannel = true)
        )
    }

    @Test
    fun everyOtherStateStartsAtTheAppLevel() {
        assertEquals(
            listOf(AppNotifications, AppDetails),
            ReminderNotificationSettings.targets(sdkInt = 33, deepLinkToChannel = false)
        )
    }

    @Test
    fun belowOreoNoNotificationScreenIsOfferedBecauseChannelsDoNotExist() {
        assertEquals(
            listOf(AppDetails),
            ReminderNotificationSettings.targets(sdkInt = 25, deepLinkToChannel = true)
        )
    }

    @Test
    fun theFirstScreenThatResolvesIsTheOneThatOpens() {
        val started = mutableListOf<NotificationSettingsTarget>()

        val opened = ReminderNotificationSettings.open(
            listOf(Channel, AppNotifications, AppDetails)
        ) { target ->
            started += target
            true
        }

        assertEquals(Channel, opened)
        assertEquals(listOf(Channel), started)
    }

    @Test
    fun anUnresolvableDeepLinkFallsBackToTheBroaderScreenInsteadOfFailing() {
        val started = mutableListOf<NotificationSettingsTarget>()

        val opened = ReminderNotificationSettings.open(
            listOf(Channel, AppNotifications, AppDetails)
        ) { target ->
            started += target
            target == AppDetails
        }

        assertEquals(AppDetails, opened)
        assertEquals(listOf(Channel, AppNotifications, AppDetails), started)
    }

    @Test
    fun nothingResolvingIsReportedRatherThanCrashingTheCaller() {
        assertNull(ReminderNotificationSettings.open(listOf(AppNotifications, AppDetails)) { false })
    }
}
