package com.rafaelpaula.beamdocs.core.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build

/**
 * The due-date notification channel. The id used to be a private constant inside the reminder
 * worker, which meant the channel only came into existence when the first reminder fired - so
 * the app could not tell the user their due-date notifications were switched off until after
 * the first one had already been silently dropped.
 *
 * The channel name is passed in rather than resolved here: this module owns the channel, not
 * the string catalogue.
 */
object DocumentReminderChannel {

    const val ID = "document_reminders"

    /** Creates the channel if the platform has channels and it does not exist yet. */
    fun ensure(context: Context, channelName: String) {
        val manager = context.notificationManager() ?: return
        if (manager.getNotificationChannel(ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(ID, channelName, NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    /**
     * True when the channel itself would let a notification through. A channel that does not
     * exist yet counts as enabled - it is created at its default importance on first use.
     */
    fun isEnabled(context: Context): Boolean {
        val manager = context.notificationManager() ?: return true
        val channel = manager.getNotificationChannel(ID) ?: return true
        return channel.importance != NotificationManager.IMPORTANCE_NONE
    }

    /** Null below API 26, where notification channels do not exist. */
    private fun Context.notificationManager(): NotificationManager? =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            null
        } else {
            getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        }
}
