package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.components.GenericDocumentHeaderGrammar.HeaderClass
import org.junit.Assert.assertEquals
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
