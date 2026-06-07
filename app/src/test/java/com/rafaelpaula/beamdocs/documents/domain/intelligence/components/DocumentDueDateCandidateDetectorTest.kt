package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DocumentDueDateCandidateDetectorTest {

    private val detector = DocumentDueDateCandidateDetector(OcrTextEntityReader.default())

    @Test
    fun `detects one strong payment due date`() {
        val result = detector.detect(
            """
                Faktura VAT nr FV/2026/06/01
                Data wystawienia: 2026-06-01
                Kwota do zaplaty: 150,00 PLN
                Termin platnosci: 15.06.2026
            """.trimIndent()
        )

        assertNotNull(result)
        assertEquals("2026-06-15", result!!.dueDate)
    }

    @Test
    fun `detects German pay by latest invoice date`() {
        val result = detector.detect(
            """
                Bitte bezahlen Sie die Rechnung bis spaetestens 26.10.2026.
                Gesamtbetrag: 134,56 EUR
            """.trimIndent()
        )

        assertNotNull(result)
        assertEquals("2026-10-26", result!!.dueDate)
    }

    @Test
    fun `detects due date one line below payment phrase`() {
        val result = detector.detect(
            """
                Prosimy o zaplate do
                26.10.2026
                Naleznosc do zaplaty: 134,56 PLN
            """.trimIndent()
        )

        assertNotNull(result)
        assertEquals("2026-10-26", result!!.dueDate)
    }

    @Test
    fun `detects accented French due date phrase`() {
        val result = detector.detect("Date d'\u00e9ch\u00e9ance\n13.03.2026\nFacture 134,56 EUR")

        assertNotNull(result)
        assertEquals("2026-03-13", result!!.dueDate)
    }

    @Test
    fun `detects net 30 from trusted invoice date`() {
        val result = detector.detect(
            """
                Invoice date: 2026-06-01
                Payment terms: net 30
                Total 134.56 EUR
            """.trimIndent()
        )

        assertNotNull(result)
        assertEquals("2026-07-01", result!!.dueDate)
        assertEquals("net 30", result.sourceText)
    }

    @Test
    fun `detects German netto days from trusted invoice date`() {
        val result = detector.detect(
            """
                Rechnungsdatum: 01.06.2026
                Zahlungsziel 14 Tage
                14 Tage netto
            """.trimIndent()
        )

        assertNull(result)
    }

    @Test
    fun `detects single German netto days from trusted invoice date`() {
        val result = detector.detect(
            """
                Rechnungsdatum: 01.06.2026
                14 Tage netto
            """.trimIndent()
        )

        assertNotNull(result)
        assertEquals("2026-06-15", result!!.dueDate)
    }

    @Test
    fun `detects German parking notice due term from notice date`() {
        val result = detector.detect(
            """
                PARKRAUM SERVICE
                Zahlungsaufforderung
                Datum: 03.06.2026
                Tatvorwurf: Parken ohne Parkscheibe
                Vertragsstrafe/Kontrollentgelt: 36,00 EUR
                zahlbar innerhalb 7 Tagen
            """.trimIndent()
        )

        assertNotNull(result)
        assertEquals("2026-06-10", result!!.dueDate)
        assertEquals("zahlbar innerhalb 7 tagen", result.sourceText)
    }

    @Test
    fun `does not infer German warning due date from delivery-relative access phrase`() {
        val result = detector.detect(
            """
                Zentrale Bußgeldstelle
                Verwarnung mit Anhörung
                Datum: 13.05.2026
                Verwarnungsgeld von 40,00 EUR
                Bitte bezahlen Sie diesen Betrag vollständig innerhalb einer Woche nach Zugang dieses Schreibens.
            """.trimIndent()
        )

        assertNull(result)
    }

    @Test
    fun `detects Polish relative due term from trusted issue date`() {
        val result = detector.detect(
            """
                Data wystawienia: 2026-06-01
                Platne w ciagu 7 dni
            """.trimIndent()
        )

        assertNotNull(result)
        assertEquals("2026-06-08", result!!.dueDate)
    }

    @Test
    fun `detects Dutch relative due term from trusted issue date parameter`() {
        val result = detector.detect(
            rawText = "Betalingsvoorwaarden: binnen 14 dagen",
            documentIssueDateIso = "2026-06-01"
        )

        assertNotNull(result)
        assertEquals("2026-06-15", result!!.dueDate)
    }

    @Test
    fun `does not suggest net term without trusted base date`() {
        val result = detector.detect(
            """
                Payment terms: net 30
                Total 134.56 EUR
            """.trimIndent()
        )

        assertNull(result)
    }

    @Test
    fun `does not use rejected base date labels for net term`() {
        val result = detector.detect(
            """
                Service date: 2026-06-01
                Payment terms: net 30
                Delivery date: 2026-06-03
            """.trimIndent()
        )

        assertNull(result)
    }

    @Test
    fun `concrete due date wins over net term`() {
        val result = detector.detect(
            """
                Invoice date: 2026-06-01
                Payment terms: net 30
                Payment due: 2026-06-20
            """.trimIndent()
        )

        assertNotNull(result)
        assertEquals("2026-06-20", result!!.dueDate)
    }

    @Test
    fun `does not suggest when multiple relative terms compete`() {
        val result = detector.detect(
            """
                Invoice date: 2026-06-01
                Payment terms: net 30
                Due within 14 days
            """.trimIndent()
        )

        assertNull(result)
    }

    @Test
    fun `does not suggest when multiple trusted base dates compete`() {
        val result = detector.detect(
            """
                Invoice date: 2026-06-01
                Date issued: 2026-06-02
                Payment terms: net 30
            """.trimIndent()
        )

        assertNull(result)
    }

    @Test
    fun `does not suggest when multiple strong due dates compete`() {
        val result = detector.detect(
            """
                Payment due: 2026-06-15
                Pay by: 2026-06-20
                Total 100.00 EUR
            """.trimIndent()
        )

        assertNull(result)
    }

    @Test
    fun `does not suggest issue date only`() {
        val result = detector.detect(
            """
                Invoice no 2026/06/01
                Invoice date: 2026-06-01
                Total 100.00 EUR
            """.trimIndent()
        )

        assertNull(result)
    }

    @Test
    fun `does not suggest weak unlabeled date`() {
        val result = detector.detect(
            """
                Scan notes
                Meeting happened on 2026-06-15
                Some amount 100.00 EUR
            """.trimIndent()
        )

        assertNull(result)
    }
}
