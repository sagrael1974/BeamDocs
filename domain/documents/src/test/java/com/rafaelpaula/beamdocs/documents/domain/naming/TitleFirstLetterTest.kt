package com.rafaelpaula.beamdocs.documents.domain.naming

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class TitleFirstLetterTest {

    @Test
    fun `the first lowercase word gains a capital letter and the rest stays`() {
        listOf(
            "bilet" to "Bilet",
            "faktura ABC" to "Faktura ABC",
            "faktura abc" to "Faktura abc",
            "2024 umowa" to "2024 Umowa",
            "ćwiczenia" to "Ćwiczenia",
            "  bilet" to "  Bilet",
            "(bilet) PKP" to "(Bilet) PKP",
            "e-mail od banku" to "E-mail od banku",
            "über uns" to "Über uns"
        ).forEach { (input, expected) ->
            assertEquals(input, expected, TitleFirstLetter.apply(input, POLISH))
        }
    }

    @Test
    fun `a first word with any capital letter keeps its casing`() {
        listOf(
            "iPhone rachunek",
            "eBay zamówienie",
            "Faktura",
            "FAKTURA",
            "2024 iPad"
        ).forEach { input ->
            assertEquals(input, input, TitleFirstLetter.apply(input, POLISH))
        }
    }

    @Test
    fun `a title without letters is unchanged`() {
        listOf("", "   ", "2024-09-30", "123 456").forEach { input ->
            assertEquals(input, input, TitleFirstLetter.apply(input, POLISH))
        }
    }

    @Test
    fun `title case follows the given locale`() {
        assertEquals("İstanbul", TitleFirstLetter.apply("istanbul", Locale.forLanguageTag("tr")))
        assertEquals("Istanbul", TitleFirstLetter.apply("istanbul", Locale.GERMAN))
    }

    @Test
    fun `a digraph takes its title case form, not its upper case form`() {
        assertEquals("ǅungla", TitleFirstLetter.apply("ǆungla", POLISH))
    }

    private companion object {
        val POLISH: Locale = Locale.forLanguageTag("pl")
    }
}
