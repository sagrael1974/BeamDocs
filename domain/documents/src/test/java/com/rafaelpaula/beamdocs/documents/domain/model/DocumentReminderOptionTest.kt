package com.rafaelpaula.beamdocs.documents.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DocumentReminderOptionTest {

    @Test
    fun `maps reminder options to scheduling offsets`() {
        assertNull(DocumentReminderOption.NONE.offsetDays)
        assertEquals(0, DocumentReminderOption.SAME_DAY.offsetDays)
        assertEquals(1, DocumentReminderOption.ONE_DAY.offsetDays)
        assertEquals(3, DocumentReminderOption.THREE_DAYS.offsetDays)
        assertEquals(7, DocumentReminderOption.SEVEN_DAYS.offsetDays)
    }
}
