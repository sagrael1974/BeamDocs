package com.rafaelpaula.beamdocs.ocr.data

import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentNameLanguageResolverTest {

    @Test
    fun `configured app language wins over system language`() {
        assertEquals("pl", DocumentNameLanguageResolver.resolve("pl", systemLanguage = "de"))
    }

    @Test
    fun `system setting resolves at the data boundary`() {
        assertEquals("de", DocumentNameLanguageResolver.resolve("system", systemLanguage = "de-DE"))
    }
}
