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

    fun format(day: LocalDate, locale: Locale): String =
        DateTimeFormatter.ofPattern(PATTERN, locale).format(day)
}
