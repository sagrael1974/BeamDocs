package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.DetectedLanguage
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DetectedLanguageConfidenceBand
import com.rafaelpaula.beamdocs.documents.domain.intelligence.DocumentType
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrDocumentText
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLine
import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentEntityExtractorTest {

    private val cleaner = TextCleaner()
    private val extractor = DocumentEntityExtractor()

    @Test
    fun `should extract invoice entities correctly`() {
        val ocr = "Faktura VAT nr FV/123/2026\nData: 14.05.2026\nSprzedawca: Apple Inc.\nTotal: 999.00 EUR"
        val text = cleaner.clean(ocr)
        val entities = extractor.extract(text, DocumentType.INVOICE)
        
        assertEquals("Apple Inc.", entities.issuer)
        assertEquals("2026-05-14", entities.date)
        assertEquals("FV/123/2026", entities.documentNumber)
        assertEquals("999.00 EUR", entities.amount)
    }

    @Test
    fun `should extract issuer with correct casing`() {
        val ocr = "AOK Nordwest\nVersicherung\nUbezpieczenia"
        val text = cleaner.clean(ocr)
        val entities = extractor.extract(text, DocumentType.INSURANCE)
        
        assertEquals("AOK Nordwest", entities.issuer)
    }

    @Test
    fun `should extract a labelled issuer in supported European languages`() {
        val labels = listOf("Supplier", "Lieferant", "Fournisseur", "Proveedor", "Fornitore", "Fornecedor", "Leverancier")

        labels.forEach { label ->
            val entities = extractor.extract(cleaner.clean("$label: Northwind GmbH\nInvoice"), DocumentType.INVOICE)

            assertEquals("Failed for $label", "Northwind GmbH", entities.issuer)
        }
    }

    @Test
    fun `high confidence detected language overrides heuristic language`() {
        val text = cleaner.cleanToDocumentText(
            "Faktura VAT nr FV/123/2026\n" +
                "Data wystawienia: 14.05.2026\n" +
                "Sprzedawca: Apple Inc."
        )

        val entities = extractor.extract(
            text = text,
            type = DocumentType.INVOICE,
            detectedLanguage = DetectedLanguage("de", DetectedLanguageConfidenceBand.HIGH)
        )

        assertEquals("de", entities.language)
    }

    @Test
    fun `medium confidence detected language fills only when heuristic is missing`() {
        val heuristicText = cleaner.cleanToDocumentText("Faktura VAT\nData wystawienia: 14.05.2026")
        val neutralText = cleaner.cleanToDocumentText("Reference document\nCase notes\nApproved")

        val heuristicEntities = extractor.extract(
            text = heuristicText,
            type = DocumentType.INVOICE,
            detectedLanguage = DetectedLanguage("de", DetectedLanguageConfidenceBand.MEDIUM)
        )
        val fallbackEntities = extractor.extract(
            text = neutralText,
            type = DocumentType.NOTE,
            detectedLanguage = DetectedLanguage("en", DetectedLanguageConfidenceBand.MEDIUM)
        )

        assertEquals("pl", heuristicEntities.language)
        assertEquals("en", fallbackEntities.language)
    }

    @Test
    fun `low confidence detected language keeps heuristic fallback`() {
        val text = cleaner.cleanToDocumentText("Rechnung\nVersicherung\nFinanzamt")

        val entities = extractor.extract(
            text = text,
            type = DocumentType.INVOICE,
            detectedLanguage = DetectedLanguage("pl", DetectedLanguageConfidenceBand.LOW)
        )

        assertEquals("de", entities.language)
    }

    @Test
    fun `should normalize ING issuer from OCR variants`() {
        val ocr = "ING-DiRo AG 60628 Fronkfurt orn Main\nSehr geehrter Kunde\nBank Konto"
        val text = cleaner.clean(ocr)
        val entities = extractor.extract(text, DocumentType.BANK)

        assertEquals("ING", entities.issuer)
    }

    @Test
    fun `should extract ING Umsatzdetails title from noisy transaction details`() {
        val text = cleaner.clean(
            "Dieser We WUU ING Die Bank und Du Umsatzdetails\n" +
                "Verwendungszweck Buchungstag Valuta Buchungstext\n" +
                "07-12.2020 07.12.2020 EN payment"
        )
        val entities = extractor.extract(text, DocumentType.BANK)

        assertEquals("ING", entities.issuer)
        assertEquals("Umsatzdetails", entities.documentTitle)
        assertEquals("2020-12-07", entities.date)
    }

    @Test
    fun `should extract FATCA CRS self certification title`() {
        val ocr = "Copy for ING\nSelf-certification for customers with international connections/FATCA/CRS\nTax residence"
        val text = cleaner.clean(ocr)
        val entities = extractor.extract(text, DocumentType.TAX)

        assertEquals("FATCA CRS Self-certification", entities.documentTitle)
    }

    @Test
    fun `should ignore birth date and refered text in noisy FATCA OCR`() {
        val ocr = javaClass.classLoader!!
            .getResource("document_intelligence/en_ing_fatca_crs_monitor_redacted.txt")!!
            .readText()
        val text = cleaner.clean(ocr)
        val entities = extractor.extract(text, DocumentType.TAX)

        assertEquals("ING", entities.issuer)
        assertEquals("FATCA CRS Self-certification", entities.documentTitle)
        assertEquals(null, entities.date)
        assertEquals(null, entities.documentNumber)
    }

    @Test
    fun `should prefer Polish issue-place date over registry and postal dates`() {
        val text = cleaner.clean(
            "w dniu 07-06-2024 r. do BIG InfoMonitor przekazana zostala informacja\n" +
                "Nadano w PP w dniu: 2024.07.01\n" +
                "Warszawa, 27 czerwca 2024 r."
        )

        val entities = extractor.extract(text, DocumentType.OFFICIAL_LETTER)

        assertEquals("2024-06-27", entities.date)
    }

    @Test
    fun `layout ranking should prefer top block issuer over later table-like company row`() {
        val text = documentText(
            line("ACME Energy GmbH", page = 0, block = 0, index = 0),
            line("Invoice no FV/12/2026", page = 0, block = 1, index = 1),
            line("Service Partner Sp. z o.o. 12 48,50 2026", page = 0, block = 8, index = 2),
            line("Total 123,45 EUR", page = 0, block = 8, index = 3)
        )

        val entities = extractor.extract(text, DocumentType.INVOICE)

        assertEquals("ACME Energy GmbH", entities.issuer)
    }

    @Test
    fun `issuer extraction ignores redacted sensitive address lines`() {
        val text = documentText(
            line("Zahnarztpraxis Dr. med. dent. Christoph T. Sliwowski", page = 0, block = 0, index = 0),
            line("Schlossstrasse REDACTED_ADDRESS", page = 0, block = 1, index = 1),
            line("REDACTED_PERSON", page = 0, block = 2, index = 2),
            line("Rechnung", page = 0, block = 3, index = 3),
            line("Rechnungsnummer: 5981", page = 0, block = 3, index = 4)
        )

        val entities = extractor.extract(text, DocumentType.INVOICE)

        assertEquals("Zahnarztpraxis Dr. med. dent. Christoph T. Sliwowski", entities.issuer)
    }

    @Test
    fun `issuer extraction prefers dental practice over patient recipient`() {
        val text = cleaner.clean(
            "Frau\n" +
                "Zahnarztpraxis Dr. med. dent. Christoph T. Sliwowski\n" +
                "Anna Musterfrau\n" +
                "Jean-Paul-Str. 3\n" +
                "Rechnung\n" +
                "Behandelte Person: Anna Musterfrau"
        )

        val entities = extractor.extract(text, DocumentType.INVOICE)

        assertEquals("Zahnarztpraxis Dr. med. dent. Christoph T. Sliwowski", entities.issuer)
    }

    @Test
    fun `issuer extraction prefers employment agency over postal header`() {
        val text = cleaner.clean(
            "Agentur fur Arbeit Dusseldorf, Grafenberger Allee 300, 40237 Dusseldorf\n" +
                "Deutsche Post\n" +
                "Vermittlungsvorschlag\n" +
                "Bankverbindung BA-Service-Haus Bundesbank"
        )

        val entities = extractor.extract(text, DocumentType.WORK)

        assertEquals("Agentur fur Arbeit", entities.issuer)
    }

    @Test
    fun `layout ranking should prefer labelled date in top block over later table date`() {
        val text = documentText(
            line("ACME Energy GmbH", page = 0, block = 0, index = 0),
            line("Invoice date: 14.05.2026", page = 0, block = 1, index = 1),
            line("Billing period 01.05.2026 31.05.2026 123,45 EUR", page = 0, block = 7, index = 2)
        )

        val entities = extractor.extract(text, DocumentType.INVOICE)

        assertEquals("2026-05-14", entities.date)
    }

    @Test
    fun `invoice date label should prefer following line over payment due date`() {
        val text = cleaner.clean(
            "Bitte zahlen Sie den Rechnungsbetrag bis spatestens zum 26.10.2024\n" +
                "Rechnungsdatum: Steuernummer: Faktor Anz. EUR\n" +
                "26.09.2024 DE270386720 1,8098 28"
        )

        val entities = extractor.extract(text, DocumentType.INVOICE)

        assertEquals("2024-09-26", entities.date)
    }

    @Test
    fun `should prefer Intaxo issuer over noisy service company fragment`() {
        val text = cleaner.clean(
            "ntaxo Firma Usugowa DEO REDACTED P87493018\n" +
                "Faktura REDACTED\n" +
                "Gotoka 08-08-2015"
        )

        val entities = extractor.extract(text, DocumentType.INVOICE)

        assertEquals("Intaxo", entities.issuer)
    }

    @Test
    fun `should normalize noisy housing administration issuer and compact date`() {
        val text = cleaner.clean(
            "Administraca Domow Mieszkainvch Net w Gorzew\n" +
                "noM 01.022023r, wynosza Eksploatacja i media\n" +
                "Konto bankowe"
        )

        val entities = extractor.extract(text, DocumentType.HOUSING_FEES)

        assertEquals("Administracja Domow Mieszkalnych", entities.issuer)
        assertEquals("2023-02-01", entities.date)
    }

    @Test
    fun `should normalize heavily distorted housing administration issuer`() {
        val variants = listOf(
            "aministracja donmow miokalnvch",
            "aministracja domow mieskalech"
        )

        variants.forEach { issuerLine ->
            val text = cleaner.clean(
                "$issuerLine\n" +
                    "ZAWIADOMIENIEO WYMIARZE OPLAT\n" +
                    "Eksploatacja i media"
            )

            val entities = extractor.extract(text, DocumentType.HOUSING_FEES)

            assertEquals("Failed for $issuerLine", "Administracja Domow Mieszkalnych", entities.issuer)
        }
    }

    @Test
    fun `should extract German warning fine issuer and title`() {
        val text = cleaner.clean(
            """
                LAND BRANDENBURG
                Zentrale Bußgeldstelle
                Verwarnung mit Anhörung
                Herr Max Muster
                Tatvorwurf: Geschwindigkeitsüberschreitung
                Bankverbindung DEUTSCHE BUNDESBANK
            """.trimIndent()
        )

        val entities = extractor.extract(text, DocumentType.OFFICIAL_LETTER)

        assertEquals("Zentrale Bussgeldstelle", entities.issuer)
        assertEquals("Verwarnung mit Anhorung", entities.documentTitle)
    }

    @Test
    fun `should extract German parking payment notice issuer and title`() {
        val text = cleaner.clean(
            """
                PARKRAUM SERVICE
                Zahlungsaufforderung
                Tatvorwurf: Parken ohne Parkscheibe
                Vertragsstrafe/Kontrollentgelt: 36,00 EUR
                Bankverbindung Sparkasse
            """.trimIndent()
        )

        val entities = extractor.extract(text, DocumentType.OFFICIAL_LETTER)

        assertEquals("Parkraum Service", entities.issuer)
        assertEquals("Zahlungsaufforderung", entities.documentTitle)
    }

    @Test
    fun `should extract postal authorization title from noisy monitor scan`() {
        val ocr = javaClass.classLoader!!
            .getResource("document_intelligence/pl_poczta_polska_authorization_monitor_redacted.txt")!!
            .readText()
        val text = cleaner.clean(ocr)
        val entities = extractor.extract(text, DocumentType.OFFICIAL_LETTER)

        assertEquals("Poczta Polska", entities.issuer)
        assertEquals("Pelnomocnictwo pocztowe", entities.documentTitle)
        assertEquals(null, entities.date)
    }

    @Test
    fun `should not use insurance field labels as document numbers`() {
        val text = cleaner.clean(
            "InterRisk TU S.A.\n" +
                "Wniosek/Polisa seria Dl-J/P nr 892179\n" +
                "Od 2021-08-24 godz. 00:00"
        )

        val entities = extractor.extract(text, DocumentType.INSURANCE)

        assertEquals("InterRisk", entities.issuer)
        assertEquals("2021-08-24", entities.date)
        assertEquals("892179", entities.documentNumber)
    }

    @Test
    fun `receipt issuer extraction blocks discount and tax labels by whole token`() {
        val blockedLabels = listOf(
            "RABAT",
            "NIP",
            "PARAGON FISKALNY",
            "P.T.U.",
            "SP.OP.A"
        )

        blockedLabels.forEach { label ->
            val text = cleaner.clean(
                """
                    $label
                    PARAGON FISKALNY
                    NIP 1234567890
                    SUMA PLN 18,90
                    KARTA 18,90
                    2026-05-29
                """.trimIndent()
            )

            val entities = extractor.extract(text, DocumentType.RECEIPT)

            assertEquals("Failed for $label", null, entities.issuer)
        }
    }

    @Test
    fun `receipt issuer extraction skips repeated discount labels and keeps store header`() {
        val text = cleaner.clean(
            """
                Sklep Firmowy 4F
                PARAGON FISKALNY
                RABAT
                Bluza 1.0 249,99
                RABAT
                Torba papierowa 1.0 1,50
                RABAT
                NIP 1234567890
                P.T.U. A 23%
                SUMA PLN 333,46
                KARTA 333,46
                2026-05-29
            """.trimIndent()
        )

        val entities = extractor.extract(text, DocumentType.RECEIPT)

        assertEquals("Sklep Firmowy 4F", entities.issuer)
    }

    @Test
    fun `receipt issuer blacklist does not use substring matching`() {
        val text = cleaner.clean(
            """
                Rabatex Market
                PARAGON FISKALNY
                SUMA PLN 18,90
            """.trimIndent()
        )

        val entities = extractor.extract(text, DocumentType.RECEIPT)

        assertEquals("Rabatex Market", entities.issuer)
    }

    @Test
    fun `should prefer payment notice date over later cash receipt date`() {
        val text = cleaner.clean(
            "Wplata na wezwanie nr 009129 data : 2016-08-12 " +
                "Dowod wplaty dnia 2016-08-16 r."
        )

        val entities = extractor.extract(text, DocumentType.INVOICE)

        assertEquals("2016-08-12", entities.date)
    }

    private fun documentText(vararg lines: OcrTextLine): OcrDocumentText {
        val raw = lines.joinToString("\n") { it.raw }
        val normalized = lines.joinToString(" ") { it.normalized }
        return OcrDocumentText(
            rawText = raw,
            extractionReady = raw.replace(Regex("[\\s\\n\\r]+"), " ").trim(),
            matchingReady = normalized,
            lines = lines.toList()
        )
    }

    private fun line(raw: String, page: Int, block: Int, index: Int): OcrTextLine =
        OcrTextLine(
            raw = raw,
            normalized = raw.lowercase(),
            pageIndex = page,
            blockIndex = block,
            lineIndex = index
        )
}
