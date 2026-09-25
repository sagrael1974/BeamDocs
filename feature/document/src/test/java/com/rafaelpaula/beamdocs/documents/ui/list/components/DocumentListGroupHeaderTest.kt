package com.rafaelpaula.beamdocs.documents.ui.list.components

import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListRelativeDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.LocalDate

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
}
