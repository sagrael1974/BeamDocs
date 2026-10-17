package com.rafaelpaula.beamdocs.signatures.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

class DateStampFormatTest {
    // Day 7 and month 3 differ, so a swapped day/month order fails.
    private val date = LocalDate.of(2026, 3, 7)

    @Test
    fun `every app language gets its short date with a four-digit year`() {
        val expected = mapOf(
            "en" to "3/7/2026",
            "pl" to "7.03.2026",
            "de" to "07.03.2026",
            "es" to "7/3/2026",
            "fr" to "07/03/2026",
            "it" to "07/03/2026",
            "nl" to "07-03-2026",
            "pt" to "07/03/2026"
        )

        expected.forEach { (language, text) ->
            assertEquals(language, text, DateStampFormat.format(date, Locale.forLanguageTag(language)))
        }
    }

    @Test
    fun `a year past 2099 keeps four digits`() {
        assertEquals("07.03.2101", DateStampFormat.format(LocalDate.of(2101, 3, 7), Locale.GERMAN))
    }

    @Test
    fun `today is the calendar day in the given zone, not in UTC`() {
        // 23:30 UTC on 7 March is already 8 March in Warsaw and still 7 March in New York.
        val clock = Clock.fixed(Instant.parse("2026-03-07T23:30:00Z"), ZoneOffset.UTC)

        assertEquals("07.03.2026", DateStampFormat.today(Locale.GERMAN, clock, ZoneOffset.UTC))
        assertEquals("08.03.2026", DateStampFormat.today(Locale.GERMAN, clock, ZoneId.of("Europe/Warsaw")))
        assertEquals("07.03.2026", DateStampFormat.today(Locale.GERMAN, clock, ZoneId.of("America/New_York")))
    }

    @Test
    fun `the clock's own zone is ignored`() {
        val clock = Clock.fixed(Instant.parse("2026-03-07T00:30:00Z"), ZoneId.of("Europe/Warsaw"))

        assertEquals("3/6/2026", DateStampFormat.today(Locale.ENGLISH, clock, ZoneId.of("America/Los_Angeles")))
    }

    @Test
    fun `year runs inside quoted literals are left alone`() {
        assertEquals("dd 'yy' MM yyyy", DateStampFormat.forceFourDigitYear("dd 'yy' MM yy"))
        assertEquals("yyyy-MM-dd", DateStampFormat.forceFourDigitYear("y-MM-dd"))
    }
}
