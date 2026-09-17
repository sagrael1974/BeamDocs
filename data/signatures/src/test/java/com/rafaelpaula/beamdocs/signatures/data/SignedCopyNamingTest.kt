package com.rafaelpaula.beamdocs.signatures.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SignedCopyNamingTest {

    @Test
    fun `keeps the original spelling and adds a single pdf extension`() {
        assertEquals("Umowa_firma.pdf", SignedCopyNaming.storedName("Umowa_firma.pdf"))
        assertEquals("Umowa  Firma.pdf", SignedCopyNaming.storedName("Umowa  Firma.PDF"))
        assertEquals("Rachunek.pdf", SignedCopyNaming.storedName("Rachunek.bdpdf"))
        assertEquals("Rachunek.pdf", SignedCopyNaming.storedName("Rachunek.BDPDF"))
        assertEquals("Zaświadczenie.pdf", SignedCopyNaming.storedName("Zaświadczenie"))
    }

    @Test
    fun `adds no signing suffix`() {
        assertEquals("Kontrakt.pdf", SignedCopyNaming.storedName("Kontrakt.pdf"))
    }
}
