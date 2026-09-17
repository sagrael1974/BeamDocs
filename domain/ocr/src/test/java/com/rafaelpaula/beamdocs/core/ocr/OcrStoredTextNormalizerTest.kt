package com.rafaelpaula.beamdocs.core.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class OcrStoredTextNormalizerTest {

    @Test
    fun `keeps lines and the blank line between paragraphs`() {
        val normalized = OcrStoredTextNormalizer.normalize(
            "Rechnung Nr. 2026-17\nKundennummer 4711\n\nBetrag 12,50 EUR"
        )

        assertEquals("Rechnung Nr. 2026-17\nKundennummer 4711\n\nBetrag 12,50 EUR", normalized)
    }

    @Test
    fun `unifies CRLF and lone CR line endings`() {
        val normalized = OcrStoredTextNormalizer.normalize("Faktura\r\nNr 17\rKwota 746,12 PLN")

        assertEquals("Faktura\nNr 17\nKwota 746,12 PLN", normalized)
    }

    @Test
    fun `drops trailing whitespace per line and keeps spacing inside a line`() {
        val normalized = OcrStoredTextNormalizer.normalize("Termin   płatności:\t 2026-05-27  \nDo zapłaty\t")

        assertEquals("Termin   płatności:\t 2026-05-27\nDo zapłaty", normalized)
    }

    @Test
    fun `collapses a run of blank lines to one and drops leading and trailing ones`() {
        val normalized = OcrStoredTextNormalizer.normalize(
            "\n \nSeller ACME Energy GmbH\n\n \n\t\nTotal due 123,45 EUR\n\n  \n"
        )

        assertEquals("Seller ACME Energy GmbH\n\nTotal due 123,45 EUR", normalized)
    }

    @Test
    fun `keeps Polish and German characters unchanged`() {
        val normalized = OcrStoredTextNormalizer.normalize("Zażółć gęślą jaźń\nGläubiger München – 5 m²")

        assertEquals("Zażółć gęślą jaźń\nGläubiger München – 5 m²", normalized)
    }

    @Test
    fun `whitespace only text normalizes to nothing`() {
        assertEquals("", OcrStoredTextNormalizer.normalize(" \r\n\t\n  "))
        assertEquals("", OcrStoredTextNormalizer.normalize(""))
    }

    @Test
    fun `a single line without line breaks is unchanged`() {
        assertEquals(
            "Loose note with no reliable document type",
            OcrStoredTextNormalizer.normalize("Loose note with no reliable document type")
        )
    }
}
