package com.rafaelpaula.beamdocs.core.file

import org.junit.Assert.assertEquals
import org.junit.Test

class DisplayNameFormatterTest {

    @Test
    fun `fromPdfFileName replaces underscores with spaces`() {
        val result = DisplayNameFormatter.fromPdfFileName("Beleg_Biuro_Obslugi_Nieruchomosci.pdf")

        assertEquals("Beleg Biuro Obslugi Nieruchomosci", result)
    }

    @Test
    fun `fromPdfFileName collapses repeated whitespace`() {
        val result = DisplayNameFormatter.fromPdfFileName("Document__signed.pdf")

        assertEquals("Document signed", result)
    }

    @Test
    fun `fromPdfFileName removes BeamDocs PDF extension`() {
        val result = DisplayNameFormatter.fromPdfFileName("Skierowanie 2026-06-22.bdpdf")

        assertEquals("Skierowanie 2026-06-22", result)
    }
}
