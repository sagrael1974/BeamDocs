package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.EvidenceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentTypeClassifierTest {

    private val cleaner = TextCleaner()
    private val classifier = DocumentTypeClassifier()

    @Test
    fun `should classify invoice correctly`() {
        val ocr = "Faktura VAT nr 123/2026\nSprzedawca: Firma Testowa\nNIP: 1234567890"
        val text = cleaner.clean(ocr)
        val result = classifier.classify(text)
        
        assertEquals(DocumentType.INVOICE, result.type)
        assertTrue("Confidence should be above threshold, was ${result.confidence}", result.confidence > 0.4f)
        assertTrue("Evidence should contain invoice keywords", result.evidence.any { it.text == "faktura vat" || it.text == "nip" })
    }

    @Test
    fun `should classify receipt correctly`() {
        val ocr = "PARAGON FISKALNY\nSUMA: 12.50 PLN\nBELEG NR 456"
        val text = cleaner.clean(ocr)
        val result = classifier.classify(text)
        
        assertEquals(DocumentType.RECEIPT, result.type)
        assertTrue(result.confidence > 0.4f)
        assertTrue(result.evidence.any { it.text == "paragon" })
    }

    @Test
    fun `should classify panda med fixture correctly`() {
        val ocr = readResource("panda_med_visit.txt")
        val text = cleaner.clean(ocr)
        val result = classifier.classify(text)

        assertEquals(DocumentType.MEDICAL, result.type)
        assertTrue("Confidence should be high for Panda Med, was ${result.confidence}", result.confidence > 0.7f)
        assertTrue("Should contain panda med issuer evidence", result.evidence.any { it.evidenceType == EvidenceType.ISSUER_MATCH && it.text == "panda med" })
        assertTrue("Should contain doctor evidence", result.evidence.any { it.text == "lekarz" })
        assertTrue("Should contain patient evidence", result.evidence.any { it.text == "pacjent" })
        assertTrue("Should contain ignored noise evidence", result.evidence.any { it.evidenceType == EvidenceType.IGNORED && it.text == "data urodzenia" })
    }

    @Test
    fun `should classify Polish diagnostic referral as medical`() {
        val ocr = """
            eskierowanie
            Skierowanie do pracowni diagnostycznej: tk kosci skroniowych HR
            Pracownia tomografii komputerowej
            Kod dostepu 4824
            Pacjent JAN KOWALSKI
            mezczyzna, ur. 12.08.1974
            Wystawca Gabinet Otolaryngologiczny
            Klinika Testowa
        """.trimIndent()
        val text = cleaner.clean(ocr)
        val result = classifier.classify(text)

        assertEquals(DocumentType.MEDICAL, result.type)
        assertTrue(
            "Medical referral evidence should beat generic form signals, evidence=${result.evidenceSummary()}",
            result.score > result.secondBestScore
        )
        assertTrue(result.evidence.any { it.text == "skierowanie" || it.text == "eskierowanie" })
        assertTrue(result.evidence.any { it.text == "pracowni diagnostycznej" })
    }

    @Test
    fun `should classify bnp paribas fixture correctly`() {
        val ocr = readResource("bnp_death_disposition.txt")
        val text = cleaner.clean(ocr)
        val result = classifier.classify(text)

        assertEquals(DocumentType.BANK, result.type)
        assertTrue("Confidence should be high for BNP, was ${result.confidence}", result.confidence > 0.7f)
        assertTrue("Should contain bnp paribas issuer evidence", result.evidence.any { it.evidenceType == EvidenceType.ISSUER_MATCH && it.text == "bnp paribas" })
        assertTrue("Should contain bank disposition evidence", result.evidence.any { it.text == "dyspozycja wkladow" })
        assertTrue("Should contain ignored noise evidence", result.evidence.any { it.evidenceType == EvidenceType.IGNORED && it.text == "dane posiadacza" })
    }

    @Test
    fun `should classify housing fees fixture correctly`() {
        val ocr = readResource("housing_fees_notice.txt")
        val text = cleaner.clean(ocr)
        val result = classifier.classify(text)

        assertEquals(DocumentType.HOUSING_FEES, result.type)
        assertTrue("Confidence should be high for Housing Fees, was ${result.confidence}", result.confidence > 0.7f)
        assertTrue("Should contain monthly fees evidence", result.evidence.any { it.text == "miesieczny wymiar oplat" })
        assertTrue("Should contain housing service issuer evidence", result.evidence.any { it.evidenceType == EvidenceType.ISSUER_MATCH && it.text == "biuro obslugi nieruchomosci" })
        assertTrue("Should contain community evidence", result.evidence.any { it.text == "wspolnota" })
    }

    @Test
    fun `should classify noisy housing fee notice above bank account mention`() {
        val ocr = readResource("pl_housing_monitor_bank_false_positive_redacted.txt")
        val text = cleaner.clean(ocr)
        val result = classifier.classify(text)

        assertEquals(DocumentType.HOUSING_FEES, result.type)
        assertTrue(
            "Housing evidence should beat bank account mention, score=${result.score}, second=${result.secondBestType}/${result.secondBestScore}",
            result.score > result.secondBestScore
        )
    }

    @Test
    fun `should classify noisy postal authorization monitor scan`() {
        val ocr = readResource("pl_poczta_polska_authorization_monitor_redacted.txt")
        val text = cleaner.clean(ocr)
        val result = classifier.classify(text)

        assertEquals(DocumentType.OFFICIAL_LETTER, result.type)
        assertTrue(
            "Postal authorization evidence should be visible, evidence=${result.evidenceSummary()}",
            result.evidence.any { it.evidenceType == EvidenceType.REGEX && it.text.contains("mocn") }
        )
    }

    @Test
    fun `should apply ambiguity penalty when scores are close`() {
        // Text that looks both like an invoice and a receipt
        // Line 0: Position weight 1.5f
        // Line 1-4: Position weight 1.0f
        val ocr = """
            Header
            Faktura
            Paragon
            NIP
            Suma
        """.trimIndent()
        val text = cleaner.clean(ocr)
        val result = classifier.classify(text)
        
        // Faktura (2.0) + NIP (3.0) = 5.0 (INVOICE)
        // Paragon (4.0) + Suma (1.0) = 5.0 (RECEIPT)
        // They are equal and >= 3.0.
        // Ambiguity penalty should trigger if difference < 2.0.
        
        assertTrue("Confidence should be penalized due to ambiguity, was ${result.confidence}", result.confidence <= 0.75f)
    }

    @Test
    fun `should fall back to OTHER when score is below threshold`() {
        // Score: Rachunek (1.0 * 1.5) = 1.5. Below 3.0.
        val ocr = "Rachunek"
        val text = cleaner.clean(ocr)
        val result = classifier.classify(text)
        
        assertEquals(DocumentType.OTHER, result.type)
        assertEquals(0.1f, result.confidence)
        assertEquals(null, result.secondBestType)
        assertEquals(1.5f, result.score)
        assertEquals(0f, result.secondBestScore)
    }

    @Test
    fun `should not score rules on ignored personal data lines`() {
        val ocr = """
            Dane posiadacza rachunku bankowego
            Data urodzenia 1985-01-01
            Jan Kowalski
        """.trimIndent()
        val text = cleaner.clean(ocr)
        val result = classifier.classify(text)

        assertEquals(DocumentType.OTHER, result.type)
        assertTrue(result.evidence.any { it.evidenceType == EvidenceType.IGNORED && it.text == "dane posiadacza" })
        assertTrue("Ignored line must not add bank evidence", result.evidence.none { it.documentType == DocumentType.BANK })
    }

    @Test
    fun `invoice payment bank details should not classify German dental invoice as bank`() {
        val text = cleaner.clean(readResource("de_dental_invoice_phone_smoke_redacted.txt"))
        val result = classifier.classify(text)

        assertEquals(DocumentType.INVOICE, result.type)
        assertTrue(
            "Payment-only bank evidence should stay below invoice score",
            result.secondBestType != DocumentType.BANK || result.secondBestScore < result.score
        )
    }

    @Test
    fun `employment agency job proposal should not classify as bank from footer bank details`() {
        val text = cleaner.clean(readResource("de_job_proposal_phone_smoke_redacted.txt"))
        val result = classifier.classify(text)

        assertEquals(DocumentType.WORK, result.type)
        assertTrue(
            "Payment-only bank evidence should stay below work score",
            result.secondBestType != DocumentType.BANK || result.secondBestScore < result.score
        )
    }

    @Test
    fun `German warning fine should not classify as bank from payment footer`() {
        val text = cleaner.clean(
            """
                LAND BRANDENBURG
                Zentrale Bußgeldstelle
                Verwarnung mit Anhörung
                Tatvorwurf: Sie überschritten die zulässige Höchstgeschwindigkeit.
                Verwarnungsgeld von 40,00 EUR
                Bankverbindung
                IBAN DE00 0000 0000 0000 0000 00
                Kreditinstitut DEUTSCHE BUNDESBANK
            """.trimIndent()
        )

        val result = classifier.classify(text)

        assertEquals(DocumentType.OFFICIAL_LETTER, result.type)
        assertTrue(
            "Penalty notice evidence should beat payment bank footer, evidence=${result.evidenceSummary()}",
            result.secondBestType != DocumentType.BANK || result.secondBestScore < result.score
        )
    }

    @Test
    fun `German parking payment notice should not classify as bank from payment footer`() {
        val text = cleaner.clean(
            """
                PARKRAUM SERVICE
                Zahlungsaufforderung
                Datum: 03.06.2026
                Tatvorwurf: Parken ohne Parkscheibe
                Vertragsstrafe/Kontrollentgelt: 36,00 EUR
                zahlbar innerhalb 7 Tagen
                Bankverbindung
                IBAN DE00 0000 0000 0000 0000 00
                BIC TESTDEFFXXX
            """.trimIndent()
        )

        val result = classifier.classify(text)

        assertEquals(DocumentType.OFFICIAL_LETTER, result.type)
        assertTrue(
            "Parking notice evidence should beat payment bank footer, evidence=${result.evidenceSummary()}",
            result.secondBestType != DocumentType.BANK || result.secondBestScore < result.score
        )
    }

    @Test
    fun `Polish fiscal receipt with discount line should not classify as official letter`() {
        val text = cleaner.clean(
            """
                PARAGON FISKALNY
                RABAT
                SprzedaĹĽ opodatkowana
                NIP 1234567890
                P.T.U. A 23%
                SUMA PLN 18,90
                KARTA 18,90
                2026-05-29
            """.trimIndent()
        )

        val result = classifier.classify(text)

        assertEquals(DocumentType.RECEIPT, result.type)
        assertTrue(
            "Explicit PARAGON FISKALNY should be detected strongly enough for naming/folder suggestions, result=${result.evidenceSummary()}",
            result.confidence >= 0.7f
        )
        assertTrue(
            "Receipt context must not leave Letter/official as second-best winner, result=${result.evidenceSummary()}",
            result.secondBestType != DocumentType.OFFICIAL_LETTER
        )
    }

    @Test
    fun `ordinary official letter can still classify as letter`() {
        val text = cleaner.clean(
            """
                Poczta Polska
                Pelnomocnictwo pocztowe
                Upowaznienie do odbioru przesylek
                Warszawa, 27 czerwca 2024 r.
            """.trimIndent()
        )

        val result = classifier.classify(text)

        assertEquals(DocumentType.OFFICIAL_LETTER, result.type)
    }

    private fun readResource(name: String): String {
        val stream = javaClass.classLoader?.getResourceAsStream("document_intelligence/$name")
        assertNotNull("Resource $name not found", stream)
        return stream!!.bufferedReader().use { it.readText() }
    }
}
