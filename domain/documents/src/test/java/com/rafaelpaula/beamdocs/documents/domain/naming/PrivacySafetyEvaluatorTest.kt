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
    fun `redacted email and government id categories are explicit`() {
        val result = evaluator.evaluate("redacted user@example.com PESEL", PrivacySafetyEvaluator.FIELD_TITLE)

        assertEquals(PrivacySafetyBand.LOW, result.privacySafety.band)
        assertTrue(result.forbiddenCategories.contains(ForbiddenNameCategory.REDACTED_TOKEN))
        assertTrue(result.forbiddenCategories.contains(ForbiddenNameCategory.EMAIL))
        assertTrue(result.forbiddenCategories.contains(ForbiddenNameCategory.GOV_ID))
    }

    @Test
    fun `technical ocr fragments evaluate to low privacy`() {
        val result = evaluator.evaluate("erred", PrivacySafetyEvaluator.FIELD_TITLE)

        assertEquals(PrivacySafetyBand.LOW, result.privacySafety.band)
        assertEquals(setOf(ForbiddenNameCategory.TECHNICAL_OCR_FRAGMENT), result.forbiddenCategories)
    }
}
