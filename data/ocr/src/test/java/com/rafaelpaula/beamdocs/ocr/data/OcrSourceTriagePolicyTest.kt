package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.core.ocr.OcrDocumentSource
import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionSource
import com.rafaelpaula.beamdocs.core.ocr.OcrSourceFallbackReason
import com.rafaelpaula.beamdocs.core.ocr.OcrSourceTriagePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Per-page native text triage (design plan §3, Slice 16c). All text is synthetic. */
class OcrSourceTriagePolicyTest {

    @Test
    fun `accepts meaningful native pdf text before OCR`() {
        val report = OcrSourceTriagePolicy.evaluateNativeText(
            listOf(
                """
                    Invoice FV/123/2026
                    Seller ACME Energy GmbH
                    Invoice date 14.05.2026
                    Total due 123,45 EUR
                    Bank transfer reference 123456
                """.trimIndent()
            )
        )

        assertTrue(report.nativeTextAttempted)
        assertEquals(OcrDocumentSource.NATIVE_PDF_TEXT, report.selectedSource)
        assertNull(report.fallbackReason)
        assertEquals(OcrExtractionSource.NATIVE_PDF_TEXT, report.pageDecisions.single().selectedSource)
        assertEquals(OcrSourceFallbackReason.NATIVE_TEXT_ACCEPTED, report.pageDecisions.single().reason)
    }

    @Test
    fun `a page without a text layer sends only itself to OCR`() {
        val report = OcrSourceTriagePolicy.evaluateNativeText(
            listOf(
                """
                    Insurance policy
                    InterRisk policy number 892179
                    Valid from 2021-08-24
                    Premium total 451,20 PLN
                """.trimIndent(),
                ""
            )
        )

        assertEquals(OcrDocumentSource.MIXED, report.selectedSource)
        assertEquals(OcrSourceFallbackReason.NATIVE_TEXT_PAGE_TOO_SHORT, report.fallbackReason)
        assertEquals(
            listOf(OcrExtractionSource.NATIVE_PDF_TEXT, OcrExtractionSource.OCR),
            report.pageDecisions.map { it.selectedSource }
        )
        assertEquals(1, report.nativeTextPageCount)
        assertEquals(1, report.bitmapOcrPageCount)
    }

    @Test
    fun `a blank middle page keeps the native text of both neighbours`() {
        val report = OcrSourceTriagePolicy.evaluateNativeText(listOf(nativePage(0), "", nativePage(2)))

        assertEquals(listOf(1), report.pageDecisions.filter { it.selectedSource == OcrExtractionSource.OCR }.map { it.pageIndex })
        assertEquals(listOf(0, 2), report.pageDecisions.filter { it.selectedSource == OcrExtractionSource.NATIVE_PDF_TEXT }.map { it.pageIndex })
    }

    @Test
    fun `one empty page at index 59 of 80 leaves the other 79 pages native`() {
        val report = OcrSourceTriagePolicy.evaluateNativeText(List(80) { if (it == 59) "" else nativePage(it) })

        assertEquals(79, report.nativeTextPageCount)
        assertEquals(listOf(59), report.pageDecisions.filter { it.selectedSource == OcrExtractionSource.OCR }.map { it.pageIndex })
        assertEquals(OcrSourceFallbackReason.NATIVE_TEXT_PAGE_TOO_SHORT, report.pageDecisions[59].reason)
    }

    @Test
    fun `a page with a heading only is rejected on its own`() {
        val report = OcrSourceTriagePolicy.evaluateNativeText(listOf(nativePage(0), "Anlage 2"))

        assertEquals(OcrExtractionSource.NATIVE_PDF_TEXT, report.pageDecisions[0].selectedSource)
        assertEquals(OcrExtractionSource.OCR, report.pageDecisions[1].selectedSource)
        assertEquals(OcrSourceFallbackReason.NATIVE_TEXT_PAGE_TOO_SHORT, report.pageDecisions[1].reason)
    }

    @Test
    fun `pages that pass on their own stay native when the document is short`() {
        // 25 letters and 3 words each: every page passes; the 75-letter document is short but correct.
        val pages = listOf(
            "Rechnung Kundennummer Datum",
            "Postfach Beitragskonto Jahr",
            "Vertrag Zahlungsweise Monat"
        )

        val report = OcrSourceTriagePolicy.evaluateNativeText(pages)

        assertEquals(OcrDocumentSource.NATIVE_PDF_TEXT, report.selectedSource)
        assertNull(report.fallbackReason)
        assertEquals(3, report.nativeTextPageCount)
    }

