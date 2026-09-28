package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pre-save S4.3, through the full analysis: a recognised title shows its controlled short form,
 * while the printed title still faces every privacy gate.
 */
class ShortTitleNameTest {

    private val header = HeaderPageFixture()

    @Test
    fun `a spaced capital decision block shows the short form`() {
        val shown = header.shownName(
            listOf(
                header.big("D E C Y Z J A", 0),
                header.big("W SPRAWIE WYMIARU PODATKU OD NIERUCHOMOŚCI", 1, top = 0.128f),
                header.body("Na podstawie art. 21 ustawy orzeka się, co następuje:", 2)
            )
        )
        assertEquals("Decyzja podatkowa", shown)
    }

    @Test
    fun `an unjoined subject line chooses the qualifier and never shows itself`() {
        // Three capital words have a weak person shape, so policy A keeps the line out of the title.
        val shown = header.shownName(
            listOf(
                header.big("D É C I S I O N", 0),
                header.big("RELATIVE À LA TAXE FONCIÈRE", 1, top = 0.128f),
                header.body("Il est décidé ce qui suit :", 2)
            )
        )
        assertEquals("Décision fiscale", shown)
    }

    @Test
    fun `a manual title drops the product it names`() {
        val shown = header.shownName(
            listOf(header.big("Instrukcja obsługi okapu podszafkowego", 0), header.body("Model ARVO P", 1))
        )
        assertEquals("Instrukcja obsługi", shown)
    }

    @Test
    fun `a refused printed title gives no short form`() {
        val shown = header.shownName(
            listOf(header.big("Instrukcja obsługi Anna Testowska", 0), header.body("Model ARVO P", 1))
        )
        assertNotEquals("Instrukcja obsługi", shown)
        assertTrue(shown?.contains("Testowska") != true)
    }

    @Test
    fun `a subject line naming a person chooses nothing`() {
        val shown = header.shownName(
            listOf(
                header.big("D E C Y Z J A", 0),
                header.big("W SPRAWIE ANNY TESTOWSKIEJ", 1, top = 0.128f),
                header.body("Notatki z projektu", 2)
            )
        )
        assertTrue(shown == null || shown == "DECYZJA")
        assertNull(shown?.takeIf { it.contains("TESTOWSK", ignoreCase = true) })
    }
}
