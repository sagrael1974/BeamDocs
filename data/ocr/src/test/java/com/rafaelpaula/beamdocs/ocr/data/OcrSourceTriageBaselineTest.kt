package com.rafaelpaula.beamdocs.ocr.data

import com.rafaelpaula.beamdocs.core.ocr.OcrExtractionSource
import com.rafaelpaula.beamdocs.core.ocr.OcrSourceFallbackReason
import com.rafaelpaula.beamdocs.core.ocr.OcrSourceTriagePolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * What native-text triage does before Slice 16c (design plan §3, 16b). These cases are evidence
 * of the current contract, including behaviour 16c replaces: one rejected page sends every page
 * to bitmap OCR, and a short document rejects pages that pass on their own. They are not the
 * target. All text is synthetic.
 */
class OcrSourceTriageBaselineTest {

    @Test
    fun `forty accepted native pages all stay native`() {
        val report = OcrSourceTriagePolicy.evaluateNativeText(List(40) { nativePage(it) })

        assertEquals(OcrExtractionSource.NATIVE_PDF_TEXT, report.selectedSource)
        assertEquals(40, report.pageDecisions.count { it.selectedSource == OcrExtractionSource.NATIVE_PDF_TEXT })
    }

    @Test
    fun `one empty page at index 59 of 80 sends all 80 pages to OCR`() {
        val report = OcrSourceTriagePolicy.evaluateNativeText(List(80) { if (it == 59) "" else nativePage(it) })

        assertEquals(OcrExtractionSource.OCR, report.selectedSource)
        assertEquals(OcrSourceFallbackReason.NATIVE_TEXT_PAGE_TOO_SHORT, report.fallbackReason)
        assertEquals(80, report.pageDecisions.size)
        assertTrue(
            report.pageDecisions.all {
                it.selectedSource == OcrExtractionSource.OCR &&
                    it.reason == OcrSourceFallbackReason.NATIVE_TEXT_PAGE_TOO_SHORT
            }
        )
    }

    @Test
    fun `a blank middle page discards the native text of both neighbours`() {
        val report = OcrSourceTriagePolicy.evaluateNativeText(listOf(nativePage(0), "", nativePage(2)))

        assertEquals(OcrExtractionSource.OCR, report.selectedSource)
        assertEquals(listOf(0, 1, 2), report.pageDecisions.filter { it.selectedSource == OcrExtractionSource.OCR }.map { it.pageIndex })
    }

    @Test
    fun `a page with a heading only is rejected like an empty one`() {
        val report = OcrSourceTriagePolicy.evaluateNativeText(listOf(nativePage(0), "Anlage 2"))

        assertEquals(OcrExtractionSource.OCR, report.selectedSource)
        assertEquals(OcrSourceFallbackReason.NATIVE_TEXT_PAGE_TOO_SHORT, report.fallbackReason)
    }

    @Test
    fun `pages that pass alone are all rejected when the document is short`() {
        // 25 letters and 3 words each: every page passes, the 75-letter document does not.
        val pages = listOf(
            "Rechnung Kundennummer Datum",
            "Postfach Beitragskonto Jahr",
            "Vertrag Zahlungsweise Monat"
        )

        val report = OcrSourceTriagePolicy.evaluateNativeText(pages)

        assertEquals(OcrExtractionSource.OCR, report.selectedSource)
        assertEquals(OcrSourceFallbackReason.NATIVE_TEXT_DOCUMENT_TOO_SHORT, report.fallbackReason)
        assertTrue(report.pageDecisions.all { it.selectedSource == OcrExtractionSource.OCR })
    }

    @Test
    fun `legitimate text in the app languages, maths, markers and other scripts is accepted`() {
        LegitimateSamples.forEach { (name, sample) ->
            val report = OcrSourceTriagePolicy.evaluateNativeText(listOf("$sample $sample"))

            assertEquals(name, OcrExtractionSource.NATIVE_PDF_TEXT, report.selectedSource)
        }
    }

    @Test
    fun `native text with symbols where letters belong is accepted today`() {
        val damaged = "Postfach 12 34 56, 80000 M¸nchen. Gl‰ubiger-Nummer DE00 TEST 0000. " +
            "Vorst‰nde und Aufsichtsrat der Beispiel AG, D‹SSELDORF. <===[CONTROL::NEWPAGE00H]===>"

        val report = OcrSourceTriagePolicy.evaluateNativeText(listOf(damaged))

        assertEquals(OcrExtractionSource.NATIVE_PDF_TEXT, report.selectedSource)
    }

    private fun nativePage(index: Int): String =
        "Seite ${index + 1} Rechnung Kundennummer Zahlungsziel Betrag Bankverbindung"

    private companion object {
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
            "combining" to "Café Zürich São Paulo written with combining accents in a plain paragraph.",
            "cyrillic-greek-cjk" to "Счёт на оплату № 17 от 12 сентября 2026 года. Τιμολόγιο αριθμός 17, Αθήνα. 請求書 番号 17 東京都"
        )
    }
}
