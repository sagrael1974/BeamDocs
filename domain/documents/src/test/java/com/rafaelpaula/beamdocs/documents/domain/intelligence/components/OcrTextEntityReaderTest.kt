package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntityType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrTextEntityReaderTest {

    private val reader = OcrTextEntityReader.default()

    @Test
    fun `reads layout and entities with the shared default detector configuration`() {
        val account = "19 14401101 40003 99026028695"
        val result = reader.read(
            """
                Date: 2026-05-27
                Total 746,12 PLN
                rachunek bankowy nr: $account
            """.trimIndent()
        )

        assertEquals(1, result.layout.blocks.size)
        assertTrue(result.entities.any { it.type == OcrTextEntityType.DATE })
        assertTrue(result.entities.any { it.type == OcrTextEntityType.AMOUNT })
        assertTrue(result.entities.any { it.type == OcrTextEntityType.BANK_ACCOUNT })
    }

    @Test
    fun `keeps bank account detection conservative in the shared reader`() {
        val result = reader.read("Dane techniczne 19 14401101 40003 99026028695 oraz odczyt 201000")

        assertTrue(result.entities.none { it.type == OcrTextEntityType.BANK_ACCOUNT })
    }
}
