package com.rafaelpaula.beamdocs.navigation

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import com.rafaelpaula.beamdocs.core.notifications.DocumentReminderChannel
import com.rafaelpaula.beamdocs.core.notifications.NotificationPermission
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationHost
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationPolicy
import com.rafaelpaula.beamdocs.documents.ui.contract.ReminderNotificationState
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.launch

/**
 * Builds the reminder-notification capability the two reminder sheets ask for.
 *
 * This is the shell's side of that boundary: it owns the Context, the permission launcher and
 * the settings Intents, and reports back a plain [ReminderNotificationState]. It decides
 * nothing - whether a given state blocks a save, prompts, or only changes the confirmation
 * wording is still the feature's call, made by `ReminderNotificationPolicy`.
 */
@Composable
internal fun rememberReminderNotificationHost(
    onTrustedExternalActivityStarted: () -> Unit
): ReminderNotificationHost {
    val context = LocalContext.current
    val repository = remember(context) { context.settingsRepository() }
    val scope = rememberCoroutineScope()
    // Null until the flag has been read: the availability answer is genuinely unknown then,
    // and reporting "never asked" would show the prompt to someone who already declined it.
    val prompted by produceState<Boolean?>(initialValue = null, repository) {
        repository.reminderPermissionPromptedFlow.collect { value = it }
    }
    // The host is remembered across recompositions, so the flag has to be read through an
    // updated state - the value captured when it was built is stale by the first save.
    val currentPrompted = rememberUpdatedState(prompted)
    // The launcher is created once; the continuation to run with its result is held in a slot
    // the request fills in just before launching.
    val pendingResult = remember { mutableStateOf<(() -> Unit)?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        val onResult = pendingResult.value
        pendingResult.value = null
        onResult?.invoke()
    }

    return remember(context, permissionLauncher, repository, onTrustedExternalActivityStarted) {
        ReminderNotificationHost(
            state = { reminderNotificationState(context, currentPrompted.value) },
            requestPermission = { onResult ->
                scope.launch {
                    // Persisted before the prompt, as the platform gives no callback for a
                    // dialog the user swipes away: without this, "never asked" would survive a
                    // dismissal and the same prompt would reappear on every save forever.
                    repository.markReminderPermissionPrompted()
                    pendingResult.value = onResult
                    permissionLauncher.launch(POST_NOTIFICATIONS_PERMISSION)
                }
            },
            openSettings = { state ->
                onTrustedExternalActivityStarted()
                context.openReminderNotificationSettings(state)
            }
        )
    }
}

private const val POST_NOTIFICATIONS_PERMISSION = "android.permission.POST_NOTIFICATIONS"

/**
 * The platform readings. The rule that combines them is [ReminderNotificationPolicy.resolveState],
 * which is pure and unit tested; this only looks things up.
 */
private fun reminderNotificationState(
    context: Context,
    prompted: Boolean?
): ReminderNotificationState = ReminderNotificationPolicy.resolveState(
    prompted = prompted,
    canPostNotifications = NotificationPermission.canPost(context),
    appNotificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled(),
    channelEnabled = DocumentReminderChannel.isEnabled(context)
)

/**
 * Only [ReminderNotificationState.ChannelOff] has a switch below the app level, so only it is
 * worth deep-linking into the channel screen; every other state is fixed one level up.
 */
private fun Context.openReminderNotificationSettings(state: ReminderNotificationState) {
    val intents = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (state == ReminderNotificationState.ChannelOff) {
                add(
                    Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                        .putExtra(Settings.EXTRA_CHANNEL_ID, DocumentReminderChannel.ID)
                )
            }
            add(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            )
        }
        add(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.fromParts("package", packageName, null))
        )
    }
    // Deep links into notification settings are not guaranteed to resolve on every OEM build,
    // so each candidate falls back to the broader screen rather than crashing the caller.
    intents.firstOrNull { intent ->
        try {
            startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}

private fun Context.settingsRepository(): SettingsRepository =
    EntryPointAccessors
        .fromApplication(this, ReminderNotificationEntryPoint::class.java)
        .settingsRepository()

@EntryPoint
@InstallIn(SingletonComponent::class)
private interface ReminderNotificationEntryPoint {
    fun settingsRepository(): SettingsRepository
}
