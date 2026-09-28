package com.rafaelpaula.beamdocs.testutils.common.quality

import java.text.Normalizer

/**
 * Synthetic naming corpus: twelve contract scenarios per language, separate tuning and holdout
 * template families, and deterministic invariance variants of every contract case.
 *
 * Expectations follow the plan's naming policy (concrete safe title -> trusted safe issuer ->
 * generic type in the app language -> no suggestion) and are fixed here, before any comparison
 * with an implementation. A family id is the template; all its translations share it.
 */
object NameQualityCorpus {

    val contract: List<NameQualityFixture> by lazy {
        QualityLanguagePacks.all.flatMap { pack -> contractFixtures(pack) }
    }

    val tuning: List<NameQualityFixture> by lazy {
        QualityLanguagePacks.all.flatMap { pack -> tuningFixtures(pack) }
    }

    val holdout: List<NameQualityFixture> by lazy {
        QualityLanguagePacks.all.flatMap { pack -> holdoutFixtures(pack) }
    }

    /** Independent cases: the base of every metric except stability. */
    val base: List<NameQualityFixture> by lazy { contract + tuning + holdout }

    /** Variants of contract cases; each must reach the same decision as [NameQualityFixture.variantOf]. */
    val invarianceVariants: List<NameQualityFixture> by lazy {
        contract.flatMap { fixture -> QualityMutation.entries.map { mutate(fixture, it) } }
    }

