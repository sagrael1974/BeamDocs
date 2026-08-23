package com.rafaelpaula.beamdocs.core.notifications

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/** A system screen that can turn due-date notifications back on. */
enum class NotificationSettingsTarget {
    /** The `document_reminders` channel screen. Only exists from API 26 on. */
    Channel,

    /** The app-level notification screen, one level above the channel. Only from API 26 on. */
    AppNotifications,

    /** App details. The last resort: it exists on every build and always resolves. */
    AppDetails
}

/**
 * Opens the system screen behind a "notifications are off" action.
 *
 * Which screen is right is a rule, not a lookup - which switch is off decides how deep the
 * deep link may go, and deep links into notification settings are not guaranteed to resolve
 * on every OEM build, so each candidate has to fall back to the broader screen rather than
 * crash the caller. Both halves live here, free of the `:app` shell, so the order and the
 * fallback can be pinned in a unit test instead of only on a device.
 */
object ReminderNotificationSettings {

    /**
     * Starts the first candidate screen that resolves and returns it, or null when none did.
     * [deepLinkToChannel] is only true when the channel is the sole switch that is off; every
     * other answer is fixed one level up, so linking into the channel screen would strand the
     * user on a screen whose switch is already on.
     */
    fun open(context: Context, deepLinkToChannel: Boolean): NotificationSettingsTarget? =
        open(targets(Build.VERSION.SDK_INT, deepLinkToChannel)) { target ->
            context.start(target)
        }

    /** The candidate order. Pure, so the API gating and the channel rule are unit testable. */
    internal fun targets(sdkInt: Int, deepLinkToChannel: Boolean): List<NotificationSettingsTarget> =
        buildList {
            if (sdkInt >= Build.VERSION_CODES.O) {
                if (deepLinkToChannel) add(NotificationSettingsTarget.Channel)
                add(NotificationSettingsTarget.AppNotifications)
            }
            add(NotificationSettingsTarget.AppDetails)
        }

    /** The fallback walk. [start] reports whether that screen actually resolved. */
    internal fun open(
        targets: List<NotificationSettingsTarget>,
        start: (NotificationSettingsTarget) -> Boolean
    ): NotificationSettingsTarget? = targets.firstOrNull(start)

    private fun Context.start(target: NotificationSettingsTarget): Boolean = try {
        startActivity(intentFor(target))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }

    private fun Context.intentFor(target: NotificationSettingsTarget): Intent = when (target) {
        NotificationSettingsTarget.Channel ->
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                .putExtra(Settings.EXTRA_CHANNEL_ID, DocumentReminderChannel.ID)

        NotificationSettingsTarget.AppNotifications ->
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)

        NotificationSettingsTarget.AppDetails ->
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.fromParts("package", packageName, null))
    }
}
