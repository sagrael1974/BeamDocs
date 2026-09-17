package com.rafaelpaula.beamdocs.documents.domain.intelligence.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
