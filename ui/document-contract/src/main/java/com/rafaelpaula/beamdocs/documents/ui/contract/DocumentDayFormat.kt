package com.rafaelpaula.beamdocs.documents.ui.contract

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The full calendar-day format saved-document surfaces show, e.g. `15. Sep 2026`.
 *
 * The locale is a parameter rather than a captured default: a language change is handled in place
 * without restarting the activity, so a formatter built once would keep the previous language.
 */
object DocumentDayFormat {
    const val PATTERN = "d. MMM yyyy"

    /** The same day without its year, for list headings whose day falls in the current year. */
    const val PATTERN_WITHIN_YEAR = "d. MMM"

    /** The standalone full weekday name. */
    const val PATTERN_WEEKDAY = "cccc"

    fun format(day: LocalDate, locale: Locale): String =
        DateTimeFormatter.ofPattern(PATTERN, locale).format(day)

    fun formatWithinYear(day: LocalDate, locale: Locale): String =
        DateTimeFormatter.ofPattern(PATTERN_WITHIN_YEAR, locale).format(day)

    /**
     * The full weekday name as a heading word, e.g. `Donnerstag`, `Czwartek`. Polish names the day in
     * lower case, so the first letter is raised in [locale].
     */
    fun weekday(day: LocalDate, locale: Locale): String =
        DateTimeFormatter.ofPattern(PATTERN_WEEKDAY, locale).format(day)
            .replaceFirstChar { it.titlecase(locale) }
}
