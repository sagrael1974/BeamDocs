package com.rafaelpaula.beamdocs.documents.domain.naming

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacySafetyEvaluatorTest {

    private val evaluator = PrivacySafetyEvaluator()

    @Test
    fun `safe issuer evaluates to high privacy`() {
        val result = evaluator.evaluate("BNP PARIBAS", PrivacySafetyEvaluator.FIELD_ISSUER)

        assertEquals(PrivacySafetyBand.HIGH, result.privacySafety.band)
        assertTrue(result.forbiddenCategories.isEmpty())
        assertTrue(evaluator.isSafeForPrivateName("BNP PARIBAS", PrivacySafetyEvaluator.FIELD_ISSUER))
    }

    @Test
    fun `person-like issuer is medium suppression candidate not low global ban`() {
        val result = evaluator.evaluate("Anna Kowalska", PrivacySafetyEvaluator.FIELD_ISSUER)

        assertEquals(PrivacySafetyBand.MEDIUM, result.privacySafety.band)
        assertEquals(setOf(ForbiddenNameCategory.PERSON_NAME), result.forbiddenCategories)
        assertFalse(evaluator.isSafeForPrivateName("Anna Kowalska", PrivacySafetyEvaluator.FIELD_ISSUER))
    }

    @Test
    fun `institution-looking issuer is not treated as person name`() {
        val result = evaluator.evaluate("Anna Kowalska Med", PrivacySafetyEvaluator.FIELD_ISSUER)

        assertEquals(PrivacySafetyBand.HIGH, result.privacySafety.band)
        assertTrue(result.forbiddenCategories.isEmpty())
    }

    @Test
    fun `person names that merely contain an institution marker stay person names`() {
        listOf("Agata Nowak", "Barbara Kowalska", "Magdalena Sparks", "Slawomir Nowak", "Medard Kowal", "Inca Ruiz")
            .forEach { name ->
                val result = evaluator.evaluate(name, PrivacySafetyEvaluator.FIELD_ISSUER)

                assertEquals("Failed for $name", setOf(ForbiddenNameCategory.PERSON_NAME), result.forbiddenCategories)
            }
    }

    @Test
    fun `public bodies and companies in eight languages are not person names`() {
        listOf(
            "Testbury City Council",
            "Stadtverwaltung Neufeld",
            "Mairie de Villeneuve",
            "Comune di Villanova",
            "Gemeente Nieuwveld",
            "Ayuntamiento de Villanueva",
            "Câmara Municipal Vila",
            "Gmina Nowe Pole",
            "Energia Nova",
            "Solvane Media",
            "Stadtwerke Neufeld",
            "Finanzamt Neufeld",
            "Kowalski Sp. z o.o.",
            "Acme S.A."
        ).forEach { name ->
            val result = evaluator.evaluate(name, PrivacySafetyEvaluator.FIELD_ISSUER)

            assertEquals("Failed for $name", PrivacySafetyBand.HIGH, result.privacySafety.band)
        }
    }

    @Test
    fun `institution phrase with short reference is not treated as long identifier`() {
        val result = evaluator.evaluate(
            "Zarzad Komunikacji Miejskiej 009129",
            PrivacySafetyEvaluator.FIELD_ISSUER
        )

        assertEquals(PrivacySafetyBand.HIGH, result.privacySafety.band)
        assertFalse(result.forbiddenCategories.contains(ForbiddenNameCategory.LONG_IDENTIFIER))
    }

    @Test
    fun `iban and account-like values evaluate to low privacy`() {
        val result = evaluator.evaluate("IBAN DE12 5001 0517 5433 5989 49", PrivacySafetyEvaluator.FIELD_TITLE)

        assertEquals(PrivacySafetyBand.LOW, result.privacySafety.band)
        assertTrue(result.forbiddenCategories.contains(ForbiddenNameCategory.IBAN))
        assertTrue(result.forbiddenCategories.contains(ForbiddenNameCategory.ACCOUNT_NUMBER))
    }

    @Test
    fun `amounts evaluate to low privacy and are never private-name safe`() {
        val result = evaluator.evaluate("999.00 EUR", PrivacySafetyEvaluator.FIELD_TITLE)

        assertEquals(PrivacySafetyBand.LOW, result.privacySafety.band)
        assertEquals(setOf(ForbiddenNameCategory.AMOUNT), result.forbiddenCategories)
        assertFalse(evaluator.isSafeForPrivateName("999.00 EUR", PrivacySafetyEvaluator.FIELD_TITLE))
    }

    @Test
    fun `dates are not mistaken for amounts`() {
        listOf("2026-08-23", "23.08.2026", "23/08/2026").forEach { date ->
            val result = evaluator.evaluate(date, PrivacySafetyEvaluator.FIELD_DOCUMENT_DATE)

            assertEquals(PrivacySafetyBand.HIGH, result.privacySafety.band)
            assertFalse(result.forbiddenCategories.contains(ForbiddenNameCategory.AMOUNT))
        }
    }

    @Test
    fun `public and document reference numbers do not become account numbers across tokens`() {
        listOf(
            "Infolinia 800 123 456",
            "Faktura FV/2026/000123",
            "Polisa POL-2026-001234"
        ).forEach { value ->
            val result = evaluator.evaluate(value, PrivacySafetyEvaluator.FIELD_DOCUMENT_NUMBER)

            assertFalse(result.forbiddenCategories.contains(ForbiddenNameCategory.ACCOUNT_NUMBER))
        }
    }

    @Test
    fun `iban pesel nip and payment cards stay privacy blocked`() {
        val cases = mapOf(
            "PL61 1090 1014 0000 0712 1981 2874" to ForbiddenNameCategory.IBAN,
            "PESEL 44051401458" to ForbiddenNameCategory.GOV_ID,
            "NIP 5260250274" to ForbiddenNameCategory.GOV_ID,
            "4111 1111 1111 1111" to ForbiddenNameCategory.ACCOUNT_NUMBER
        )

        cases.forEach { (value, expectedCategory) ->
            val result = evaluator.evaluate(value, PrivacySafetyEvaluator.FIELD_TITLE)

            assertEquals(PrivacySafetyBand.LOW, result.privacySafety.band)
            assertTrue(result.forbiddenCategories.contains(expectedCategory))
        }
    }

    @Test
    fun `redacted email and government id categories are explicit`() {
        val result = evaluator.evaluate("redacted user@example.com PESEL", PrivacySafetyEvaluator.FIELD_TITLE)

        assertEquals(PrivacySafetyBand.LOW, result.privacySafety.band)
        assertTrue(result.forbiddenCategories.contains(ForbiddenNameCategory.REDACTED_TOKEN))
        assertTrue(result.forbiddenCategories.contains(ForbiddenNameCategory.EMAIL))
        assertTrue(result.forbiddenCategories.contains(ForbiddenNameCategory.GOV_ID))
    }

    @Test
    fun `a title that ends with a person is not a safe title`() {
        listOf(
            "Account statement Jordan Pellow",
            "Rechnung für Max Mustermann",
            "Wyciąg dla Jana Kowalskiego",
            "Relevé de compte pour Claire Dubois",
            "Kontoauszug: Max Mustermann"
        ).forEach { value ->
            val result = evaluator.evaluate(value, PrivacySafetyEvaluator.FIELD_TITLE)

            assertTrue(value, result.forbiddenCategories.contains(ForbiddenNameCategory.PERSON_NAME))
            assertFalse(value, result.privacySafety.band == PrivacySafetyBand.HIGH)
        }
    }

    @Test
    fun `an issuer line that ends with a person after a family word is not a safe issuer`() {
        listOf("Bill to Jordan Pellow", "Rechnung an Max Mustermann").forEach { value ->
            val result = evaluator.evaluate(value, PrivacySafetyEvaluator.FIELD_ISSUER)

            assertTrue(value, result.forbiddenCategories.contains(ForbiddenNameCategory.PERSON_NAME))
        }
        assertEquals(
            PrivacySafetyBand.HIGH,
            evaluator.evaluate("Auto Servicebericht", PrivacySafetyEvaluator.FIELD_ISSUER).privacySafety.band
        )
    }

    @Test
    fun `a title-cased title or one that ends with an institution stays safe`() {
        listOf(
            "Property Tax Assessment Notice",
            "Residential Tenancy Agreement",
            "Account Statement Corvane Bank",
            "Avis de taxe foncière",
            "Umowa najmu lokalu",
            "Rechnung Juli 2026",
            "Rekeningafschrift"
        ).forEach { value ->
            val result = evaluator.evaluate(value, PrivacySafetyEvaluator.FIELD_TITLE)

            assertEquals(value, PrivacySafetyBand.HIGH, result.privacySafety.band)
        }
    }

    @Test
    fun `ordinary OCR-like words are not treated as privacy-sensitive values`() {
        listOf("ered", "erred", "tionality").forEach { value ->
            val result = evaluator.evaluate(value, PrivacySafetyEvaluator.FIELD_DOCUMENT_NUMBER)

            assertEquals("Failed for $value", PrivacySafetyBand.HIGH, result.privacySafety.band)
            assertTrue("Failed for $value", result.forbiddenCategories.isEmpty())
        }
    }
}
