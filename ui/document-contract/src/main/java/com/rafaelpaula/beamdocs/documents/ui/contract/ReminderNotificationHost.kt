package com.rafaelpaula.beamdocs.documents.ui.contract

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption

/**
 * What the shell knows about BeamDocs' ability to actually post a due-date notification.
 *
 * The feature modules used to ask a single question - is `POST_NOTIFICATIONS` granted - and
 * called every other answer "notifications are off". That was wrong in both directions: on
 * API 33+ nobody had ever been asked for the grant, and a user who turned the app or the
 * `document_reminders` channel off got a message that blamed the wrong switch.
 */
enum class ReminderNotificationState {
    /** The persisted "we already asked" flag has not been read yet. */
    Checking,

    /** BeamDocs may post the notification. */
    Available,

    /** API 33+ and the runtime prompt has never been shown. */
    PermissionNotRequested,

    /** The runtime prompt was shown and the grant is not held. */
    PermissionDenied,

    /** Notifications are off for the whole app. */
    AppNotificationsOff,

    /** The app may notify, but the due-date channel itself is off. */
    ChannelOff
}

/**
 * The platform side of reminder notifications, owned by `:app`.
 *
 * Feature modules never touch a `Context`, a permission launcher or a settings `Intent`; they
 * ask [state] at save time, hand [requestPermission] a continuation and let [openSettings]
 * decide which system screen matches the reported state.
 */
class ReminderNotificationHost(
    val state: () -> ReminderNotificationState,
    val requestPermission: (onResult: () -> Unit) -> Unit,
    val openSettings: (ReminderNotificationState) -> Unit
)

/** What the save flow has to do before - or instead of - writing the reminder. */
sealed interface ReminderSaveStep {
    /** The availability answer is not in yet; the save must wait rather than guess. */
    data object Blocked : ReminderSaveStep

    /** Show the runtime prompt first, then save regardless of the answer. */
    data object RequestPermission : ReminderSaveStep

    /**
     * Write the reminder. [notification] is the state the confirmation should report, or
     * `null` when no notification was requested at all.
     */
    data class Save(val notification: ReminderNotificationState?) : ReminderSaveStep
}

/**
 * The one place that turns an availability answer into a save decision. Both reminder sheets -
 * document detail and post-scan review - run this, so the two flows cannot drift apart.
 */
object ReminderNotificationPolicy {

    /**
     * Turns the four platform readings into one answer. It lives here, free of Android lookups,
     * so "permission denied", "app notifications off" and "channel off" can be told apart in a
     * unit test instead of only on a device.
     *
     * The runtime grant is asked about first: on API 33+ a denied grant also reports the app as
     * having notifications disabled, and the grant is the actionable half of that answer.
     * [prompted] is null while the persisted flag is still being read.
     */
    fun resolveState(
        prompted: Boolean?,
        canPostNotifications: Boolean,
        appNotificationsEnabled: Boolean,
        channelEnabled: Boolean
    ): ReminderNotificationState = when {
        prompted == null -> ReminderNotificationState.Checking
        !canPostNotifications ->
            if (prompted) {
                ReminderNotificationState.PermissionDenied
            } else {
                ReminderNotificationState.PermissionNotRequested
            }
        !appNotificationsEnabled -> ReminderNotificationState.AppNotificationsOff
        !channelEnabled -> ReminderNotificationState.ChannelOff
        else -> ReminderNotificationState.Available
    }

    fun nextStep(
        reminderOption: DocumentReminderOption,
        state: ReminderNotificationState
    ): ReminderSaveStep = when {
        // A due date without a reminder never notifies, so availability is irrelevant -
        // and must not block the save.
        reminderOption == DocumentReminderOption.NONE -> ReminderSaveStep.Save(notification = null)
        state == ReminderNotificationState.Checking -> ReminderSaveStep.Blocked
        state == ReminderNotificationState.PermissionNotRequested -> ReminderSaveStep.RequestPermission
        else -> ReminderSaveStep.Save(notification = state)
    }
}

/**
 * Runs the save decision for one reminder sheet. Both sheets call this rather than reading
 * [ReminderNotificationPolicy] themselves, so the prompt-then-save order cannot drift apart:
 * [save] is invoked exactly once on every path that reaches a write, and never on a blocked one.
 */
fun ReminderNotificationHost.onSaveRequested(
    reminderOption: DocumentReminderOption,
    save: (ReminderNotificationState?) -> Unit
) {
    when (val step = ReminderNotificationPolicy.nextStep(reminderOption, state())) {
        // The availability answer is still loading. The sheet stays open and the next tap,
        // milliseconds later, gets a real answer - better than saving on a guess.
        ReminderSaveStep.Blocked -> Unit
        // The answer is asked for again after the prompt: it is the whole point of showing it.
        ReminderSaveStep.RequestPermission -> requestPermission { save(state()) }
        is ReminderSaveStep.Save -> save(step.notification)
    }
}

/**
 * The confirmation message. Every non-available answer names the switch that is actually off,
 * because the snackbar's Settings action leads to that exact screen.
 */
@StringRes
fun ReminderNotificationState?.reminderSavedMessageRes(): Int = when (this) {
    null,
    ReminderNotificationState.Available -> R.string.reminder_saved
    ReminderNotificationState.PermissionDenied -> R.string.reminder_saved_permission_denied
    ReminderNotificationState.AppNotificationsOff -> R.string.reminder_saved_notifications_off
    ReminderNotificationState.ChannelOff -> R.string.reminder_saved_channel_off
    // Neither reaches a saved reminder: Checking blocks the save and PermissionNotRequested is
    // turned into a prompt first. If one ever did, the app-level wording is the safe answer.
    ReminderNotificationState.Checking,
    ReminderNotificationState.PermissionNotRequested -> R.string.reminder_saved_notifications_off
}

/** True when the confirmation should offer the action that opens the matching system screen. */
fun ReminderNotificationState?.offersNotificationSettings(): Boolean =
    this != null && this != ReminderNotificationState.Available

/**
 * The reminder confirmation, shown the same way by both sheets. When BeamDocs cannot notify,
 * the message names the switch that is off and the action opens exactly that screen - the
 * app-level one, or the channel screen when the channel is the only thing turned off.
 */
suspend fun showReminderSavedSnackbar(
    context: Context,
    snackbarHostState: SnackbarHostState,
    notification: ReminderNotificationState?,
    host: ReminderNotificationHost
) {
    val offersSettings = notification.offersNotificationSettings()
    val result = snackbarHostState.showSnackbar(
        message = context.getString(notification.reminderSavedMessageRes()),
        actionLabel = context.getString(R.string.settings).takeIf { offersSettings },
        // Explicit, because Material3 turns an action label into SnackbarDuration.Indefinite:
        // without this the confirmation hangs on screen until the action is tapped. The
        // reminder is already saved - the settings detour is an offer, not a decision the
        // user has to make now, so it gets the long read and then goes away by itself.
        // The plain "saved" has nothing to read or decide and no reason to sit over the
        // sheet for ten seconds; it takes the short one.
        duration = if (offersSettings) SnackbarDuration.Long else SnackbarDuration.Short
    )
    if (result == SnackbarResult.ActionPerformed && notification != null) {
        host.openSettings(notification)
    }
}
