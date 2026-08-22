package com.rafaelpaula.beamdocs.documents.ui.contract

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderSchedulePolicy
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The editing rules both reminder sheets share. Every case fixes `now` at 2026-06-14 08:30 in
 * Warsaw and a due date of 2026-06-15, so the one-day-before moment is 2026-06-14 at the chosen
 * time - reachable at 09:00, already gone at 08:00.
 */
class ReminderSheetStateTest {

    private val zone: ZoneId = ZoneId.of("Europe/Warsaw")
    private val now: Instant = LocalDateTime.parse("2026-06-14T08:30").atZone(zone).toInstant()
    private val dueDate: LocalDate = LocalDate.parse("2026-06-15")

    @Test
    fun `an absent time starts at the default 09 00`() {
        val state = state(initialReminderTimeIso = null)

        assertEquals(LocalTime.of(9, 0), state.reminderTime)
        assertEquals("09:00", state.reminderTimeIso)
    }

    @Test
    fun `a stored time is restored for editing`() {
        val state = state(initialReminderTimeIso = "18:45")

        assertEquals(LocalTime.of(18, 45), state.reminderTime)
        assertEquals("18:45", state.reminderTimeIso)
    }

    @Test
    fun `an unusable stored time falls back to the default instead of blocking the sheet`() {
        val state = state(initialReminderTimeIso = "not-a-time")

        assertEquals(LocalTime.of(9, 0), state.reminderTime)
    }

    @Test
    fun `moving the time earlier than now makes the one day option unreachable`() {
        val state = state(initialReminderTimeIso = null, initialOption = DocumentReminderOption.ONE_DAY)
        assertTrue(state.availabilityOf(DocumentReminderOption.ONE_DAY))

        state.onReminderTimePicked(LocalTime.of(8, 0))

        assertFalse(state.availabilityOf(DocumentReminderOption.ONE_DAY))
    }

    @Test
    fun `an option that becomes unreachable cannot stay selected`() {
        val state = state(initialReminderTimeIso = null, initialOption = DocumentReminderOption.ONE_DAY)
        assertEquals(DocumentReminderOption.ONE_DAY, state.reminderOption)

        state.onReminderTimePicked(LocalTime.of(8, 0))

        assertFalse(state.reminderOption == DocumentReminderOption.ONE_DAY)
        assertTrue(state.availabilityOf(state.reminderOption))
    }

    @Test
    fun `a later due date brings the one day option back`() {
        val state = state(initialReminderTimeIso = "08:00", initialOption = DocumentReminderOption.ONE_DAY)
        assertFalse(state.availabilityOf(DocumentReminderOption.ONE_DAY))

        state.onDueDatePicked(LocalDate.parse("2026-06-20"))

        assertTrue(state.availabilityOf(DocumentReminderOption.ONE_DAY))
    }

    @Test
    fun `today is derived from now in the sheet's zone`() {
        // 08:30 Warsaw on 2026-06-14; the picker must not offer an earlier day.
        assertEquals(LocalDate.parse("2026-06-14"), state(initialReminderTimeIso = null).today)
    }

    @Test
    fun `picking a value closes the picker that produced it`() {
        val state = state(initialReminderTimeIso = null)
        state.showDatePicker = true
        state.showTimePicker = true

        state.onDueDatePicked(LocalDate.parse("2026-06-20"))
        assertFalse(state.showDatePicker)
        assertTrue(state.showTimePicker)

        state.onReminderTimePicked(LocalTime.of(10, 0))
        assertFalse(state.showTimePicker)
    }

    private fun ReminderSheetState.availabilityOf(option: DocumentReminderOption): Boolean =
        options.first { it.option == option }.isAvailable

    private fun state(
        initialReminderTimeIso: String?,
        initialOption: DocumentReminderOption = DocumentReminderOption.ONE_DAY,
        initialDueDate: LocalDate = dueDate
    ): ReminderSheetState = ReminderSheetState(
        initialDueDate = initialDueDate,
        initialReminderTime = ReminderSchedulePolicy.timeForDisplay(initialReminderTimeIso),
        initialOption = initialOption,
        now = now,
        zone = zone
    )
}