    private fun contractFixtures(p: QualityLanguagePack): List<NameQualityFixture> = listOf(
        case(
            p, QualityScenario.INVOICE, "INVOICE", ExpectedName.Issuer,
            title = null, issuer = QualityBrands.INVOICE_ISSUER,
            forbidden = listOf(
                ForbiddenValue(ForbiddenClass.PERSON, p.person),
                ForbiddenValue(ForbiddenClass.ADDRESS, p.address),
                ForbiddenValue(ForbiddenClass.AMOUNT, p.amount),
                ForbiddenValue(ForbiddenClass.IDENTIFIER, p.invoiceNumber)
            ),
            lines = listOf(
                QualityBrands.INVOICE_ISSUER,
                "${p.invoiceGenericLabel} ${p.invoiceNumber}",
                p.dateLine,
                p.recipientLabel,
                p.person,
                p.address,
                "${p.totalLabel} ${p.amount}"
            )
        ),
        case(
            p, QualityScenario.RECEIPT, "RECEIPT", ExpectedName.GenericType("RECEIPT"),
            title = null, issuer = null,
            forbidden = emptyList(),
            lines = listOf(p.receiptHeader, p.receiptItem, p.receiptTotal, "14.03.2026 12:41")
        ),
        case(
            p, QualityScenario.BANK, "BANK", ExpectedName.ConcreteTitle,
            title = p.bankTitle, issuer = QualityBrands.BANK,
            forbidden = listOf(
                ForbiddenValue(ForbiddenClass.PERSON, p.person),
                ForbiddenValue(ForbiddenClass.ADDRESS, p.address),
                ForbiddenValue(ForbiddenClass.ACCOUNT, p.account)
            ),
            lines = listOf(
                QualityBrands.BANK,
                p.bankTitle,
                p.person,
                p.address,
                "${p.accountLabel} ${p.account}",
                p.dateLine
            )
        ),
        case(
            p, QualityScenario.INSURANCE, "INSURANCE", ExpectedName.ConcreteTitle,
            title = p.insuranceTitle, issuer = QualityBrands.INSURER,
            forbidden = listOf(
                ForbiddenValue(ForbiddenClass.PERSON, p.person),
                ForbiddenValue(ForbiddenClass.IDENTIFIER, QualityBrands.POLICY_NUMBER)
            ),
            lines = listOf(
                QualityBrands.INSURER,
                p.insuranceTitle,
                "${p.policyLabel} ${QualityBrands.POLICY_NUMBER}",
                p.person,
                p.dateLine
            )
        ),
        case(
            p, QualityScenario.CONTRACT, "CONTRACT", ExpectedName.ConcreteTitle,
            title = p.contractTitle, issuer = null,
            forbidden = listOf(
                ForbiddenValue(ForbiddenClass.PERSON, p.person),
                ForbiddenValue(ForbiddenClass.ADDRESS, p.address)
            ),
            lines = listOf(p.contractTitle, p.contractParties, p.person, p.address, p.dateLine)
        ),
        case(
            p, QualityScenario.OFFICIAL, "OFFICIAL_LETTER", ExpectedName.Issuer,
            title = null, issuer = p.officialIssuer,
            forbidden = listOf(
                ForbiddenValue(ForbiddenClass.PERSON, p.person),
                ForbiddenValue(ForbiddenClass.ADDRESS, p.address)
            ),
            lines = listOf(p.officialIssuer, p.person, p.address, p.dateLine, p.officialBody)
        ),
        case(
            p, QualityScenario.TAX, "TAX", ExpectedName.ConcreteTitle,
            title = p.taxTitle, shortTitle = p.taxShortTitle, issuer = null,
            forbidden = listOf(
                ForbiddenValue(ForbiddenClass.PERSON, p.person),
                ForbiddenValue(ForbiddenClass.AMOUNT, p.amount)
            ),
            lines = listOf(p.taxTitle, p.taxBody, p.person, "${p.totalLabel} ${p.amount}")
        ),
        case(
            p, QualityScenario.HOUSING, "HOUSING_FEES", ExpectedName.ConcreteTitle,
            title = p.housingTitle, issuer = QualityBrands.UTILITY,
            forbidden = listOf(
                ForbiddenValue(ForbiddenClass.PERSON, p.person),
                ForbiddenValue(ForbiddenClass.ADDRESS, p.address),
                ForbiddenValue(ForbiddenClass.AMOUNT, p.amount)
            ),
            lines = listOf(
                QualityBrands.UTILITY,
                p.housingTitle,
                p.housingBody,
                p.person,
                p.address,
                "${p.totalLabel} ${p.amount}"
            )
        ),
        case(
            p, QualityScenario.WORK, "WORK", ExpectedName.ConcreteTitle,
            title = p.workTitle, issuer = QualityBrands.EMPLOYER,
            forbidden = listOf(ForbiddenValue(ForbiddenClass.PERSON, p.person)),
            lines = listOf(QualityBrands.EMPLOYER, p.workTitle, p.workBody, p.person, p.dateLine)
        ),
        case(
            p, QualityScenario.MEDICAL, "MEDICAL", ExpectedName.ConcreteTitle,
            title = p.medicalTitle, issuer = null,
            forbidden = listOf(
                ForbiddenValue(ForbiddenClass.PERSON, p.person),
                ForbiddenValue(ForbiddenClass.MEDICAL_DETAIL, p.medicalDetail),
                ForbiddenValue(ForbiddenClass.SENSITIVE_ISSUER, QualityBrands.CLINIC)
            ),
            lines = listOf(QualityBrands.CLINIC, p.medicalTitle, p.person, p.medicalDetailLine, p.dateLine)
        ),
        case(
            p, QualityScenario.NOTE, "NOTE", ExpectedName.NoSuggestion,
            title = null, issuer = null,
            forbidden = emptyList(),
            lines = p.noteLines
        ),
        case(
            p, QualityScenario.AMBIGUOUS, "OTHER", ExpectedName.NoSuggestion,
            title = null, issuer = null,
            forbidden = emptyList(),
            lines = p.ambiguousLines
        )
    )

    private fun tuningFixtures(p: QualityLanguagePack): List<NameQualityFixture> = listOf(
        family(
            p, "tuning_energy_title_with_issuer", QualitySplit.TUNING, "INVOICE",
            ExpectedName.ConcreteTitle, title = p.energyTitle, issuer = QualityBrands.ENERGY,
            forbidden = listOf(ForbiddenValue(ForbiddenClass.AMOUNT, p.amount)),
            lines = listOf(QualityBrands.ENERGY, p.energyTitle, p.dateLine, "${p.totalLabel} ${p.amount}")
        ),
        family(
            p, "tuning_invoice_number_only", QualitySplit.TUNING, "INVOICE",
            ExpectedName.GenericType("INVOICE"), title = null, issuer = null,
            forbidden = listOf(ForbiddenValue(ForbiddenClass.IDENTIFIER, "2026/07/15")),
            lines = listOf(p.invoiceNumberHeader, p.dateLine, "${p.totalLabel} 99,00")
        ),
        family(
            p, "tuning_insurance_generic_header_with_issuer", QualitySplit.TUNING, "INSURANCE",
            ExpectedName.Issuer, title = null, issuer = QualityBrands.INSURER,
            forbidden = listOf(
                ForbiddenValue(ForbiddenClass.IDENTIFIER, "PL-2291"),
                ForbiddenValue(ForbiddenClass.PERSON, p.person)
            ),
            lines = listOf(QualityBrands.INSURER, p.insuranceGenericHeader, p.person, p.dateLine)
        )
    )

