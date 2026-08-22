package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.documents.ui.contract.toLocalDateFromUtcDatePickerMillis
import com.rafaelpaula.beamdocs.documents.ui.contract.toReminderIsoDate
import com.rafaelpaula.beamdocs.documents.ui.contract.toUtcDatePickerMillis
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class PostScanReminderDateTest {

    @Test
    fun `manual reminder starts on tomorrow when no OCR date exists`() {
        val today = LocalDate.of(2026, 6, 15)

        val result = reminderInitialDueDate(initialDueDate = null, today = today)

        assertEquals(LocalDate.of(2026, 6, 16), result)
    }

    @Test
    fun `OCR reminder starts on detected ISO date`() {
        val today = LocalDate.of(2026, 6, 15)

        val result = reminderInitialDueDate(initialDueDate = "2026-07-03", today = today)

        assertEquals(LocalDate.of(2026, 7, 3), result)
    }

    @Test
    fun `invalid prefill falls back to tomorrow`() {
        val today = LocalDate.of(2026, 6, 15)

        val result = reminderInitialDueDate(initialDueDate = "not-a-date", today = today)

        assertEquals(LocalDate.of(2026, 6, 16), result)
    }

    @Test
    fun `past OCR date falls back to tomorrow`() {
        val today = LocalDate.of(2026, 6, 15)

        val result = reminderInitialDueDate(initialDueDate = "2026-06-14", today = today)

        assertEquals(LocalDate.of(2026, 6, 16), result)
    }

    @Test
    fun `today is still a selectable initial date`() {
        val today = LocalDate.of(2026, 6, 15)

        val result = reminderInitialDueDate(initialDueDate = "2026-06-15", today = today)

        assertEquals(today, result)
    }

    @Test
    fun `saves due date as ISO calendar day`() {
        val result = LocalDate.of(2026, 6, 15).toReminderIsoDate()

        assertEquals("2026-06-15", result)
    }

    @Test
    fun `date picker millis round trip keeps calendar day`() {
        val date = LocalDate.of(2026, 6, 15)

        val result = date.toUtcDatePickerMillis().toLocalDateFromUtcDatePickerMillis()

        assertEquals(date, result)
    }
}
