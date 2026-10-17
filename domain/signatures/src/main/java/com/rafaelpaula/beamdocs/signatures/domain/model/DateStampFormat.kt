package com.rafaelpaula.beamdocs.signatures.domain.model

import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.util.Locale

/**
 * The text a Date stamp is prefilled with: the app language's short date pattern with the year
 * forced to four digits, so a signed form never carries an ambiguous "26". Today comes from an
 * explicit [Clock] and [ZoneId], never the device default, so the day is testable around midnight.
 */
object DateStampFormat {
    fun today(locale: Locale, clock: Clock, zone: ZoneId): String =
        format(LocalDate.now(clock.withZone(zone)), locale)

    fun format(date: LocalDate, locale: Locale): String =
        DateTimeFormatter.ofPattern(fourDigitYearPattern(locale), locale).format(date)

    private fun fourDigitYearPattern(locale: Locale): String {
        val shortPattern = DateTimeFormatterBuilder.getLocalizedDateTimePattern(
            FormatStyle.SHORT,
            null,
            IsoChronology.INSTANCE,
            locale
        )
        return forceFourDigitYear(shortPattern)
    }

    /** Replaces every run of the year letter outside quoted literals with `yyyy`. */
    internal fun forceFourDigitYear(pattern: String): String {
        val result = StringBuilder(pattern.length + 2)
        var quoted = false
        var index = 0
        while (index < pattern.length) {
            val char = pattern[index]
            when {
                char == '\'' -> {
                    quoted = !quoted
                    result.append(char)
                    index++
                }
                !quoted && char == 'y' -> {
                    while (index < pattern.length && pattern[index] == 'y') index++
                    result.append("yyyy")
                }
                else -> {
                    result.append(char)
                    index++
                }
            }
        }
        return result.toString()
    }
}
