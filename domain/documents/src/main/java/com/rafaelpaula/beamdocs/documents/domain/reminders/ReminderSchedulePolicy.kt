package com.rafaelpaula.beamdocs.documents.domain.reminders

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/** One reminder option together with whether its moment is still reachable. */
data class ReminderOptionAvailability(
    val option: DocumentReminderOption,
    val isAvailable: Boolean
)

/**
 * The single place that decides when a reminder fires, which offset options a
 * user may still pick and which option is preselected.
 *
 * The policy is pure: callers pass the local due date, the local reminder time,
 * `now` and the zone. A missing schedule is a real result - it means the app
 * must not enqueue any work and must cancel work that already exists.
 */
object ReminderSchedulePolicy {

    /** Local time used when a reminder carries no explicit time. */
    val DEFAULT_TIME: LocalTime = LocalTime.of(9, 0)

    /** Preselected option whenever its moment is still reachable. */
    val PREFERRED_OPTION: DocumentReminderOption = DocumentReminderOption.ONE_DAY

    /**
     * The instant the reminder should fire, or `null` when there is nothing to
     * schedule: no offset, an unparsable due date or time, or a moment that is
     * not strictly after [now].
     */
    fun scheduleAt(
        dueDate: String?,
        option: DocumentReminderOption,
        reminderTime: String? = null,
        now: Instant,
        zone: ZoneId
    ): Instant? {
        val offsetDays = option.offsetDays ?: return null
        val date = dueDate.parseDateOrNull() ?: return null
        val time = reminderTime.parseTimeOrNull() ?: return null
        val localMoment = date.minusDays(offsetDays.toLong()).atTime(time)
        val instant = localMoment.resolveInstant(zone)
        return instant.takeIf { it.isAfter(now) }
    }

    /**
     * Every option in declaration order. `NONE` is always available; an offset
     * stays visible even once its moment has passed, so the UI can explain why
     * it is disabled instead of silently dropping it.
     */
    fun availability(
        dueDate: String?,
        reminderTime: String? = null,
        now: Instant,
        zone: ZoneId
    ): List<ReminderOptionAvailability> = DocumentReminderOption.entries.map { option ->
        ReminderOptionAvailability(
            option = option,
            isAvailable = option == DocumentReminderOption.NONE ||
                scheduleAt(dueDate, option, reminderTime, now, zone) != null
        )
    }

    /**
     * [PREFERRED_OPTION] when it is reachable, otherwise the longest reachable
     * offset, otherwise `NONE`.
     */
    fun defaultOption(
        dueDate: String?,
        reminderTime: String? = null,
        now: Instant,
        zone: ZoneId
    ): DocumentReminderOption {
        val reachable = availability(dueDate, reminderTime, now, zone)
            .filter { it.isAvailable && it.option != DocumentReminderOption.NONE }
            .map { it.option }
        return when {
            PREFERRED_OPTION in reachable -> PREFERRED_OPTION
            else -> reachable.maxByOrNull { it.offsetDays ?: -1 } ?: DocumentReminderOption.NONE
        }
    }

    /**
     * Keeps [current] when it is still selectable, otherwise falls back to
     * [defaultOption]. Used when a sheet opens and after the due date changes.
     */
    fun resolveSelection(
        current: DocumentReminderOption?,
        dueDate: String?,
        reminderTime: String? = null,
        now: Instant,
        zone: ZoneId
    ): DocumentReminderOption {
        val available = availability(dueDate, reminderTime, now, zone)
            .filter { it.isAvailable }
            .map { it.option }
        return current?.takeIf { it in available }
            ?: defaultOption(dueDate, reminderTime, now, zone)
    }

    /**
     * The local time a sheet shows for [reminderTime]. An absent value is the
     * default 09:00; an unusable one falls back to it too, so a corrupt row is
     * still editable instead of showing nothing.
     */
    fun timeForDisplay(reminderTime: String?): LocalTime =
        reminderTime.parseTimeOrNull() ?: DEFAULT_TIME

    /**
     * The value an archive stores for [reminderTime]: `null` whenever the reminder fires at the
     * default 09:00, and `null` again for anything unusable. Both directions go through here, so a
     * restored archive means exactly what the archived reminder meant - an absent field is 09:00.
     */
    fun timeForArchive(reminderTime: String?): String? =
        reminderTime.parseTimeOrNull()
            ?.takeIf { it != DEFAULT_TIME }
            ?.format(DateTimeFormatter.ofPattern("HH:mm"))

    private fun String?.parseDateOrNull(): LocalDate? =
        this?.takeIf { it.isNotBlank() }?.let {
            try {
                LocalDate.parse(it)
            } catch (_: DateTimeParseException) {
                null
            }
        }

    private fun String?.parseTimeOrNull(): LocalTime? {
        if (this == null) return DEFAULT_TIME
        if (isBlank()) return null
        return try {
            LocalTime.parse(this)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    /**
     * DST rules: a local time inside a spring-forward gap resolves to the first
     * valid instant after the gap, and a local time inside an autumn overlap
     * resolves to the earlier offset.
     */
    private fun LocalDateTime.resolveInstant(zone: ZoneId): Instant {
        val transition = zone.rules.getTransition(this)
        return when {
            transition == null -> atZone(zone).toInstant()
            transition.isGap -> transition.instant
            else -> atZone(zone).withEarlierOffsetAtOverlap().toInstant()
        }
    }
}