    @Test
    fun `rejects a very short native fragment so OCR can run`() {
        val report = OcrSourceTriagePolicy.evaluateNativeText(listOf("Invoice"))

        assertEquals(OcrDocumentSource.OCR, report.selectedSource)
        assertEquals(OcrSourceFallbackReason.NATIVE_TEXT_PAGE_TOO_SHORT, report.fallbackReason)
    }

    @Test
    fun `reports native unavailable without attempting native extraction`() {
        val report = OcrSourceTriagePolicy.nativeUnavailable(pageCount = 3)

        assertFalse(report.nativeTextAttempted)
        assertEquals(OcrDocumentSource.OCR, report.selectedSource)
        assertEquals(OcrSourceFallbackReason.NATIVE_TEXT_UNAVAILABLE, report.fallbackReason)
        assertEquals(3, report.bitmapOcrPageCount)
    }

    @Test
    fun `an empty document has no page to decide`() {
        val report = OcrSourceTriagePolicy.evaluateNativeText(emptyList())

        assertEquals(OcrSourceFallbackReason.NATIVE_TEXT_EMPTY_DOCUMENT, report.fallbackReason)
        assertTrue(report.pageDecisions.isEmpty())
    }

    @Test
    fun `legitimate text in the app languages, maths, markers and other scripts is accepted`() {
        LegitimateSamples.forEach { (name, sample) ->
            val report = OcrSourceTriagePolicy.evaluateNativeText(listOf("$sample $sample"))

            assertEquals(name, OcrDocumentSource.NATIVE_PDF_TEXT, report.selectedSource)
        }
    }

    @Test
    fun `native text with symbols where letters belong is suspect encoding and goes to OCR`() {
        val report = OcrSourceTriagePolicy.evaluateNativeText(listOf(nativePage(0), CodePageDamage, nativePage(2)))

        assertEquals(OcrDocumentSource.MIXED, report.selectedSource)
        assertEquals(OcrSourceFallbackReason.NATIVE_TEXT_ENCODING_SUSPECT, report.pageDecisions[1].reason)
        assertEquals(OcrExtractionSource.OCR, report.pageDecisions[1].selectedSource)
        assertEquals(listOf(0, 2), report.pageDecisions.filter { it.selectedSource == OcrExtractionSource.NATIVE_PDF_TEXT }.map { it.pageIndex })
        assertEquals(1, report.encodingSuspectPageCount)
    }

    @Test
    fun `each reproducible kind of repeated damage is suspect`() {
        DamagedSamples.forEach { (name, sample) ->
            val report = OcrSourceTriagePolicy.evaluateNativeText(listOf(sample))

            assertEquals(name, OcrSourceFallbackReason.NATIVE_TEXT_ENCODING_SUSPECT, report.pageDecisions.single().reason)
        }
    }

    @Test
    fun `a single damaged word is not evidence`() {
        val page = "Rechnung der E•Trade Bank, Kundennummer 4711, Betrag 45,00 EUR, zahlbar bis Freitag."

        val report = OcrSourceTriagePolicy.evaluateNativeText(listOf(page))

        assertEquals(OcrSourceFallbackReason.NATIVE_TEXT_ACCEPTED, report.pageDecisions.single().reason)
    }

    @Test
    fun `three damaged words spread over a long page stay under the density threshold`() {
        // 3 damaged words in 400 words: under one per 100 words. 300 words would already be suspect.
        val filler = List(397) { "Vertragsbedingung" }.joinToString(" ")

        val sparse = OcrSourceTriagePolicy.evaluateNativeText(listOf("$filler M¸nchen Gl‰ubiger Vorst‰nde"))
        val dense = OcrSourceTriagePolicy.evaluateNativeText(
            listOf(List(297) { "Vertragsbedingung" }.joinToString(" ") + " M¸nchen Gl‰ubiger Vorst‰nde")
        )

        assertEquals(OcrSourceFallbackReason.NATIVE_TEXT_ACCEPTED, sparse.pageDecisions.single().reason)
        assertEquals(OcrSourceFallbackReason.NATIVE_TEXT_ENCODING_SUSPECT, dense.pageDecisions.single().reason)
    }

    @Test
    fun `an OCR candidate replaces suspect native text only when it passes the same page rules`() {
        val repaired = "Postfach 12 34 56, 80000 München. Gläubiger-Nummer DE00 TEST 0000. " +
            "Vorstände und Aufsichtsrat der Beispiel AG, DÜSSELDORF."

        assertTrue(OcrSourceTriagePolicy.acceptsEncodingSuspectReplacement(repaired))
        assertFalse(OcrSourceTriagePolicy.acceptsEncodingSuspectReplacement(CodePageDamage))
        assertFalse(OcrSourceTriagePolicy.acceptsEncodingSuspectReplacement(""))
        assertFalse(OcrSourceTriagePolicy.acceptsEncodingSuspectReplacement("Anlage 2"))
    }

