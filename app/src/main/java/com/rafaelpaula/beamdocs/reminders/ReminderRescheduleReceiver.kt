package com.rafaelpaula.beamdocs.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.documents.domain.reminders.RescheduleDocumentRemindersUseCase
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Re-derives every committed reminder after the wall clock or the time zone moved under it.
 *
 * The three actions are the ones that can change what a stored local date and time mean without the
 * app running: a reboot, a manual clock change and a zone change. Nothing here reads the reminders
 * themselves - the use case owns that, and the scheduler decides what is still reachable.
 *
 * The receiver is not exported: only the system sends these broadcasts, and nothing else has any
 * business asking BeamDocs to re-derive its schedule.
 */
@AndroidEntryPoint
class ReminderRescheduleReceiver : BroadcastReceiver() {

    @Inject
    lateinit var rescheduleReminders: RescheduleDocumentRemindersUseCase

    @Inject
    lateinit var dispatchers: CoroutineDispatchers

    override fun onReceive(context: Context, intent: Intent) {
        if (!ReminderRescheduleTrigger.isRescheduleAction(intent.action)) return
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + dispatchers.io).launch {
            try {
                rescheduleReminders()
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/** Which broadcasts are worth a reschedule. Pure, so the rule is testable without a device. */
object ReminderRescheduleTrigger {
    private val RESCHEDULE_ACTIONS = setOf(
        Intent.ACTION_BOOT_COMPLETED,
        Intent.ACTION_TIME_CHANGED,
        Intent.ACTION_TIMEZONE_CHANGED
    )

    fun isRescheduleAction(action: String?): Boolean = action in RESCHEDULE_ACTIONS
}
