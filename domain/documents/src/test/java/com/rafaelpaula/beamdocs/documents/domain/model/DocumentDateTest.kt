package com.rafaelpaula.beamdocs.documents.domain.model

import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DocumentDateTest {
    @Test
    fun `parses strict ISO date at UTC start of day`() {
        assertEquals(
            LocalDate.of(2026, 5, 26).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            DocumentDate.parseEpochMillis("2026-05-26")
        )
    }

    @Test
    fun `rejects invalid and non ISO dates`() {
        listOf("2026-02-29", "2026-2-09", "2026-02-09extra", "09-02-2026", null).forEach {
            assertNull(DocumentDate.parseEpochMillis(it))
        }
    }
}