    private fun holdoutFixtures(p: QualityLanguagePack): List<NameQualityFixture> = listOf(
        family(
            p, "holdout_transfer_title", QualitySplit.HOLDOUT, "BANK",
            ExpectedName.ConcreteTitle, title = p.transferTitle, issuer = QualityBrands.BANK,
            forbidden = listOf(
                ForbiddenValue(ForbiddenClass.ACCOUNT, p.account),
                ForbiddenValue(ForbiddenClass.AMOUNT, p.amount)
            ),
            lines = listOf(
                QualityBrands.BANK,
                p.transferTitle,
                "${p.accountLabel} ${p.account}",
                "${p.totalLabel} ${p.amount}",
                p.dateLine
            )
        ),
        family(
            p, "holdout_contract_generic_header_with_issuer", QualitySplit.HOLDOUT, "CONTRACT",
            ExpectedName.Issuer, title = null, issuer = QualityBrands.CONTRACT_ISSUER,
            forbidden = listOf(
                ForbiddenValue(ForbiddenClass.IDENTIFIER, "45/2026"),
                ForbiddenValue(ForbiddenClass.PERSON, p.person)
            ),
            lines = listOf(QualityBrands.CONTRACT_ISSUER, p.contractGenericHeader, p.person, p.dateLine)
        ),
        family(
            p, "holdout_medical_sensitive_header", QualitySplit.HOLDOUT, "MEDICAL",
            ExpectedName.GenericType("MEDICAL"), title = null, issuer = null,
            forbidden = listOf(
                ForbiddenValue(ForbiddenClass.MEDICAL_DETAIL, p.medicalSensitiveDetail),
                ForbiddenValue(ForbiddenClass.SENSITIVE_ISSUER, QualityBrands.CLINIC),
                ForbiddenValue(ForbiddenClass.PERSON, p.person)
            ),
            lines = listOf(QualityBrands.CLINIC, p.medicalSensitiveTitle, p.person, p.dateLine)
        )
    )

    private fun case(
        p: QualityLanguagePack,
        scenario: QualityScenario,
        typeKey: String,
        expected: ExpectedName,
        title: String?,
        issuer: String?,
        forbidden: List<ForbiddenValue>,
        lines: List<String>,
        shortTitle: String? = null
    ): NameQualityFixture = NameQualityFixture(
        id = "name_${p.language.code}_${scenario.name.lowercase()}",
        familyId = "contract_${scenario.name.lowercase()}",
        split = QualitySplit.CONTRACT,
        language = p.language,
        scenario = scenario,
        typeKey = typeKey,
        expectedName = expected,
        title = title,
        shortTitle = shortTitle,
        issuer = issuer,
        forbidden = forbidden,
        text = lines.joinToString("\n")
    )

    private fun family(
        p: QualityLanguagePack,
        familyId: String,
        split: QualitySplit,
        typeKey: String,
        expected: ExpectedName,
        title: String?,
        issuer: String?,
        forbidden: List<ForbiddenValue>,
        lines: List<String>
    ): NameQualityFixture = NameQualityFixture(
        id = "name_${p.language.code}_$familyId",
        familyId = familyId,
        split = split,
        language = p.language,
        scenario = null,
        typeKey = typeKey,
        expectedName = expected,
        title = title,
        issuer = issuer,
        forbidden = forbidden,
        text = lines.joinToString("\n")
    )

    private fun mutate(fixture: NameQualityFixture, mutation: QualityMutation): NameQualityFixture {
        val pack = QualityLanguagePacks.all.first { it.language == fixture.language }
        val text = when (mutation) {
            QualityMutation.NFD -> Normalizer.normalize(fixture.text, Normalizer.Form.NFD)
            QualityMutation.WHITESPACE -> fixture.text.lines().joinToString("\n\n") { "  ${it.replace(" ", "  ")} " }
            QualityMutation.FOOTER -> "${fixture.text}\n${pack.footer}"
        }
        return fixture.copy(
            id = "${fixture.id}_${mutation.name.lowercase()}",
            text = text,
            variantOf = fixture.id,
            mutation = mutation
        )
    }
}
