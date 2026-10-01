package com.rafaelpaula.beamdocs.documents.ui.list.components

import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListRelativeDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class DocumentListGroupHeaderTest {

    @Test
    fun `only today and yesterday are the current days`() {
        val day = LocalDate.of(2026, 9, 25)
        val current = DocumentListRelativeDay.entries.filter {
            DocumentListItem.DateAddedHeader(day, it).isCurrentDay
        }
        assertEquals(listOf(DocumentListRelativeDay.Today, DocumentListRelativeDay.Yesterday), current)
    }

    @Test
    fun `the no document date group is not a current day`() {
        assertFalse(DocumentListItem.UndatedDocumentDateHeader.isCurrentDay)
    }

    // 2026-10-01 is a Thursday.
    private val thursday = LocalDate.of(2026, 10, 1)

    private fun label(header: DocumentListItem.Header, locale: Locale) = documentListHeaderLabel(
        header,
        locale,
        today = "TODAY",
        yesterday = "YESTERDAY",
        undated = "UNDATED"
    )

    @Test
    fun `today and yesterday name their weekday in the configuration language`() {
        val today = DocumentListItem.DateAddedHeader(thursday, DocumentListRelativeDay.Today)
        val yesterday = DocumentListItem.DateAddedHeader(thursday.minusDays(1), DocumentListRelativeDay.Yesterday)

        assertEquals(DocumentListHeaderLabel("TODAY", "Donnerstag"), label(today, Locale.GERMANY))
        assertEquals(DocumentListHeaderLabel("TODAY", "Thursday"), label(today, Locale.ENGLISH))
        assertEquals(DocumentListHeaderLabel("YESTERDAY", "Środa"), label(yesterday, Locale.forLanguageTag("pl-PL")))
    }

    @Test
    fun `older days and the undated group have no weekday`() {
        val withinYear = DocumentListItem.DateAddedHeader(thursday.minusDays(3), DocumentListRelativeDay.CurrentYear)
        val older = DocumentListItem.DateAddedHeader(LocalDate.of(2025, 11, 14), DocumentListRelativeDay.FullDate)

        assertNull(label(withinYear, Locale.GERMANY).weekday)
        assertNull(label(older, Locale.GERMANY).weekday)
        assertEquals(DocumentListHeaderLabel("UNDATED"), label(DocumentListItem.UndatedDocumentDateHeader, Locale.GERMANY))
    }
}
