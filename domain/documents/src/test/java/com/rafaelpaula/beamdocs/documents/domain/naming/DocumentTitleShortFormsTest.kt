package com.rafaelpaula.beamdocs.documents.domain.naming

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Pre-save S4.3: the closed short-form table renames admitted titles and recognises none. */
class DocumentTitleShortFormsTest {

    /**
     * One printed title per table entry, and the entry it must reach. The general rule keeps the
     * printed title, so each example is a case only the table recovers (plan S4.3 contract).
     */
    private val examples = listOf(
        "DECYZJA W SPRAWIE WYMIARU PODATKU OD NIERUCHOMOŚCI" to "Decyzja podatkowa",
        "DECISION ON THE ASSESSMENT OF PROPERTY TAX" to "Tax decision",
        "BESCHEID ÜBER DIE FESTSETZUNG DER GRUNDSTEUER" to "Steuerbescheid",
        "RESOLUCIÓN SOBRE EL IMPUESTO DE BIENES INMUEBLES" to "Resolución tributaria",
        "DÉCISION RELATIVE À LA TAXE FONCIÈRE" to "Décision fiscale",
        "PROVVEDIMENTO IN MATERIA DI IMPOSTA MUNICIPALE SUGLI IMMOBILI" to "Provvedimento fiscale",
        "DECISÃO SOBRE O IMPOSTO MUNICIPAL SOBRE IMÓVEIS" to "Decisão fiscal",
        "BESCHIKKING OVER DE ONROERENDEZAAKBELASTING" to "Belastingbeschikking",
        "Instrukcja obsługi okapu podszafkowego" to "Instrukcja obsługi",
        "Instruction manual for the under-cabinet cooker hood" to "Instruction manual",
        "Bedienungsanleitung für die Unterbau-Dunstabzugshaube" to "Bedienungsanleitung",
        "Manual de instrucciones de la campana bajo mueble" to "Manual de instrucciones",
        "Notice d'utilisation de la hotte sous-meuble" to "Notice d'utilisation",
        "Manuale d'uso della cappa sottopensile" to "Manuale d'uso",
        "Manual de instruções do exaustor sob armário" to "Manual de instruções",
        "Gebruiksaanwijzing voor de onderbouwafzuigkap" to "Gebruiksaanwijzing"
    )

    @Test
    fun `every entry has an example that only the table recovers`() {
        examples.forEach { (printed, short) ->
            assertEquals(printed, short, DocumentTitleShortForms.shorten(printed))
            assertNotEquals(printed, NamingTextKeys.matchKey(short), NamingTextKeys.matchKey(printed))
        }
        assertEquals(DocumentTitleShortForms.shortForms.toSet(), examples.map { it.second }.toSet())
    }

    @Test
    fun `a title that is already short keeps its printed form`() {
        assertNull(DocumentTitleShortForms.shorten("Grundsteuerbescheid"))
        assertNull(DocumentTitleShortForms.shorten("Instrukcja obsługi"))
        assertNull(DocumentTitleShortForms.shorten("Steuerbescheid"))
    }

    @Test
    fun `a family word without its qualifier is no entry`() {
        assertNull(DocumentTitleShortForms.shorten("Decyzja w sprawie pozwolenia na budowę"))
        assertNull(DocumentTitleShortForms.shorten("Bescheid über die Zulassung"))
        assertNull(DocumentTitleShortForms.shorten("Notice of assessment"))
        assertNull(DocumentTitleShortForms.shorten("Property tax assessment notice"))
    }

    @Test
    fun `the unjoined subject line may choose the qualifier`() {
        assertNull(DocumentTitleShortForms.shorten("DÉCISION"))
        assertEquals("Décision fiscale", DocumentTitleShortForms.shorten("DÉCISION", "RELATIVE À LA TAXE FONCIÈRE"))
        assertEquals(
            "Belastingbeschikking",
            DocumentTitleShortForms.shorten("BESCHIKKING", "OVER DE ONROERENDEZAAKBELASTING")
        )
    }

    @Test
    fun `manual families of neighbouring languages stay apart`() {
        assertEquals("Manuale d'uso", DocumentTitleShortForms.shorten("Manuale d'uso del forno"))
        assertEquals("Manual de instruções", DocumentTitleShortForms.shorten("Manual de instruções do forno"))
        assertEquals("Manual de instrucciones", DocumentTitleShortForms.shorten("Manual de instrucciones del horno"))
    }
}
