package com.rafaelpaula.beamdocs.signatures.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

class DateStampFormatTest {
    // Day 7 and month 3 differ, so a swapped day/month order fails.
    private val date = LocalDate.of(2026, 3, 7)

    /**
     * The locale data behind a short date differs between JDKs (CI runs 17, Android Studio 21: zero
     * padding in Polish, for one), so the oracle is this JDK's own short date of the language. Only
     * the year may differ from it, and only by growing to four digits.
     */
    @Test
    fun `every app language gets its short date with a four-digit year`() {
        listOf("en", "pl", "de", "es", "fr", "it", "nl", "pt").forEach { language ->
            val locale = Locale.forLanguageTag(language)
            val short = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale).format(date)
            assertTrue(language, short.endsWith("26"))
            val expected = if (short.endsWith("2026")) short else short.removeSuffix("26") + "2026"

            assertEquals(language, expected, DateStampFormat.format(date, locale))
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
