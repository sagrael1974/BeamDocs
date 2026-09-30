package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.GenericDocumentHeaderGrammar.HeaderClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GenericDocumentHeaderGrammarTest {

    @Test
    fun `exact labels and allowed variants are generic in all eight languages`() {
        listOf(
            "Invoice", "Tax invoice", "Faktura VAT", "PARAGON FISKALNY", "Rechnung", "Kassenbon",
            "Factura simplificada", "Facture", "Reçu", "Fattura", "Scontrino fiscale", "Fatura-recibo", "Factuur"
        ).forEach { header ->
            assertEquals(header, HeaderClass.GENERIC, GenericDocumentHeaderGrammar.classify(header))
        }
    }

    @Test
    fun `label with a marker and a valid identifier is generic`() {
        listOf(
            "Faktura VAT nr FV/12/2026",
            "Invoice No. INV-2026-17",
            "Invoice #4711",
            "Rechnung Nr.: 2026_04",
            "Factura nº 2026/15",
            "Facture n° F-88",
            "Fattura n. 12",
            "Factuur nummer 2026.3"
        ).forEach { header ->
            assertEquals(header, HeaderClass.GENERIC, GenericDocumentHeaderGrammar.classify(header))
        }
    }

    @Test
    fun `a bare insurance policy label is generic but a described policy is a title`() {
        listOf("Insurance Policy", "Polisa nr PL-2291", "Versicherungsschein", "Póliza n.º PL-2291", "Polis").forEach { header ->
            assertEquals(header, HeaderClass.GENERIC, GenericDocumentHeaderGrammar.classify(header))
        }
        listOf("Polisa ubezpieczenia mieszkania", "Versicherungsschein Hausratversicherung").forEach { header ->
            assertEquals(header, HeaderClass.NOT_GENERIC, GenericDocumentHeaderGrammar.classify(header))
        }
    }

    @Test
    fun `label with a bare identifier is generic`() {
        listOf("Faktura 12/2026", "Rechnung 2026-17", "Invoice A1").forEach { header ->
            assertEquals(header, HeaderClass.GENERIC, GenericDocumentHeaderGrammar.classify(header))
        }
    }

    @Test
    fun `any extra word makes the header a concrete title`() {
        listOf(
            "Faktura za montaż kuchni",
            "Rachunek za energię",
            "Rechnung Juli",
            "Umowa najmu",
            "Invoice for consulting",
            "Rozliczenie energii",
            "Pelnomocnictwo pocztowe"
        ).forEach { header ->
            assertEquals(header, HeaderClass.NOT_GENERIC, GenericDocumentHeaderGrammar.classify(header))
        }
    }

    @Test
    fun `marker with a missing or broken identifier is blocked`() {
        listOf(
            "Faktura nr",
            "Invoice No. ###",
            "Rechnung Nr. 12 34",
            "Faktura nr ABC",
            "Invoice #" + "1".repeat(25)
        ).forEach { header ->
            assertEquals(header, HeaderClass.BROKEN_NUMBER, GenericDocumentHeaderGrammar.classify(header))
        }
    }

    @Test
    fun `identifier needs a digit and at most 24 characters`() {
        assertEquals(HeaderClass.GENERIC, GenericDocumentHeaderGrammar.classify("Invoice " + "1".repeat(24)))
        assertEquals(HeaderClass.NOT_GENERIC, GenericDocumentHeaderGrammar.classify("Invoice ABC"))
        assertEquals(HeaderClass.NOT_GENERIC, GenericDocumentHeaderGrammar.classify("Invoice " + "1".repeat(25)))
    }

    // Closing document number (R3a)

    @Test
    fun `a marker and an identifier at the end are cut from the header`() {
        mapOf(
            "Faktura korygująca nr KOR/27/2026" to "Faktura korygująca",
            "Umowa najmu Nr. 12/2026" to "Umowa najmu",
            "Änderungsbescheid Nr. 4711" to "Änderungsbescheid",
            "Kontoauszug #4711" to "Kontoauszug",
            "Steuerbescheid Nr.12" to "Steuerbescheid",
            "Avis d'échéance n° 88" to "Avis d'échéance",
            "Faktura VAT nr FV/12/2026" to "Faktura VAT"
        ).forEach { (header, core) ->
            assertEquals(header, core, GenericDocumentHeaderGrammar.coreBeforeNumber(header))
        }
    }

    @Test
    fun `a number label and its identifier are cut with the connector that leads to them`() {
        mapOf(
            "Änderungsbescheid zur Kundennummer 204815937K" to "Änderungsbescheid",
            "Bestätigung Vertragsnummer 12345678" to "Bestätigung",
            "Umowa najmu Aktenzeichen 12/2026" to "Umowa najmu"
        ).forEach { (header, core) ->
            assertEquals(header, core, GenericDocumentHeaderGrammar.coreBeforeNumber(header))
        }
    }

    @Test
    fun `a number that nothing marks is never cut however long it is`() {
        listOf("Bescheid 123456789", "Änderungsbescheid zum Wohngeld A123456789", "Umowa najmu 12/2026").forEach { header ->
            assertNull(header, GenericDocumentHeaderGrammar.coreBeforeNumber(header))
        }
    }

    @Test
    fun `a designation a year a date or a period is not a number to cut`() {
        listOf(
            "Deklaracja PIT-37",
            "Umowa B2B",
            "Formularz W-8BEN",
            "Bescheinigung A1",
            "Rozliczenie 2025",
            "Rechnung vom 12.03.2026",
            "Wyciąg 01/2026",
            "Abrechnung 2025-2026",
            "Rozliczenie 2025/2026",
            "Faktura za montaż kuchni",
            "Kontoauszug"
        ).forEach { header ->
            assertNull(header, GenericDocumentHeaderGrammar.coreBeforeNumber(header))
        }
    }

    @Test
    fun `a number that spans several words is never cut in part`() {
        listOf(
            "Umowa nr FV 12/2026",
            "Umowa najmu nr 12 34",
            "Bescheid 123 456 789",
            "Umowa nr A 1234567",
            "Bescheid 2026 123456789",
            "Umowa nr 12/2026 z dnia",
            "Nr 123456"
        ).forEach { header ->
            assertNull(header, GenericDocumentHeaderGrammar.coreBeforeNumber(header))
        }
    }

    @Test
    fun `a number label is a field and keeps its number`() {
        listOf(
            "Rechnungsnummer 123456789",
            "Numer umowy 1234567",
            "Vertragsnummer: 12345678",
            "Aktenzeichen 123456789",
            "Statement number: 12345",
            "Änderungsbescheid Nr.: 4711",
            "Änderungsbescheid Kundennummer: 204815937K",
            "Bestätigungscode 123456"
        ).forEach { header ->
            assertNull(header, GenericDocumentHeaderGrammar.coreBeforeNumber(header))
        }
    }

    @Test
    fun `unicode form and spacing do not change the class`() {
        assertEquals(HeaderClass.GENERIC, GenericDocumentHeaderGrammar.classify("  Faktura   VAT \n nr  12/2026 "))
        assertEquals(
            HeaderClass.GENERIC,
            GenericDocumentHeaderGrammar.classify(java.text.Normalizer.normalize("Reçu", java.text.Normalizer.Form.NFD))
        )
        assertEquals(HeaderClass.NOT_GENERIC, GenericDocumentHeaderGrammar.classify(""))
    }
}
