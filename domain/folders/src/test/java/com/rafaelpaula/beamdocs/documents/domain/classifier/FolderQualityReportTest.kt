package com.rafaelpaula.beamdocs.documents.domain.classifier

import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.testutils.common.quality.FolderObservation
import com.rafaelpaula.beamdocs.testutils.common.quality.FolderQualityCorpus
import com.rafaelpaula.beamdocs.testutils.common.quality.FolderQualityFixture
import com.rafaelpaula.beamdocs.testutils.common.quality.FolderResultRow
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityCorpusGuards
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityEvaluation
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityFolder
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityMemoryState
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityReport
import com.rafaelpaula.beamdocs.testutils.common.quality.QualityResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Runs the folder libraries of the quality plan (`docs/codex/OCR_NAMING_FOLDER_QUALITY_PLAN.md`)
 * through [FolderDecisionPolicy], the decision `DocumentDetailEnrichmentLoader.load` uses, and
 * prints the privacy-safe report. Correction memory lives in `:data:documents`; cases that depend
 * on it are reported as `NOT_EVALUATED` until slice 6 instead of being guessed.
 */
class FolderQualityReportTest {

    @Test
    fun `folder quality report is privacy safe and covers every library`() {
        val rows = FolderQualityCorpus.contract.map { fixture ->
            val observation = observe(fixture, fixture.library.folders)
            val permutations = FolderQualityCorpus.permutations(fixture.library.folders)
                .map { observe(fixture, it) }
            QualityEvaluation.evaluateFolder(fixture, observation, permutations)
        }
        val report = QualityReport(emptyList(), emptyList(), rows).render()

        println(report)

        assertEquals(FolderQualityCorpus.contract.size, rows.size)
        assertEquals(
            emptyList<String>(),
            QualityCorpusGuards.reportViolations(report, emptyList(), FolderQualityCorpus.contract)
        )
        val wrong = rows.filter { it.evaluated && it.result != QualityResult.CORRECT }
        assertEquals("Folder decisions that are wrong, unexpected or guessed", emptyList<FolderResultRow>(), wrong)
        val unstable = rows.filter { it.stableUnderPermutation == false }
        assertEquals("Folder decisions that depend on folder order", emptyList<FolderResultRow>(), unstable)
        val correct = rows.count { it.result == QualityResult.CORRECT }
        assertTrue(
            "Correct folder decisions fell below the ratchet floor: $correct < $CORRECT_DECISION_FLOOR",
            correct >= CORRECT_DECISION_FLOOR
        )
    }

    private fun observe(fixture: FolderQualityFixture, folders: List<QualityFolder>): FolderObservation {
        if (fixture.library.memory != QualityMemoryState.None) return FolderObservation.NotEvaluated
        val items = folders.map { FolderItem(id = it.id, name = it.name, createdAt = 0L) }
        val confidence = if (fixture.highConfidence) HIGH_CONFIDENCE else MEDIUM_CONFIDENCE
        val decision = FolderDecisionPolicy.decide(
            categoryKey = fixture.categoryKey,
            confidence = FolderSuggestionConfidence.fromAnalysisConfidence(confidence),
            folders = items,
            preferredFolder = fixture.library.categoryPreference[fixture.categoryKey]
                ?.let { id -> items.firstOrNull { it.id == id } }
        )
        return when (decision) {
            is FolderDecision.ExistingFolder -> FolderObservation.Existing(decision.folder.id)
            is FolderDecision.ProposedCategory -> FolderObservation.Proposed(decision.categoryKey)
            FolderDecision.Ambiguous -> FolderObservation.Ambiguous
            FolderDecision.None -> FolderObservation.None
        }
    }

    private companion object {
        const val HIGH_CONFIDENCE = 0.91f
        const val MEDIUM_CONFIDENCE = 0.5f

        /**
         * Every evaluated contract case after slice 5 (72 minus 16 memory cases). A ratchet on the
         * count, so abstaining cannot pass it; slice 6 raises it when memory cases are evaluated.
         */
        const val CORRECT_DECISION_FLOOR = 56
    }
}
