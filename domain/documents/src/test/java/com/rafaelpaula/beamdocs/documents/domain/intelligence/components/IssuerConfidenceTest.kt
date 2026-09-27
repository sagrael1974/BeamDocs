package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The issuer's own confidence (OCR naming quality plan, slice 4): returning text alone earns no trust. */
class IssuerConfidenceTest {

    private val extractor = IssuerExtractor()
    private val cleaner = TextCleaner()

    @Test
    fun `an anchored issuer in the header clears the naming threshold`() {
        val issuer = extractor.extractScored(clean("Beam Labs GmbH", "Musterweg 1", "Rechnungsdatum: 14.03.2026"))!!

        assertEquals("Beam Labs GmbH", issuer.value)
        assertTrue(issuer.confidence.value >= DocumentNamingPolicy.MIN_ISSUER_CONFIDENCE)
    }

    @Test
    fun `an unanchored name at the top still clears it`() {
        val issuer = extractor.extractScored(clean("Aquaro", "Rozliczenie mediów", "Anna Testowska"))!!

        assertEquals("Aquaro", issuer.value)
        assertTrue(issuer.confidence.value >= DocumentNamingPolicy.MIN_ISSUER_CONFIDENCE)
    }

    @Test
    fun `an unanchored line below the header does not`() {
        val filler = (1..6).map { "0$it 12 2026 11 22 33" }
        val issuer = extractor.extractScored(clean(*(filler + "Kestrel Media").toTypedArray()))!!

        assertEquals("Kestrel Media", issuer.value)
        assertTrue(issuer.confidence.value < DocumentNamingPolicy.MIN_ISSUER_CONFIDENCE)
    }

    @Test
    fun `receipt headers are never issuers`() {
        listOf("KASSENBON", "SCONTRINO", "TIQUE DE COMPRA", "KASSABON", "TICKET DE CAISSE").forEach { header ->
            val issuer = extractor.extractScored(clean(header, "Vollkornbrot 1 x 4,20", "SUMME EUR 4,20"))

            assertNotEquals(header, issuer?.value)
        }
    }

    private fun clean(vararg lines: String) = cleaner.cleanToDocumentText(lines.joinToString("\n"))
}
