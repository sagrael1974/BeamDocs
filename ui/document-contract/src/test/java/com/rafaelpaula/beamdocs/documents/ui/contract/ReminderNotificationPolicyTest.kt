package com.rafaelpaula.beamdocs.documents.ui.contract

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderNotificationPolicyTest {

    @Test
    fun `state is checking while the prompted flag is unread`() {
        assertEquals(
            ReminderNotificationState.Checking,
            resolve(prompted = null, canPost = true)
        )
    }

    @Test
    fun `a missing grant that was never asked for is not a denial`() {
        assertEquals(
            ReminderNotificationState.PermissionNotRequested,
            resolve(prompted = false, canPost = false)
        )
    }

    @Test
    fun `a missing grant after the prompt is a denial`() {
        assertEquals(
            ReminderNotificationState.PermissionDenied,
            resolve(prompted = true, canPost = false)
        )
    }

    /**
     * On API 33+ a denied grant also makes the app read as notifications-off. The grant is the
     * switch the user can act on, so it has to win.
     */
    @Test
    fun `denied grant outranks the app level switch`() {
        assertEquals(
            ReminderNotificationState.PermissionDenied,
            resolve(prompted = true, canPost = false, appEnabled = false)
        )
    }

    @Test
    fun `app level switch is reported before the channel`() {
        assertEquals(
            ReminderNotificationState.AppNotificationsOff,
            resolve(prompted = true, canPost = true, appEnabled = false, channelEnabled = false)
        )
    }

    @Test
    fun `a granted app with only the channel off reports the channel`() {
        assertEquals(
            ReminderNotificationState.ChannelOff,
            resolve(prompted = true, canPost = true, channelEnabled = false)
        )
    }

    @Test
    fun `everything on is available`() {
        assertEquals(ReminderNotificationState.Available, resolve(prompted = true, canPost = true))
    }

    @Test
    fun `a due date without a reminder saves whatever the availability answer is`() {
        ReminderNotificationState.entries.forEach { state ->
            val step = ReminderNotificationPolicy.nextStep(DocumentReminderOption.NONE, state)
            assertEquals(ReminderSaveStep.Save(notification = null), step)
        }
    }

    @Test
    fun `checking blocks a save that asked for a reminder`() {
        assertEquals(
            ReminderSaveStep.Blocked,
            ReminderNotificationPolicy.nextStep(
                DocumentReminderOption.ONE_DAY,
                ReminderNotificationState.Checking
            )
        )
    }

    @Test
    fun `a never asked permission prompts instead of saving straight away`() {
        assertEquals(
            ReminderSaveStep.RequestPermission,
            ReminderNotificationPolicy.nextStep(
                DocumentReminderOption.ONE_DAY,
                ReminderNotificationState.PermissionNotRequested
            )
        )
    }

    @Test
    fun `every other answer saves and carries its reason`() {
        listOf(
            ReminderNotificationState.Available,
            ReminderNotificationState.PermissionDenied,
            ReminderNotificationState.AppNotificationsOff,
            ReminderNotificationState.ChannelOff
        ).forEach { state ->
            assertEquals(
                ReminderSaveStep.Save(notification = state),
                ReminderNotificationPolicy.nextStep(DocumentReminderOption.ONE_DAY, state)
            )
        }
    }

    @Test
    fun `the three blocked answers each get their own message`() {
        val messages = listOf(
            ReminderNotificationState.PermissionDenied,
            ReminderNotificationState.AppNotificationsOff,
            ReminderNotificationState.ChannelOff
        ).map { state -> state.reminderSavedMessageRes() }
        assertEquals(messages.size, messages.toSet().size)
        assertFalse(messages.contains(null.reminderSavedMessageRes()))
    }

    @Test
    fun `only a blocked answer offers the settings action`() {
        assertFalse(null.offersNotificationSettings())
        assertFalse(ReminderNotificationState.Available.offersNotificationSettings())
        assertTrue(ReminderNotificationState.PermissionDenied.offersNotificationSettings())
        assertTrue(ReminderNotificationState.AppNotificationsOff.offersNotificationSettings())
        assertTrue(ReminderNotificationState.ChannelOff.offersNotificationSettings())
    }

    @Test
    fun `the save runs after the prompt with the answer the prompt produced`() {
        var answer = ReminderNotificationState.PermissionNotRequested
        val saved = mutableListOf<ReminderNotificationState?>()
        val host = ReminderNotificationHost(
            state = { answer },
            requestPermission = { onResult ->
                answer = ReminderNotificationState.Available
                onResult()
            },
            openSettings = { failWith("settings must not open from a save") }
        )

        host.onSaveRequested(DocumentReminderOption.ONE_DAY) { saved += it }

        assertEquals(listOf(ReminderNotificationState.Available), saved)
    }

    @Test
    fun `a denied prompt still saves, and says so`() {
        val saved = mutableListOf<ReminderNotificationState?>()
        var asked = false
        val host = ReminderNotificationHost(
            state = {
                if (asked) {
                    ReminderNotificationState.PermissionDenied
                } else {
                    ReminderNotificationState.PermissionNotRequested
                }
            },
            requestPermission = { onResult ->
                asked = true
                onResult()
            },
            openSettings = { failWith("settings must not open from a save") }
        )

        host.onSaveRequested(DocumentReminderOption.ONE_DAY) { saved += it }

        assertEquals(listOf(ReminderNotificationState.PermissionDenied), saved)
    }

    @Test
    fun `a blocked host never writes and never prompts`() {
        var prompts = 0
        val saved = mutableListOf<ReminderNotificationState?>()
        val host = ReminderNotificationHost(
            state = { ReminderNotificationState.Checking },
            requestPermission = { prompts++ },
            openSettings = { failWith("settings must not open from a save") }
        )

        host.onSaveRequested(DocumentReminderOption.ONE_DAY) { saved += it }

        assertEquals(0, prompts)
        assertTrue(saved.isEmpty())
    }

    @Test
    fun `a due date without a reminder never prompts`() {
        var prompts = 0
        val saved = mutableListOf<ReminderNotificationState?>()
        val host = ReminderNotificationHost(
            state = { ReminderNotificationState.PermissionNotRequested },
            requestPermission = { prompts++ },
            openSettings = { failWith("settings must not open from a save") }
        )

        host.onSaveRequested(DocumentReminderOption.NONE) { saved += it }

        assertEquals(0, prompts)
        assertEquals(1, saved.size)
        assertNull(saved.single())
    }

    private fun resolve(
        prompted: Boolean?,
        canPost: Boolean,
        appEnabled: Boolean = true,
        channelEnabled: Boolean = true
    ): ReminderNotificationState = ReminderNotificationPolicy.resolveState(
        prompted = prompted,
        canPostNotifications = canPost,
        appNotificationsEnabled = appEnabled,
        channelEnabled = channelEnabled
    )

    private fun failWith(message: String): Nothing = throw AssertionError(message)
}
