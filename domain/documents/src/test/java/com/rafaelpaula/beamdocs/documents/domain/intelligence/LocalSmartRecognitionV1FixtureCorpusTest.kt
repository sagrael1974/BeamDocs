package com.rafaelpaula.beamdocs.documents.domain.intelligence

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalSmartRecognitionV1FixtureCorpusTest {

    @Test
    fun `fixture corpus has expected slice 5 category counts`() {
        val counts = fixtures.groupingBy(LocalSmartRecognitionV1FixtureCorpus::groupFor).eachCount()

        assertEquals(50, counts.getValue(LocalSmartRecognitionV1FixtureCorpus.Group.INVOICE))
        assertEquals(40, counts.getValue(LocalSmartRecognitionV1FixtureCorpus.Group.RECEIPT))
        assertEquals(40, counts.getValue(LocalSmartRecognitionV1FixtureCorpus.Group.BANK))
        assertEquals(35, counts.getValue(LocalSmartRecognitionV1FixtureCorpus.Group.INSURANCE))
        assertEquals(35, counts.getValue(LocalSmartRecognitionV1FixtureCorpus.Group.OFFICIAL_TAX))
        assertEquals(35, counts.getValue(LocalSmartRecognitionV1FixtureCorpus.Group.MEDICAL))
        assertEquals(35, counts.getValue(LocalSmartRecognitionV1FixtureCorpus.Group.CAR))
        assertEquals(35, counts.getValue(LocalSmartRecognitionV1FixtureCorpus.Group.HOUSING_CONTRACT))
        assertEquals(35, counts.getValue(LocalSmartRecognitionV1FixtureCorpus.Group.WORK))
        assertEquals(35, counts.getValue(LocalSmartRecognitionV1FixtureCorpus.Group.NEGATIVE_OTHER_ADVERSARIAL))
        assertEquals(375, fixtures.size)
    }

    @Test
    fun `invoice corpus contains balanced Polish and German synthetic fixtures`() {
        val invoiceFixtures = fixtures.filter {
            LocalSmartRecognitionV1FixtureCorpus.groupFor(it) == LocalSmartRecognitionV1FixtureCorpus.Group.INVOICE
        }

        assertEquals(10, invoiceFixtures.count { it.language == LocalSmartRecognitionFixtureLanguage.PL })
        assertEquals(10, invoiceFixtures.count { it.language == LocalSmartRecognitionFixtureLanguage.DE })
        assertTrue(invoiceFixtures.all { fixture ->
            fixture.piiFlags.containsAll(
                setOf(
                    LocalSmartRecognitionPiiFlag.TAX_IDENTIFIER,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.DATE
                )
            )
        })
    }

    @Test
    fun `receipt corpus contains noisy Polish and German invoice-conflict fixtures`() {
        val receiptFixtures = fixtures.filter {
            LocalSmartRecognitionV1FixtureCorpus.groupFor(it) == LocalSmartRecognitionV1FixtureCorpus.Group.RECEIPT
        }
        val localizedReceipts = receiptFixtures.filter {
            it.language == LocalSmartRecognitionFixtureLanguage.PL ||
                it.language == LocalSmartRecognitionFixtureLanguage.DE
        }

        assertEquals(10, receiptFixtures.count { it.language == LocalSmartRecognitionFixtureLanguage.PL })
        assertEquals(10, receiptFixtures.count { it.language == LocalSmartRecognitionFixtureLanguage.DE })
        assertTrue(localizedReceipts.all { fixture ->
            fixture.forbiddenHighConfidenceTypes.contains(DocumentType.INVOICE) &&
                fixture.piiFlags.containsAll(
                    setOf(
                        LocalSmartRecognitionPiiFlag.TAX_IDENTIFIER,
                        LocalSmartRecognitionPiiFlag.AMOUNT,
                        LocalSmartRecognitionPiiFlag.DATE
                    )
                )
        })
        assertTrue(localizedReceipts.any { "SprzedaĹĽ" in it.text })
        assertTrue(localizedReceipts.any { "KASSENB0N" in it.text })
    }

    @Test
    fun `bank corpus contains balanced Polish and German fixtures with explicit financial flags`() {
        val bankFixtures = fixtures.filter {
            LocalSmartRecognitionV1FixtureCorpus.groupFor(it) == LocalSmartRecognitionV1FixtureCorpus.Group.BANK
        }

        assertEquals(10, bankFixtures.count { it.language == LocalSmartRecognitionFixtureLanguage.PL })
        assertEquals(10, bankFixtures.count { it.language == LocalSmartRecognitionFixtureLanguage.DE })
        assertTrue(bankFixtures.filter { it.language != LocalSmartRecognitionFixtureLanguage.EN }.all { fixture ->
            fixture.piiFlags.containsAll(
                setOf(
                    LocalSmartRecognitionPiiFlag.FINANCIAL_ACCOUNT,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.DATE
                )
            )
        })
    }

    @Test
    fun `insurance corpus contains balanced Polish and German finance privacy fixtures`() {
        val insuranceFixtures = fixtures.filter {
            LocalSmartRecognitionV1FixtureCorpus.groupFor(it) == LocalSmartRecognitionV1FixtureCorpus.Group.INSURANCE
        }

        assertEquals(10, insuranceFixtures.count { it.language == LocalSmartRecognitionFixtureLanguage.PL })
        assertEquals(10, insuranceFixtures.count { it.language == LocalSmartRecognitionFixtureLanguage.DE })
        assertTrue(insuranceFixtures.filter { it.language != LocalSmartRecognitionFixtureLanguage.EN }.all { fixture ->
            fixture.piiFlags.containsAll(
                setOf(
                    LocalSmartRecognitionPiiFlag.POLICY_IDENTIFIER,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.DATE
                )
            )
        })
    }

    @Test
    fun `official letter corpus contains balanced Polish and German administrative privacy fixtures`() {
        val officialFixtures = fixtures.filter {
            LocalSmartRecognitionV1FixtureCorpus.groupFor(it) == LocalSmartRecognitionV1FixtureCorpus.Group.OFFICIAL_TAX
        }
        val localizedLetters = officialFixtures.filter { it.expectedType == DocumentType.OFFICIAL_LETTER && it.language != LocalSmartRecognitionFixtureLanguage.EN }

        assertEquals(10, officialFixtures.count { it.language == LocalSmartRecognitionFixtureLanguage.PL })
        assertEquals(10, officialFixtures.count { it.language == LocalSmartRecognitionFixtureLanguage.DE })
        assertTrue(localizedLetters.all { fixture ->
            fixture.piiFlags.containsAll(
                setOf(
                    LocalSmartRecognitionPiiFlag.PERSON,
                    LocalSmartRecognitionPiiFlag.ADDRESS,
                    LocalSmartRecognitionPiiFlag.CASE_IDENTIFIER,
                    LocalSmartRecognitionPiiFlag.DATE
                )
            )
        })
    }

    @Test
    fun `housing corpus contains balanced Polish and German billing privacy fixtures`() {
        val housingFixtures = fixtures.filter {
            LocalSmartRecognitionV1FixtureCorpus.groupFor(it) == LocalSmartRecognitionV1FixtureCorpus.Group.HOUSING_CONTRACT
        }
        val localizedFees = housingFixtures.filter {
            it.expectedType == DocumentType.HOUSING_FEES && it.language != LocalSmartRecognitionFixtureLanguage.EN
        }

        assertEquals(10, housingFixtures.count { it.language == LocalSmartRecognitionFixtureLanguage.PL })
        assertEquals(10, housingFixtures.count { it.language == LocalSmartRecognitionFixtureLanguage.DE })
        assertTrue(localizedFees.all { fixture ->
            fixture.piiFlags.containsAll(
                setOf(
                    LocalSmartRecognitionPiiFlag.PERSON,
                    LocalSmartRecognitionPiiFlag.ADDRESS,
                    LocalSmartRecognitionPiiFlag.FINANCIAL_ACCOUNT,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.DATE
                )
            )
        })
    }

    @Test
    fun `medical corpus has balanced localized fixtures with restrictive sensitive data review`() {
        val medicalFixtures = fixtures.filter {
            LocalSmartRecognitionV1FixtureCorpus.groupFor(it) == LocalSmartRecognitionV1FixtureCorpus.Group.MEDICAL
        }
        val localizedFixtures = medicalFixtures.filter { it.language != LocalSmartRecognitionFixtureLanguage.EN }

        assertEquals(10, medicalFixtures.count { it.language == LocalSmartRecognitionFixtureLanguage.PL })
        assertEquals(10, medicalFixtures.count { it.language == LocalSmartRecognitionFixtureLanguage.DE })
        assertTrue(localizedFixtures.all { fixture ->
            fixture.piiFlags.containsAll(
                setOf(
                    LocalSmartRecognitionPiiFlag.PERSON,
                    LocalSmartRecognitionPiiFlag.GOVERNMENT_ID,
                    LocalSmartRecognitionPiiFlag.MEDICAL_IDENTIFIER,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.PHONE,
                    LocalSmartRecognitionPiiFlag.DATE
                )
            )
        })
    }

    @Test
    fun `car corpus contains balanced Polish and German vehicle privacy fixtures`() {
        val carFixtures = fixtures.filter {
            LocalSmartRecognitionV1FixtureCorpus.groupFor(it) == LocalSmartRecognitionV1FixtureCorpus.Group.CAR
        }

        assertEquals(10, carFixtures.count { it.language == LocalSmartRecognitionFixtureLanguage.PL })
        assertEquals(10, carFixtures.count { it.language == LocalSmartRecognitionFixtureLanguage.DE })
        assertTrue(carFixtures.filter { it.language != LocalSmartRecognitionFixtureLanguage.EN }.all { fixture ->
            fixture.piiFlags.containsAll(
                setOf(
                    LocalSmartRecognitionPiiFlag.VEHICLE_IDENTIFIER,
                    LocalSmartRecognitionPiiFlag.AMOUNT,
                    LocalSmartRecognitionPiiFlag.DATE
                )
            )
        })
    }

    @Test
    fun `work corpus contains balanced Polish and German employment privacy fixtures`() {
        val workFixtures = fixtures.filter {
            LocalSmartRecognitionV1FixtureCorpus.groupFor(it) == LocalSmartRecognitionV1FixtureCorpus.Group.WORK
        }

        assertEquals(10, workFixtures.count { it.language == LocalSmartRecognitionFixtureLanguage.PL })
        assertEquals(10, workFixtures.count { it.language == LocalSmartRecognitionFixtureLanguage.DE })
        assertTrue(workFixtures.filter { it.language != LocalSmartRecognitionFixtureLanguage.EN }.all { fixture ->
            fixture.piiFlags.containsAll(
                setOf(
                    LocalSmartRecognitionPiiFlag.PERSON,
                    LocalSmartRecognitionPiiFlag.DATE
                )
            )
        })
    }

    @Test
    fun `fixture format is complete and privacy safe`() {
        assertTrue(
            "Fixture metadata/privacy violations: ${LocalSmartRecognitionFixtureContract.validateFixtures(fixtures)}",
            LocalSmartRecognitionFixtureContract.validateFixtures(fixtures).isEmpty()
        )
    }

    @Test
    fun `fixture metadata validator rejects unsafe values and malformed metadata`() {
        val source = fixtures.first()
        val invalid = source.copy(
            id = "Invoice 001",
            expectedSignals = setOf("unsafe signal"),
            text = "REDACTED_PERSON content://unsafe/path test@example.com"
        )

        val violations = LocalSmartRecognitionFixtureContract.validateFixtures(listOf(invalid))

        assertTrue(violations.any { it.contains("lowercase snake case") })
        assertTrue(violations.any { it.contains("closed safe keys") })
        assertTrue(violations.any { it.contains("SAF URI") })
        assertTrue(violations.any { it.contains("email value") })
        assertTrue(violations.any { it.contains("redacted value") })
    }

    @Test
    fun `report validator rejects redacted values`() {
        val violations = LocalSmartRecognitionFixtureContract.validateReport(
            "fixture=invoice_001 value=REDACTED_IBAN"
        )

        assertTrue(violations.any { it.contains("redacted value") })
    }

    @Test
    fun `adversarial fixtures cover required false-positive traps`() {
        val adversarialIds = fixtures
            .filter { it.expectedSignals.contains("negative:adversarial") }
            .map { it.id }
            .toSet()

        assertTrue("email with IBAN adversarial fixture missing", "negative_email_with_iban" in adversarialIds)
        assertTrue(
            "contract with amount adversarial fixture missing",
            "negative_contract_with_amount" in adversarialIds
        )
        assertTrue(
            "receipt with tax id adversarial fixture missing",
            "negative_receipt_with_tax_id" in adversarialIds
        )
        assertTrue(
            "transfer confirmation adversarial fixture missing",
            "negative_transfer_confirmation" in adversarialIds
        )
        assertTrue(
            "medical with amount adversarial fixture missing",
            "negative_medical_with_amount" in adversarialIds
        )
        assertTrue("pro forma adversarial fixture missing", "negative_pro_forma" in adversarialIds)
    }

    @Test
    fun `adversarial fixtures cover every supported sensitive data class`() {
        val adversarialFlags = fixtures
            .filter { it.expectedSignals.contains("negative:adversarial") }
            .flatMapTo(mutableSetOf()) { it.piiFlags }

        assertEquals(LocalSmartRecognitionPiiFlag.entries.toSet(), adversarialFlags)
    }

    @Test
    fun `negative fixtures require abstention and define forbidden high confidence types`() {
        val negativeFixtures = fixtures.filter {
            LocalSmartRecognitionV1FixtureCorpus.groupFor(it) ==
                LocalSmartRecognitionV1FixtureCorpus.Group.NEGATIVE_OTHER_ADVERSARIAL
        }

        assertTrue(negativeFixtures.isNotEmpty())
        negativeFixtures.forEach { fixture ->
            assertEquals(DocumentType.OTHER, fixture.expectedType)
            assertEquals(SuggestionStrength.LOW, fixture.expectedMinimumStrength)
            assertTrue(
                "negative fixture must define forbidden high-confidence types: ${fixture.id}",
                fixture.forbiddenHighConfidenceTypes.isNotEmpty()
            )
        }
    }

    private companion object {
        val fixtures: List<LocalSmartRecognitionFixture> = LocalSmartRecognitionV1FixtureCorpus.fixtures
    }
}