    private fun nativePage(index: Int): String =
        "Seite ${index + 1} Rechnung Kundennummer Zahlungsziel Betrag Bankverbindung"

    private companion object {
        /** A wrong single-byte code page for umlauts, as characterized in Slice 16b, with a literal marker. */
        const val CodePageDamage = "Postfach 12 34 56, 80000 M¸nchen. Gl‰ubiger-Nummer DE00 TEST 0000. " +
            "Vorst‰nde und Aufsichtsrat der Beispiel AG, D‹SSELDORF. <===[CONTROL::NEWPAGE00H]===>"

        val DamagedSamples = listOf(
            "code page for umlauts" to CodePageDamage,
            "utf-8 read as windows-1252" to "Rechnung fÃ¼r MÃ¼ller & SÃ¶hne GmbH, DÃ¼sseldorf. StÃ¼ck 3, Betrag 45,00 EUR.",
            "windows-1250 read as windows-1252" to "Termin p³atnoœci up³ywa jutro, kwota nale¿noœci 45 z³oty dla d³u¿nika.",
            "replacement characters" to "Rechnung f�r M�ller, Gl�ubiger in D�sseldorf, Betrag 45,00 EUR."
        )

        val LegitimateSamples = listOf(
            "pl" to "Faktura VAT numer 12/2026 dla Łódź, ulica Żółkiewskiego 5, termin płatności w piątek.",
            "de" to "Rechnung für Müller & Söhne GmbH, Straße 12, Düsseldorf. Größe: 3 Stück, Betrag 45,00 €.",
            "en" to "Invoice for Acme Ltd, 12 High Street, London. Amount due £45.00 by 1 October 2026.",
            "es" to "Factura de García Peña, calle Añón 3, Logroño. Importe: 45,00 € antes del miércoles.",
            "fr" to "Facture pour Société Générale, 12 rue de l’Église, Besançon. Montant dû : 45,00 €.",
            "it" to "Fattura per Città di Forlì, via Libertà 7. Importo: 45,00 €, perché è già scaduta.",
            "nl" to "Factuur voor Bakkerij De Vries, Coöperatie België, Rijksstraat 8. Bedrag € 45,00 vóór vrijdag.",
            "pt" to "Fatura para São João Ltda., Rua da Conceição 9, Évora. Valor: 45,00 € até sexta-feira.",
            "maths" to "Wartość 5 ‰ oraz 12 ÷ 4 = 3, x² + y² ≤ r², pH ≈ 7,4; Pﬂicht; ID DE34-OVA-0000; v2.0.1-rc.",
            "markers" to "The manual shows the print token <===[CONTROL::NEWPAGE00H]===> as a literal example here.",
            "combining" to "Café Zürich São Paulo written with combining accents in a plain paragraph.",
            "cyrillic-greek-cjk" to "Счёт на оплату № 17 от 12 сентября 2026 года. Τιμολόγιο αριθμός 17, Αθήνα. 請求書 番号 17 東京都",
            "gender forms" to "Liebe Lehrer:innen und Schüler*innen, bitte informieren Sie Kolleg/innen bis Freitag.",
            "urls and paths" to "Siehe https://example.org/ä-seite?x=1&y=2, user@example.com oder C:\\Daten\\Rechnungen.",
            "paired quotes" to "ООО«Ромашка» заключило договор с ЗАО«Вектор», а „Beispiel“ GmbH bestätigte «Zahlung».",
            "apostrophes" to "Rock´n´Roll im O’Neill’s Pub, geht´s heute? L’hôtel d’Artagnan, rock‘n‘roll.",
            "catalan middle dot" to "El Col·legi d’Advocats i la paral·lela intel·ligència de Barcelona.",
            "japanese punctuation" to "東京都、大阪府 「請求書」・ジョン・スミス様。 お支払い期限は、金曜日です。 番号「17」",
            "chemistry and units" to "H₂O und CO₂-Ausstoß, Fläche 12 m², Temperatur 21 °C, ½ Liter Wasser täglich.",
            "private use" to "Firmenlogo${Char(0xE000)}Zeichen und Symbol ${Char(0xF8FF)} im Briefkopf der Rechnung."
        )
    }
}
