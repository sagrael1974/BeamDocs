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
    fun `reads an amount whose currency code stands before it`() {
        listOf(
            "Gesamtbetrag: EUR 1.284,50",
            "Montant à payer : EUR 1 284,50",
            "Amount due: GBP 1284.50",
            "Do zapłaty: PLN 99,00"
        ).forEach { line ->
            assertTrue(line, reader.read(line).entities.any { it.type == OcrTextEntityType.AMOUNT })
        }
    }

    @Test
    fun `a currency code before a number without cents is not an amount`() {
        listOf("EUR 2026", "PLN 12", "Tarif EUR-12", "EURO 1.284,50").forEach { line ->
            assertTrue(line, reader.read(line).entities.none { it.type == OcrTextEntityType.AMOUNT })
        }
    }

    @Test
    fun `keeps bank account detection conservative in the shared reader`() {
        val result = reader.read("Dane techniczne 19 14401101 40003 99026028695 oraz odczyt 201000")

        assertTrue(result.entities.none { it.type == OcrTextEntityType.BANK_ACCOUNT })
    }
}
