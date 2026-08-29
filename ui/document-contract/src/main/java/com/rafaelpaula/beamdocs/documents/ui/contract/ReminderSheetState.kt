package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderOptionAvailability
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderSchedulePolicy
import java.time.Clock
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
 * The clock is read when the sheet opens and again in [confirmSelection], so a sheet left open past
 * the moment it was offering does not save a promise the scheduler immediately cancels.
 */
@Stable
class ReminderSheetState internal constructor(
    initialDueDate: LocalDate?,
    initialReminderTime: LocalTime,
    initialOption: DocumentReminderOption,
    chosenOption: DocumentReminderOption?,
    initialNow: Instant,
    private val clock: Clock
) {
    private val zone: ZoneId = clock.zone

    private var now: Instant by mutableStateOf(initialNow)

    /** The local date [now] falls on. The earliest date a due-date picker may offer. */
    val today: LocalDate get() = now.atZone(zone).toLocalDate()

    var dueDate: LocalDate? by mutableStateOf(initialDueDate)
        private set
    var reminderTime: LocalTime by mutableStateOf(initialReminderTime)
        private set
    var reminderOption: DocumentReminderOption by mutableStateOf(initialOption)
        private set

    /**
     * The offset the user actually settled on: the stored one the sheet opened with, or the last
     * row they tapped. Null when neither exists - a brand new reminder nobody has answered for.
     *
     * It exists to tell two identical-looking selections apart. `NONE` is both a real answer and
     * the value [ReminderSchedulePolicy.defaultOption] collapses to when no moment is reachable,
     * and because `NONE` is always among the available options it would otherwise survive every
     * later edit: picking a due date of today at 12:32 collapses the sheet to `NONE`, and moving
     * the notification time to 12:35 - which makes the same-day moment reachable again - would
     * leave the collapsed `NONE` in place. The user then saves a due date with no reminder after
     * explicitly setting a notification time.
     */
    private var chosenOption: DocumentReminderOption? = chosenOption
    var showDatePicker: Boolean by mutableStateOf(false)
    var showTimePicker: Boolean by mutableStateOf(false)

    val dueDateIso: String? get() = dueDate?.toReminderIsoDate()

    val hasDueDate: Boolean get() = dueDate != null

    val reminderTimeIso: String get() = reminderTime.toReminderIsoTime()

    val options: List<ReminderOptionAvailability> by derivedStateOf {
        if (dueDate == null) {
            DocumentReminderOption.entries.map { option ->
                ReminderOptionAvailability(option = option, isAvailable = false)
            }
        } else {
            ReminderSchedulePolicy.availability(
                dueDate = dueDateIso,
                reminderTime = reminderTimeIso,
                now = now,
                zone = zone
            )
        }
    }

    /** A row the user tapped. Their answer, including an explicit "no reminder". */
    fun onOptionSelected(option: DocumentReminderOption) {
        if (!hasDueDate) return
        chosenOption = option
        reminderOption = option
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

    /**
     * Re-reads the clock, re-resolves the selection against it and reports whether the option the
     * user is looking at survived.
     *
     * A sheet can outlive the moment it was offering: the option was reachable when the sheet
     * opened and is not any more by the time Save is tapped. Saving it anyway would store a
     * reminder the scheduler cancels on the spot, after the UI has already promised it. Refreshing
     * here turns that into something the user can see - the option renders as passed and the
     * selection falls back - and the caller declines the save so the choice is made again.
     */
    fun confirmSelection(): Boolean {
        if (!hasDueDate) return false
        val chosen = reminderOption
        now = clock.instant()
        resolveSelection()
        return reminderOption == chosen
    }

    private fun resolveSelection() {
        // A collapsed NONE is re-resolved from the user's own answer, so an edit that makes a
        // moment reachable again restores what they picked. A NONE they chose themselves is
        // their answer and is carried through untouched.
        val current = if (reminderOption == DocumentReminderOption.NONE &&
            chosenOption != DocumentReminderOption.NONE
        ) {
            chosenOption
        } else {
            reminderOption
        }
        reminderOption = ReminderSchedulePolicy.resolveSelection(
            current = current,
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
 *
 * **No sheet reads the platform clock itself.** The sheets used to call `Instant.now()` and
 * `ZoneId.systemDefault()`, which put a non-deterministic platform read in two screen composables.
 * Both reads - opening the sheet and confirming it - now go through the injectable [clock], so a
 * caller that needs a fixed clock - a test, a preview - passes one instead of working around the
 * system default.
 *
 * [initialDueDate] may be null for a new manual reminder. Existing reminders and strong OCR
 * candidates reopen with their saved or proposed calendar day.
 */
@Composable
fun rememberReminderSheetState(
    initialReminderTimeIso: String?,
    initialOption: DocumentReminderOption?,
    clock: Clock = SystemDefaultZoneClock,
    initialDueDate: (today: LocalDate) -> LocalDate?
): ReminderSheetState {
    val now: Instant = remember(clock) { clock.instant() }
    val today: LocalDate = remember(now, clock) { now.atZone(clock.zone).toLocalDate() }
    val startDueDate = initialDueDate(today)
    return remember(startDueDate, initialReminderTimeIso, initialOption, now) {
        val reminderTime = ReminderSchedulePolicy.timeForDisplay(initialReminderTimeIso)
        ReminderSheetState(
            initialDueDate = startDueDate,
            initialReminderTime = reminderTime,
            initialOption = ReminderSchedulePolicy.resolveSelection(
                current = initialOption,
                dueDate = startDueDate?.toReminderIsoDate(),
                reminderTime = reminderTime.toReminderIsoTime(),
                now = now,
                zone = clock.zone
            ),
            chosenOption = initialOption,
            initialNow = now,
            clock = clock
        )
    }
}

/** Both pickers a reminder sheet can open; neither is composed while it is closed. */
@Composable
fun ReminderSheetPickers(state: ReminderSheetState) {
    if (state.showDatePicker) {
        ReminderDatePickerDialog(
            selectedDate = state.dueDate,
            minDate = state.today,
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
