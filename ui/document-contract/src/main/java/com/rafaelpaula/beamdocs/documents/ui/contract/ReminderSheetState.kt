package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderOptionAvailability
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderSchedulePolicy
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * What the two reminder sheets edit: a due date, a local notification time and the offset option.
 *
 * Detail and Post-scan render different chrome around it - Post-scan edits a title, Detail deletes
 * an existing reminder - but the editing rules are the same, and they belong in one place: every
 * date or time change re-resolves the selected offset through [ReminderSchedulePolicy], so an
 * option whose moment just became unreachable cannot stay selected.
 *
 * [now] is captured once per sheet, exactly as the sheets did before this holder existed. A sheet
 * that stays open past a reminder moment therefore keeps its options - reopening re-reads the clock.
 */
@Stable
class ReminderSheetState internal constructor(
    initialDueDate: LocalDate,
    initialReminderTime: LocalTime,
    initialOption: DocumentReminderOption,
    private val now: Instant,
    private val zone: ZoneId
) {
    var dueDate: LocalDate by mutableStateOf(initialDueDate)
        private set
    var reminderTime: LocalTime by mutableStateOf(initialReminderTime)
        private set
    var reminderOption: DocumentReminderOption by mutableStateOf(initialOption)
    var showDatePicker: Boolean by mutableStateOf(false)
    var showTimePicker: Boolean by mutableStateOf(false)

    val dueDateIso: String get() = dueDate.toReminderIsoDate()

    val reminderTimeIso: String get() = reminderTime.toReminderIsoTime()

    val options: List<ReminderOptionAvailability> by derivedStateOf {
        ReminderSchedulePolicy.availability(
            dueDate = dueDateIso,
            reminderTime = reminderTimeIso,
            now = now,
            zone = zone
        )
    }

    fun onDueDatePicked(picked: LocalDate) {
        dueDate = picked
        resolveSelection()
        showDatePicker = false
    }

    fun onReminderTimePicked(picked: LocalTime) {
        reminderTime = picked
        resolveSelection()
        showTimePicker = false
    }

    private fun resolveSelection() {
        reminderOption = ReminderSchedulePolicy.resolveSelection(
            current = reminderOption,
            dueDate = dueDateIso,
            reminderTime = reminderTimeIso,
            now = now,
            zone = zone
        )
    }
}

/**
 * The holder is rebuilt whenever the reminder being edited changes, so reopening the sheet on a
 * different reminder never shows the previous one's date, time or offset.
 */
@Composable
fun rememberReminderSheetState(
    initialDueDate: LocalDate,
    initialReminderTimeIso: String?,
    initialOption: DocumentReminderOption?,
    now: Instant,
    zone: ZoneId
): ReminderSheetState = remember(initialDueDate, initialReminderTimeIso, initialOption) {
    val reminderTime = ReminderSchedulePolicy.timeForDisplay(initialReminderTimeIso)
    ReminderSheetState(
        initialDueDate = initialDueDate,
        initialReminderTime = reminderTime,
        initialOption = ReminderSchedulePolicy.resolveSelection(
            current = initialOption,
            dueDate = initialDueDate.toReminderIsoDate(),
            reminderTime = reminderTime.toReminderIsoTime(),
            now = now,
            zone = zone
        ),
        now = now,
        zone = zone
    )
}

/** Both pickers a reminder sheet can open; neither is composed while it is closed. */
@Composable
fun ReminderSheetPickers(
    state: ReminderSheetState,
    minDate: LocalDate
) {
    if (state.showDatePicker) {
        ReminderDatePickerDialog(
            selectedDate = state.dueDate,
            minDate = minDate,
            onDismiss = { state.showDatePicker = false },
            onConfirm = state::onDueDatePicked
        )
    }
    if (state.showTimePicker) {
        ReminderTimePickerDialog(
            selectedTime = state.reminderTime,
            onDismiss = { state.showTimePicker = false },
            onConfirm = state::onReminderTimePicked
        )
    }
}
