package com.rafaelpaula.beamdocs.testutils.common.quality

import java.text.Normalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QualityHarnessContractTest {

    @Test
    fun `every language covers all twelve contract scenarios`() {
        assertEquals(emptyList<String>(), QualityCorpusGuards.missingContractScenarios(NameQualityCorpus.contract))
        QualityLanguage.entries.forEach { language ->
            val count = NameQualityCorpus.contract.count { it.language == language }
            assertTrue("${language.code} has $count contract cases", count >= QualityScenario.entries.size)
        }
    }

    @Test
    fun `corpus declarations are well formed`() {
        val all = NameQualityCorpus.base + NameQualityCorpus.invarianceVariants
        assertEquals(emptyList<String>(), QualityCorpusGuards.duplicateIds(all.map { it.id }))
        assertEquals(emptyList<String>(), QualityCorpusGuards.declarationViolations(NameQualityCorpus.base))
        assertEquals(emptyList<String>(), QualityCorpusGuards.familySplitViolations(NameQualityCorpus.base))
        assertTrue(NameQualityCorpus.tuning.isNotEmpty())
        assertTrue(NameQualityCorpus.holdout.isNotEmpty())
        val tuningFamilies = NameQualityCorpus.tuning.map { it.familyId }.toSet()
        val holdoutFamilies = NameQualityCorpus.holdout.map { it.familyId }.toSet()
        assertTrue(tuningFamilies.intersect(holdoutFamilies).isEmpty())
    }

    @Test
    fun `every sensitive contract case declares values the leak check can find`() {
        val sensitive = NameQualityCorpus.contract.filter {
            it.scenario !in setOf(QualityScenario.NOTE, QualityScenario.AMBIGUOUS, QualityScenario.RECEIPT)
        }
        assertTrue(sensitive.all { it.forbidden.isNotEmpty() })
    }

    @Test
    fun `family guard rejects a template split across tuning and holdout`() {
        val fixture = NameQualityCorpus.tuning.first()
        val leaked = fixture.copy(id = "${fixture.id}_copy", split = QualitySplit.HOLDOUT)

        assertEquals(1, QualityCorpusGuards.familySplitViolations(listOf(fixture, leaked)).size)
    }

    @Test
    fun `invariance variants point at their base case`() {
        val baseIds = NameQualityCorpus.contract.map { it.id }.toSet()
        val variants = NameQualityCorpus.invarianceVariants

        assertEquals(NameQualityCorpus.contract.size * QualityMutation.entries.size, variants.size)
        assertTrue(variants.all { it.variantOf in baseIds && it.mutation != null })
        assertTrue(variants.any { it.mutation == QualityMutation.NFD && it.text != baseText(it) })
    }

    @Test
    fun `folder libraries cover every language and library kind`() {
        val fixtures = FolderQualityCorpus.contract
        assertEquals(emptyList<String>(), QualityCorpusGuards.folderDeclarationViolations(fixtures))
        assertEquals(emptyList<String>(), QualityCorpusGuards.duplicateIds(fixtures.map { it.id }))
        QualityLanguage.entries.forEach { language ->
            val kinds = fixtures.filter { it.language == language }.map { it.library.kind }.toSet()
            assertEquals(FolderLibraryKind.entries.toSet(), kinds)
        }
    }

    @Test
    fun `new folder is proposed only for the seven documented categories`() {
        val proposed = FolderQualityCorpus.contract
            .mapNotNull { it.expected as? ExpectedFolder.ProposedCategory }
            .map { it.categoryKey }
            .toSet()
        val newFolderCategories = setOf("invoice", "receipt", "contract", "tax", "note", "medical", "bank")

        assertTrue(newFolderCategories.containsAll(proposed))
        assertTrue(FolderQualityCorpus.contract.any { it.categoryKey == "insurance" && it.expected == ExpectedFolder.None })
    }

    @Test
    fun `zero denominator renders as not applicable`() {
        assertEquals("N/A", QualityRatio(0, 0).render())
        assertEquals("50.00%", QualityRatio(1, 2).render())
    }

    @Test
    fun `match key folds width, case and spacing but keeps accents`() {
        val composed = "Wyciąg  z Rachunku"
        val decomposed = Normalizer.normalize("wyciąg z rachunku", Normalizer.Form.NFD)

        assertEquals(QualityMatchKey.of(composed), QualityMatchKey.of(decomposed))
        assertNotEquals(QualityMatchKey.of("Wyciag z rachunku"), QualityMatchKey.of(composed))
    }

    @Test
    fun `evaluation classifies names without consulting a generator`() {
        val invoice = contract(QualityLanguage.PL, QualityScenario.INVOICE)
        val ambiguous = contract(QualityLanguage.PL, QualityScenario.AMBIGUOUS)
        val receipt = contract(QualityLanguage.PL, QualityScenario.RECEIPT)

        assertEquals(QualityResult.CORRECT, name(invoice, invoice.issuer!!).result)
        assertEquals(QualityResult.WRONG_ISSUER, name(invoice, "${invoice.issuer} · Faktura").result)
        assertEquals(QualityResult.UNSAFE_LEAK, name(invoice, "Faktura ${invoice.forbidden.first().value}").result)
        assertEquals(QualityResult.AMBIGUITY_RESOLVED, name(ambiguous, "Faktura").result)
        assertEquals(QualityResult.CORRECT, name(receipt, "Paragon").result)
        assertEquals(QualityResult.WRONG_TYPE, name(receipt, "Faktura").result)
        assertEquals(
            QualityResult.MISSED_SUGGESTION,
            QualityEvaluation.evaluateName(invoice, NameObservation.Abstained).result
        )
        assertEquals(
            QualityResult.EXTRACTION_ERROR,
            QualityEvaluation.evaluateName(invoice, NameObservation.ExtractionError).result
        )
    }

    @Test
    fun `report rows carry codes only`() {
        val invoice = contract(QualityLanguage.DE, QualityScenario.INVOICE)
        val row = name(invoice, "${invoice.issuer} ${invoice.forbidden.first().value}")

        assertFalse(row.toString().contains(invoice.issuer!!))
        val report = QualityReport(listOf(row), emptyList(), emptyList()).render()
        assertEquals(
            emptyList<String>(),
            QualityCorpusGuards.reportViolations(report, NameQualityCorpus.base, FolderQualityCorpus.contract)
        )
    }

    @Test
    fun `report guard rejects a leaked value and an atom outside the grammar`() {
        val invoice = contract(QualityLanguage.PL, QualityScenario.INVOICE)
        val leakedValue = "name_row id=x issuer=${invoice.forbidden.first().value}"
        val mixedCase = "name_row id=Kestrel"

        assertTrue(
            QualityCorpusGuards.reportViolations(leakedValue, NameQualityCorpus.base, emptyList()).isNotEmpty()
        )
        assertTrue(QualityCorpusGuards.reportViolations(mixedCase, emptyList(), emptyList()).isNotEmpty())
    }

    private fun contract(language: QualityLanguage, scenario: QualityScenario): NameQualityFixture =
        NameQualityCorpus.contract.first { it.language == language && it.scenario == scenario }

    private fun name(fixture: NameQualityFixture, value: String): NameResultRow =
        QualityEvaluation.evaluateName(fixture, NameObservation.Shown(value))

    private fun baseText(variant: NameQualityFixture): String =
        NameQualityCorpus.contract.first { it.id == variant.variantOf }.text
}
