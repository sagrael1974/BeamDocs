package com.rafaelpaula.beamdocs.documents.ui.contract

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderSchedulePolicy
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    private val today: LocalDate = LocalDate.parse("2026-06-14")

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
    fun `a new manual reminder without a date blocks save and offset choices`() {
        val state = state(initialReminderTimeIso = null, initialDueDate = null)

        assertFalse(state.hasDueDate)
        assertNull(state.dueDateIso)
        assertTrue(state.options.none { it.isAvailable })
        assertFalse(state.confirmSelection())
    }

    @Test
    fun `choosing a date enables scheduling choices for a new reminder`() {
        val state = state(initialReminderTimeIso = null, initialDueDate = null)

        state.onDueDatePicked(dueDate)

        assertTrue(state.hasDueDate)
        assertEquals(dueDate.toString(), state.dueDateIso)
        assertTrue(state.options.any { it.isAvailable })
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
    fun `confirming keeps a selection whose moment is still reachable`() {
        val state = state(initialReminderTimeIso = null, initialOption = DocumentReminderOption.ONE_DAY)

        assertTrue(state.confirmSelection())
        assertEquals(DocumentReminderOption.ONE_DAY, state.reminderOption)
    }

    @Test
    fun `confirming declines a selection whose moment passed while the sheet was open`() {
        // The sheet opened at 08:30 offering 09:00 today; the user saves at 09:05.
        val clock = MovableClock(now, zone)
        val state = state(
            initialReminderTimeIso = null,
            initialOption = DocumentReminderOption.ONE_DAY,
            clock = clock
        )
        assertTrue(state.availabilityOf(DocumentReminderOption.ONE_DAY))

        clock.current = LocalDateTime.parse("2026-06-14T09:05").atZone(zone).toInstant()

        assertFalse(state.confirmSelection())
        assertFalse(state.availabilityOf(DocumentReminderOption.ONE_DAY))
        assertFalse(state.reminderOption == DocumentReminderOption.ONE_DAY)
        assertTrue(state.availabilityOf(state.reminderOption))
    }

    @Test
    fun `confirming a second time accepts the fallback the first one left`() {
        val clock = MovableClock(now, zone)
        val state = state(
            initialReminderTimeIso = null,
            initialOption = DocumentReminderOption.ONE_DAY,
            clock = clock
        )
        clock.current = LocalDateTime.parse("2026-06-14T09:05").atZone(zone).toInstant()
        assertFalse(state.confirmSelection())

        assertTrue(state.confirmSelection())
    }

    @Test
    fun `today follows the refreshed clock across midnight`() {
        val clock = MovableClock(now, zone)
        val state = state(initialReminderTimeIso = null, clock = clock)
        assertEquals(LocalDate.parse("2026-06-14"), state.today)

        clock.current = LocalDateTime.parse("2026-06-15T00:10").atZone(zone).toInstant()
        state.confirmSelection()

        assertEquals(LocalDate.parse("2026-06-15"), state.today)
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

    @Test
    fun `a selection that collapsed to none comes back once a moment is reachable again`() {
        // The sheet opens on a due date of today at 08 00, half an hour ago: nothing is
        // reachable, so the selection collapses to NONE. Nobody chose that.
        val state = state(
            initialReminderTimeIso = "08:00",
            initialOption = DocumentReminderOption.NONE,
            chosenOption = null,
            initialDueDate = today
        )
        assertEquals(DocumentReminderOption.NONE, state.reminderOption)

        state.onReminderTimePicked(LocalTime.of(9, 0))

        assertEquals(DocumentReminderOption.SAME_DAY, state.reminderOption)
        assertTrue(state.availabilityOf(state.reminderOption))
    }

    @Test
    fun `a no reminder the user chose is never turned back into a reminder`() {
        val state = state(
            initialReminderTimeIso = "08:00",
            initialOption = DocumentReminderOption.NONE,
            chosenOption = DocumentReminderOption.NONE,
            initialDueDate = today
        )

        state.onReminderTimePicked(LocalTime.of(9, 0))

        assertEquals(DocumentReminderOption.NONE, state.reminderOption)
    }

    @Test
    fun `an option the user tapped is restored after it briefly became unreachable`() {
        val state = state(
            initialReminderTimeIso = "09:00",
            initialOption = DocumentReminderOption.SAME_DAY,
            chosenOption = null,
            initialDueDate = today
        )
        state.onOptionSelected(DocumentReminderOption.SAME_DAY)

        state.onReminderTimePicked(LocalTime.of(8, 0))
        assertEquals(DocumentReminderOption.NONE, state.reminderOption)

        state.onReminderTimePicked(LocalTime.of(10, 0))

        assertEquals(DocumentReminderOption.SAME_DAY, state.reminderOption)
    }

    private fun state(
        initialReminderTimeIso: String?,
        initialOption: DocumentReminderOption = DocumentReminderOption.ONE_DAY,
        chosenOption: DocumentReminderOption? = initialOption,
        initialDueDate: LocalDate? = dueDate,
        clock: Clock = Clock.fixed(now, zone)
    ): ReminderSheetState = ReminderSheetState(
        initialDueDate = initialDueDate,
        initialReminderTime = ReminderSchedulePolicy.timeForDisplay(initialReminderTimeIso),
        initialOption = initialOption,
        chosenOption = chosenOption,
        initialNow = now,
        clock = clock
    )

    /** A clock the test moves forward, standing in for a sheet the user leaves open. */
    private class MovableClock(var current: Instant, private val zone: ZoneId) : Clock() {
        override fun getZone(): ZoneId = zone
        override fun withZone(zone: ZoneId): Clock = MovableClock(current, zone)
        override fun instant(): Instant = current
    }
}
