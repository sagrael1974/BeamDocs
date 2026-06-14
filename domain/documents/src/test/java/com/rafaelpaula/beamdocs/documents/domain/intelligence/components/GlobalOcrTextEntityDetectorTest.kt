package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntityScope
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntitySpan
import com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextEntityType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlobalOcrTextEntityDetectorTest {

    private val formatter = OcrTextLayoutFormatter()
    private val detector = GlobalOcrTextEntityDetector()

    @Test
    fun `detects baseline global entities with stable offsets`() {
        val layout = formatter.format(
            """
                Invoice no: FV/2026/05/001
                Date: 2026-05-27
                Total: 1 234,56 EUR
                IBAN PL61 1090 1014 0000 0712 1981 2874
                Email billing@example.com
                Phone +48 600 700 800
                www.example.com/pay
            """.trimIndent()
        )

        val spans = detector.detect(layout)

        assertDetected(layout.plainText, spans, OcrTextEntityType.REFERENCE, "FV/2026/05/001")
        assertDetected(layout.plainText, spans, OcrTextEntityType.DATE, "2026-05-27")
        assertDetected(layout.plainText, spans, OcrTextEntityType.AMOUNT, "1 234,56 EUR")
        assertDetected(layout.plainText, spans, OcrTextEntityType.IBAN, "PL61 1090 1014 0000 0712 1981 2874")
        assertDetected(layout.plainText, spans, OcrTextEntityType.EMAIL, "billing@example.com")
        assertDetected(layout.plainText, spans, OcrTextEntityType.PHONE, "+48 600 700 800")
        assertDetected(layout.plainText, spans, OcrTextEntityType.URL, "www.example.com/pay")
        assertTrue(spans.all { it.scope == OcrTextEntityScope.GLOBAL })
    }

    @Test
    fun `detects European date and zloty amount`() {
        val layout = formatter.format("Data: 27.05.2026\nRazem 999,00 zł")

        val spans = detector.detect(layout)

        assertDetected(layout.plainText, spans, OcrTextEntityType.DATE, "27.05.2026")
        assertDetected(layout.plainText, spans, OcrTextEntityType.AMOUNT, "999,00 zł")
    }

    @Test
    fun `does not treat meter and building numbers as phone numbers`() {
        val layout = formatter.format(
            """
                Centralne ogrzewanie 9283114
                Nr licznika 5983161
                ident: 150510802 Nr. bud: 5175
            """.trimIndent()
        )

        val spans = detector.detect(layout)

        assertTrue(spans.none { it.type == OcrTextEntityType.PHONE })
        assertTrue(spans.none { it.type == OcrTextEntityType.REFERENCE })
    }

    @Test
    fun `keeps phone detection conservative without a plus sign`() {
        val layout = formatter.format("Telefon: 600 700 800\nNr licznika 5983161")

        val spans = detector.detect(layout)

        assertDetected(layout.plainText, spans, OcrTextEntityType.PHONE, "600 700 800")
        assertTrue(
            spans.none {
                it.type == OcrTextEntityType.PHONE &&
                    layout.plainText.substring(it.startOffset, it.endOffset) == "5983161"
            }
        )
    }

    @Test
    fun `detects OCR-confused German IBAN candidates`() {
        val layout = formatter.format(
            """
                IBAN DE12 5001 0517 5433 5989 49
                Upload DEG9 Z001 1110 51009050 37
            """.trimIndent()
        )

        val spans = detector.detect(layout)

        val ibans = spans
            .filter { it.type == OcrTextEntityType.IBAN }
            .map { layout.plainText.substring(it.startOffset, it.endOffset) }

        assertTrue(ibans.contains("DE12 5001 0517 5433 5989 49"))
        assertTrue(ibans.contains("DEG9 Z001 1110 51009050 37"))
    }

    @Test
    fun `does not highlight dense table dates`() {
        val layout = formatter.format(
            """
                Rozliczenie zuzycia mediow na dzien: 2016-12-31
                data 2016-01-12 2015-12-31 Stan poprzedni
                Stan aktualny (m3) 2016-07-31 2016-01-11 2016-07-31 Koszty
                nie pozniej niz do 25.08.2017 roku
            """.trimIndent()
        )

        val spans = detector.detect(layout)
        val detectedDates = spans
            .filter { it.type == OcrTextEntityType.DATE }
            .map { layout.plainText.substring(it.startOffset, it.endOffset) }

        assertTrue(detectedDates.contains("2016-12-31"))
        assertTrue(detectedDates.contains("25.08.2017"))
        assertTrue(detectedDates.none { it == "2016-01-12" || it == "2015-12-31" })
        assertTrue(detectedDates.none { it == "2016-07-31" || it == "2016-01-11" })
    }

    @Test
    fun `registry combines global and country specific detector slots`() {
        val layout = formatter.format("NIP 123-456-78-90\nTotal 10.00 EUR")
        val registry = OcrTextEntityDetectorRegistry(
            globalDetectors = listOf(detector),
            countrySpecificDetectors = mapOf("PL" to listOf(FakePolishDetector()))
        )

        val spans = registry.detect(layout, countryCode = "pl")

        assertDetected(layout.plainText, spans, OcrTextEntityType.AMOUNT, "10.00 EUR")
        assertDetected(layout.plainText, spans, OcrTextEntityType.REFERENCE, "123-456-78-90")
    }

    @Test
    fun `polish detector finds bank account number near account context`() {
        val layout = formatter.format(
            "Wymieniona kwote nalezy przekazac na rachunek bankowy nr: 19 14401101 40003 99026028695"
        )

        val spans = PolishOcrTextEntityDetector().detect(layout)

        assertDetected(layout.plainText, spans, OcrTextEntityType.BANK_ACCOUNT, "19 14401101 40003 99026028695")
        assertTrue(spans.all { it.scope == OcrTextEntityScope.COUNTRY_SPECIFIC })
    }

    @Test
    fun `polish detector ignores bank-shaped numbers without account context`() {
        val layout = formatter.format("Dane techniczne 19 14401101 40003 99026028695 oraz odczyt 201000")

        val spans = PolishOcrTextEntityDetector().detect(layout)

        assertTrue(spans.none { it.type == OcrTextEntityType.BANK_ACCOUNT })
    }

    @Test
    fun `registry can combine global entities with polish bank accounts`() {
        val layout = formatter.format(
            """
                Kwota zobowiazania 746,12 PLN
                rachunek bankowy nr: 19 14401101 40003 99026028695
            """.trimIndent()
        )
        val registry = OcrTextEntityDetectorRegistry(
            globalDetectors = listOf(detector),
            countrySpecificDetectors = mapOf("PL" to listOf(PolishOcrTextEntityDetector()))
        )

        val spans = registry.detect(layout, countryCode = "pl")

        assertDetected(layout.plainText, spans, OcrTextEntityType.AMOUNT, "746,12 PLN")
        assertDetected(layout.plainText, spans, OcrTextEntityType.BANK_ACCOUNT, "19 14401101 40003 99026028695")
    }

    @Test
    fun `does not emit overlapping spans`() {
        val layout = formatter.format("Invoice no: 2026-05-27")

        val spans = detector.detect(layout)

        assertEquals(1, spans.count { it.startOffset == layout.plainText.indexOf("2026-05-27") })
    }

    private fun assertDetected(
        text: String,
        spans: List<OcrTextEntitySpan>,
        type: OcrTextEntityType,
        expected: String
    ) {
        val detectedValues = spans
            .filter { it.type == type }
            .map { text.substring(it.startOffset, it.endOffset) }

        assertTrue(
            "Expected $type to contain <$expected>, got $detectedValues",
            detectedValues.contains(expected)
        )
    }

    private class FakePolishDetector : OcrTextEntityDetector {
        override val scope = OcrTextEntityScope.COUNTRY_SPECIFIC

        override fun detect(layout: com.rafaelpaula.beamdocs.documents.domain.intelligence.OcrTextLayout): List<OcrTextEntitySpan> {
            val start = layout.plainText.indexOf("123-456-78-90")
            return listOf(
                OcrTextEntitySpan(
                    type = OcrTextEntityType.REFERENCE,
                    startOffset = start,
                    endOffset = start + "123-456-78-90".length,
                    scope = scope
                )
            )
        }
    }
}
