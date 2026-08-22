package com.rafaelpaula.beamdocs.documents.domain.reminders

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderSchedulePolicyTest {

    private val zone: ZoneId = ZoneId.of("Europe/Warsaw")

    @Test
    fun `future reminder resolves to nine local time on the offset day`() {
        val result = ReminderSchedulePolicy.scheduleAt(
            dueDate = "2026-06-15",
            option = DocumentReminderOption.ONE_DAY,
            now = warsaw("2026-06-10T08:00"),
            zone = zone
        )

        assertEquals(warsaw("2026-06-14T09:00"), result)
    }

    @Test
    fun `past moment has no schedule`() {
        val result = ReminderSchedulePolicy.scheduleAt(
            dueDate = "2026-06-15",
            option = DocumentReminderOption.SAME_DAY,
            now = warsaw("2026-06-15T09:01"),
            zone = zone
        )

        assertNull(result)
    }

    @Test
    fun `moment exactly now has no schedule`() {
        val result = ReminderSchedulePolicy.scheduleAt(
            dueDate = "2026-06-15",
            option = DocumentReminderOption.SAME_DAY,
            now = warsaw("2026-06-15T09:00"),
            zone = zone
        )

        assertNull(result)
    }

    @Test
    fun `none option has no schedule`() {
        val result = ReminderSchedulePolicy.scheduleAt(
            dueDate = "2026-06-15",
            option = DocumentReminderOption.NONE,
            now = warsaw("2026-06-01T09:00"),
            zone = zone
        )

        assertNull(result)
    }

    @Test
    fun `invalid due date has no schedule`() {
        val result = ReminderSchedulePolicy.scheduleAt(
            dueDate = "not-a-date",
            option = DocumentReminderOption.ONE_DAY,
            now = warsaw("2026-06-01T09:00"),
            zone = zone
        )

        assertNull(result)
    }

    @Test
    fun `invalid reminder time has no schedule`() {
        val result = ReminderSchedulePolicy.scheduleAt(
            dueDate = "2026-06-15",
            option = DocumentReminderOption.ONE_DAY,
            reminderTime = "25:99",
            now = warsaw("2026-06-01T09:00"),
            zone = zone
        )

        assertNull(result)
    }

    @Test
    fun `custom reminder time replaces the nine o clock default`() {
        val result = ReminderSchedulePolicy.scheduleAt(
            dueDate = "2026-06-15",
            option = DocumentReminderOption.SAME_DAY,
            reminderTime = "18:30",
            now = warsaw("2026-06-15T08:00"),
            zone = zone
        )

        assertEquals(warsaw("2026-06-15T18:30"), result)
    }

    @Test
    fun `spring forward gap resolves to the first valid moment after the gap`() {
        val result = ReminderSchedulePolicy.scheduleAt(
            dueDate = "2026-03-29",
            option = DocumentReminderOption.SAME_DAY,
            reminderTime = "02:30",
            now = warsaw("2026-03-20T09:00"),
            zone = zone
        )

        assertEquals(Instant.parse("2026-03-29T01:00:00Z"), result)
    }

    @Test
    fun `autumn overlap resolves to the earlier offset`() {
        val result = ReminderSchedulePolicy.scheduleAt(
            dueDate = "2026-10-25",
            option = DocumentReminderOption.SAME_DAY,
            reminderTime = "02:30",
            now = warsaw("2026-10-20T09:00"),
            zone = zone
        )

        assertEquals(Instant.parse("2026-10-25T00:30:00Z"), result)
    }

    @Test
    fun `passed offsets stay visible but unavailable and none stays available`() {
        val result = ReminderSchedulePolicy.availability(
            dueDate = "2026-06-15",
            now = warsaw("2026-06-14T10:00"),
            zone = zone
        )

        assertEquals(DocumentReminderOption.entries, result.map { it.option })
        assertTrue(result.single { it.option == DocumentReminderOption.NONE }.isAvailable)
        assertTrue(result.single { it.option == DocumentReminderOption.SAME_DAY }.isAvailable)
        assertFalse(result.single { it.option == DocumentReminderOption.ONE_DAY }.isAvailable)
        assertFalse(result.single { it.option == DocumentReminderOption.SEVEN_DAYS }.isAvailable)
    }

    @Test
    fun `default option prefers one day before when it is reachable`() {
        val result = ReminderSchedulePolicy.defaultOption(
            dueDate = "2026-06-15",
            now = warsaw("2026-06-01T09:00"),
            zone = zone
        )

        assertEquals(DocumentReminderOption.ONE_DAY, result)
    }

    @Test
    fun `default option falls back to the longest reachable offset`() {
        val result = ReminderSchedulePolicy.defaultOption(
            dueDate = "2026-06-15",
            now = warsaw("2026-06-14T10:00"),
            zone = zone
        )

        assertEquals(DocumentReminderOption.SAME_DAY, result)
    }

    @Test
    fun `default option is none when nothing is reachable`() {
        val result = ReminderSchedulePolicy.defaultOption(
            dueDate = "2026-06-15",
            now = warsaw("2026-06-15T10:00"),
            zone = zone
        )

        assertEquals(DocumentReminderOption.NONE, result)
    }

    @Test
    fun `existing selection survives when it is still reachable`() {
        val result = ReminderSchedulePolicy.resolveSelection(
            current = DocumentReminderOption.SEVEN_DAYS,
            dueDate = "2026-06-15",
            now = warsaw("2026-06-01T09:00"),
            zone = zone
        )

        assertEquals(DocumentReminderOption.SEVEN_DAYS, result)
    }

    @Test
    fun `unreachable selection falls back to the policy default`() {
        val result = ReminderSchedulePolicy.resolveSelection(
            current = DocumentReminderOption.SEVEN_DAYS,
            dueDate = "2026-06-15",
            now = warsaw("2026-06-14T10:00"),
            zone = zone
        )

        assertEquals(DocumentReminderOption.SAME_DAY, result)
    }

    @Test
    fun `none selection is kept because it is always available`() {
        val result = ReminderSchedulePolicy.resolveSelection(
            current = DocumentReminderOption.NONE,
            dueDate = "2026-06-15",
            now = warsaw("2026-06-01T09:00"),
            zone = zone
        )

        assertEquals(DocumentReminderOption.NONE, result)
    }

    @Test
    fun `the archive form drops the default time and anything unusable`() {
        listOf(null, "", "09:00", "09:00:00", "25:99", "nonsense").forEach { stored ->
            assertNull("stored $stored", ReminderSchedulePolicy.timeForArchive(stored))
        }
    }

    @Test
    fun `the archive form keeps a time that differs from the default`() {
        assertEquals("18:45", ReminderSchedulePolicy.timeForArchive("18:45"))
        assertEquals("07:05", ReminderSchedulePolicy.timeForArchive("07:05:00"))
    }

    @Test
    fun `the display form falls back to the default for anything unusable`() {
        listOf(null, "", "25:99", "nonsense").forEach { stored ->
            assertEquals("stored $stored", ReminderSchedulePolicy.DEFAULT_TIME, ReminderSchedulePolicy.timeForDisplay(stored))
        }
        assertEquals(LocalTime.of(18, 45), ReminderSchedulePolicy.timeForDisplay("18:45"))
    }

    private fun warsaw(localDateTime: String): Instant =
        LocalDateTime.parse(localDateTime).atZone(zone).toInstant()
}
