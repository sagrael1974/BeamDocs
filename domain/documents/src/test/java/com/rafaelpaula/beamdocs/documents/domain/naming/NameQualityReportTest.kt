package com.rafaelpaula.beamdocs.documents.domain.naming

import com.rafaelpaula.beamdocs.testutils.common.quality.NameQualityCorpus
import com.rafaelpaula.beamdocs.testutils.common.quality.NameResultRow
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityCorpusGuards
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityEvaluation
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityReport
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityResult
import com.rafaelpaula.beamdocs.testutils.common.quality.QualitySplit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Runs the OCR naming quality corpus (`docs/codex/OCR_NAMING_FOLDER_QUALITY_PLAN.md`) through the
 * same text pipeline as the Smart Recognition benchmark and prints the privacy-safe report.
 *
 * Expectations come from `:test-utils:common`, which cannot see this module. The assertions guard
 * the harness, zero contract leaks (`unsafeLeakRate = 0`) and a floor on correct contract
 * suggestions; the other quality numbers are recorded, not enforced.
 */
class NameQualityReportTest {

    private val observer = NameQualityObserver()

    @Test
    fun `name quality report is privacy safe and leaks nothing`() {
        val rows = NameQualityCorpus.base.map { QualityEvaluation.evaluateName(it, observer.observe(it)) }
        val variantRows = NameQualityCorpus.invarianceVariants.map { QualityEvaluation.evaluateName(it, observer.observe(it)) }
        val report = QualityReport(rows, variantRows, emptyList()).render()

        println(report)

        assertEquals(NameQualityCorpus.base.size, rows.size)
        assertEquals(
            emptyList<String>(),
            QualityCorpusGuards.reportViolations(report, NameQualityCorpus.base, emptyList())
        )
        val contractRows = rows.filter { it.fixture.split == QualitySplit.CONTRACT }
        val leaks = contractRows.filter { row -> row.leaked.isNotEmpty() }
        assertEquals("Forbidden data leaked into contract names", emptyList<NameResultRow>(), leaks)
        val correctContractSuggestions = contractRows.count { row ->
            row.fixture.isEligible && row.result == QualityResult.CORRECT
        }
        assertTrue(
            "Correct contract name suggestions fell below the ratchet floor: $correctContractSuggestions < " +
                "$CONTRACT_CORRECT_SUGGESTION_FLOOR",
            correctContractSuggestions >= CONTRACT_CORRECT_SUGGESTION_FLOOR
        )
    }

    private companion object {
        /**
         * Measured 2026-09-26 after slice 4d: 68 of 80 eligible contract cases. Slice 4d step 0 first
         * lowered it from 58 to 47, because the DE/FR/IT/NL fixtures carried an "invoice date" line in every
         * document, which inflated type confidence; stand-alone titles then raised it to 68.
         * A ratchet on the count, not on precision, so hiding suggestions cannot pass it. Raise it
         * with each slice.
         */
        const val CONTRACT_CORRECT_SUGGESTION_FLOOR = 68
    }
}
