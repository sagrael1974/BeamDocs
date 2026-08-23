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
    fun isEnabled(context: Context): Boolean = isEnabled(
        sdkInt = Build.VERSION.SDK_INT,
        channelImportance = { context.notificationManager()?.getNotificationChannel(ID)?.importance }
    )

    /**
     * The decision itself, free of Android lookups so it can be unit tested.
     * [channelImportance] is only asked from API 26 on, where channels exist at all, and
     * returns null for a channel that has not been created yet.
     */
    internal fun isEnabled(sdkInt: Int, channelImportance: () -> Int?): Boolean {
        if (sdkInt < Build.VERSION_CODES.O) return true
        val importance = channelImportance() ?: return true
        return importance != NotificationManager.IMPORTANCE_NONE
    }

    /** Null below API 26, where notification channels do not exist. */
    private fun Context.notificationManager(): NotificationManager? =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            null
        } else {
            getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        }
}
