package com.rafaelpaula.beamdocs.documents.domain.classifier

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.Locale

class DocumentClassifierTest {

    private val classifier = DocumentClassifier()
    private lateinit var previousLocale: Locale

    @Before
    fun setupLocale() {
        previousLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @After
    fun restoreLocale() {
        Locale.setDefault(previousLocale)
    }

    @Test
    fun `classifies Polish invoice text`() {
        val result = classifier.classify("Faktura VAT nr 12/2026 NIP 1234567890")

        assertEquals(DocumentClassifier.KEY_INVOICE, result)
    }

    @Test
    fun `classifies English invoice text`() {
        val result = classifier.classify("Invoice total amount due")

        assertEquals(DocumentClassifier.KEY_INVOICE, result)
    }

    @Test
    fun `classifies German invoice text`() {
        val result = classifier.classify("Rechnung Betrag Summe")

        assertEquals(DocumentClassifier.KEY_INVOICE, result)
    }

    @Test
    fun `falls back to other when no category matches`() {
        val result = classifier.classify("Random handwritten reminder without known keywords")

        assertEquals(DocumentClassifier.KEY_OTHER, result)
    }

    @Test
    fun `suggested name normalizes dotted date`() {
        val result = classifier.suggestName(
            DocumentClassifier.KEY_INVOICE,
            "Vodafone GmbH\nRechnung\n03.05.2026"
        )

        assertTrue(result.endsWith("2026-05-03"))
    }

    @Test
    fun `suggested name keeps invoice vat and skips it as company`() {
        val result = classifier.suggestName(
            DocumentClassifier.KEY_INVOICE,
            """
            Faktura VAT nr FV/12/2026
            Vodafone GmbH
            NIP 1234567890
            Data wystawienia 03.05.2026
            """.trimIndent()
        )

        assertTrue(result.startsWith("Faktura_VAT_Vodafone_GmbH"))
        assertTrue(result.contains("FV_12_2026"))
        assertTrue(result.endsWith("2026-05-03"))
    }

    @Test
    fun `suggested name uses issuer instead of generic invoice line`() {
        val result = classifier.suggestName(
            DocumentClassifier.KEY_INVOICE,
            """
            Invoice no 2026-77
            ACME Services Ltd
            Total amount due
            2026/05/03
            """.trimIndent()
        )

        assertTrue(result.startsWith("Invoice_ACME_Services_Ltd"))
        assertTrue(result.contains("2026-77"))
    }

    @Test
    fun `classifies apartment charges as receipt`() {
        val result = classifier.classify(
            """
            Biuro Obsługi Nieruchomości ul. Związku Jaszczurczego
            Zawiadomienie o wysokości opłat
            zaliczka na media
            do zapłaty 512,40 PLN
            """.trimIndent()
        )

        assertEquals(DocumentClassifier.KEY_RECEIPT, result)
    }

    @Test
    fun `polish locale keeps polish label and filename characters`() {
        Locale.setDefault(Locale("pl"))

        val result = classifier.suggestName(
            DocumentClassifier.KEY_RECEIPT,
            """
            Biuro Obsługi Nieruchomości
            Zawiadomienie o wysokości opłat
            do zapłaty 512,40 PLN
            01.10.2024
            """.trimIndent()
        )

        assertTrue(result.startsWith("Rachunek_Biuro_Obsługi_Nieruchomości"))
        assertTrue(result.endsWith("2024-10-01"))
    }

    @Test
    fun `polish locale uses faktura instead of invoice for english invoice`() {
        Locale.setDefault(Locale("pl"))

        val result = classifier.suggestName(
            DocumentClassifier.KEY_INVOICE,
            """
            Invoice no 2025-03-26
            AGAIA SPÓŁKA AKCYJNA
            Slon w Gdansku
            """.trimIndent()
        )

        assertTrue(result.startsWith("Faktura_AGAIA_SPÓŁKA_AKCYJNA"))
    }
}
