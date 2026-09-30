package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyEvaluator
import com.rafaelpaula.beamdocs.documents.domain.naming.extractors.IssuerFieldExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IssuerValueGuardTest {

    private val cleaner = TextCleaner()

    @Test
    fun `payment terms in Polish German and English are rejected`() {
        listOf(
            "Termin płatności: 14 dni",
            "Forma płatności: przelew",
            "Płatne w ciągu 30 dni",
            "Zapłata przelewem na rachunek",
            "Zahlbar innerhalb 14 Tagen ohne Abzug",
            "Zahlungsziel 30 Tage",
            "Zahlungsbedingungen: 2 % Skonto",
            "Fällig am 15.04.2024",
            "Payment terms: net 30",
            "Payable within 14 days",
            "Due on receipt",
            "NET30"
        ).forEach { value ->
            assertTrue(value, IssuerValueGuard.isPaymentTerm(value))
        }
    }

    @Test
    fun `issuer names that only resemble payment vocabulary stay valid`() {
        listOf(
            "Zahlungsverkehr Beam GmbH",
            "Przelewy24 Sp. z o.o.",
            "Internet 24 Service Ltd",
            "Duet Studio",
            "Biuro Rachunkowe Beam",
            "Payments Beam Ltd"
        ).forEach { value ->
            assertFalse(value, IssuerValueGuard.isPaymentTerm(value))
        }
    }

    @Test
    fun `page counters in eight languages are never issuers`() {
        listOf(
            "Page 1 of 1", "Strona 1 z 2", "Seite 1 von 1", "Page 1 sur 1", "Página 1 de 1",
            "Pagina 1 di 3", "Página 2 de 2", "Pagina 1 van 1"
        ).forEach { value ->
            assertTrue(value, IssuerValueGuard.isPageNumber(value))
        }
        listOf("Pagina Media", "Seite Eins GmbH", "Beam Labs GmbH").forEach { value ->
            assertFalse(value, IssuerValueGuard.isPageNumber(value))
        }
    }

    @Test
    fun `a recipient label is never an issuer`() {
        listOf("Nabywca", "Nabywca:", "Odbiorca", "Bill to:", "Empfänger", "Destinataire", "Cliente", "Klant")
            .forEach { value ->
                assertTrue(value, IssuerValueGuard.isRecipientLabel(value))
            }
        listOf("Kunde & Partner GmbH", "Client Services Ltd", "Beam Labs GmbH").forEach { value ->
            assertFalse(value, IssuerValueGuard.isRecipientLabel(value))
        }
    }

    @Test
    fun `both issuer extractors skip a recipient label`() {
        val text = cleaner.cleanToDocumentText("Faktura korygująca nr KOR/27/2026\nNABYWCA\nData wystawienia: 14.03.2026")

        assertNotEquals("NABYWCA", IssuerExtractor().extractWithoutOverrides(text))
        assertNotEquals("NABYWCA", IssuerFieldExtractor(PrivacySafetyEvaluator()).extract(text)?.value)
    }

    @Test
    fun `legacy issuer extractor skips a trailing page counter`() {
        val text = cleaner.cleanToDocumentText("KASSENBON\nVollkornbrot 1 x 4,20\nSUMME EUR 4,20\nSeite 1 von 1")

        assertEquals(null, IssuerExtractor().extractWithoutOverrides(text))
    }

    @Test
    fun `legacy issuer extractor skips a payment term header`() {
        val text = cleaner.cleanToDocumentText(
            """
            ZAHLBAR INNERHALB 14 TAGEN OHNE ABZUG
            Beam Labs GmbH
            """.trimIndent()
        )

        assertEquals("Beam Labs GmbH", IssuerExtractor().extractWithoutOverrides(text))
    }
}
