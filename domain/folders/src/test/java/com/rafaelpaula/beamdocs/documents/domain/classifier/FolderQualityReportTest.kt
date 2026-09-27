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
 * through [CorrectionMemoryFolderRanking] and [FolderDecisionPolicy], the steps
 * `DocumentDetailEnrichmentLoader.load` takes, and prints the privacy-safe report. A memory state
 * becomes V2 rules plus a stronger legacy V4 counter, so a masked conflict or a revived deleted
 * folder would show up as a wrong decision.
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
        val items = folders.map { FolderItem(id = it.id, name = it.name, createdAt = 0L) }
        val confidence = if (fixture.highConfidence) HIGH_CONFIDENCE else MEDIUM_CONFIDENCE
        val memoryFolder = rememberedFolderId(fixture.library.memory, items.map { it.id }.toSet())
            ?.let { id -> items.firstOrNull { it.id == id } }
        val decision = FolderDecisionPolicy.decide(
            categoryKey = fixture.categoryKey,
            confidence = FolderSuggestionConfidence.fromAnalysisConfidence(confidence),
            folders = items,
            memoryFolder = memoryFolder,
            preferredFolder = if (memoryFolder == null) {
                fixture.library.categoryPreference[fixture.categoryKey]
                    ?.let { id -> items.firstOrNull { it.id == id } }
            } else {
                null
            }
        )
        return when (decision) {
            is FolderDecision.ExistingFolder -> FolderObservation.Existing(decision.folder.id)
            is FolderDecision.ProposedCategory -> FolderObservation.Proposed(decision.categoryKey)
            FolderDecision.Ambiguous -> FolderObservation.Ambiguous
            FolderDecision.None -> FolderObservation.None
        }
    }

    private fun rememberedFolderId(memory: QualityMemoryState, existing: Set<Long>): Long? {
        val (rules, preferences) = when (memory) {
            QualityMemoryState.None -> return null
            // Equal V2 rules; the first folder also has the stronger legacy counter.
            is QualityMemoryState.Conflict -> memory.folderIds.map { memoryRule(it, positive = 3) } to
                listOf(MemoryFolderPreference(memory.folderIds.first(), count = 5, lastUsedAt = 0L))
            // A strong rule and counter for a folder the user has since deleted.
            is QualityMemoryState.MissingTarget -> listOf(memoryRule(memory.folderId, positive = 5)) to
                listOf(MemoryFolderPreference(memory.folderId, count = 5, lastUsedAt = 0L))
        }
        val outcome = CorrectionMemoryFolderRanking.rank(rules, preferences, existing)
        return (outcome as? MemoryFolderOutcome.Qualified)?.folderId
    }

    private fun memoryRule(folderId: Long, positive: Int) =
        MemoryFolderRule("rule-$folderId", folderId, positive, negativeCount = 0, lastUsedAt = 0L)

    private companion object {
        const val HIGH_CONFIDENCE = 0.91f
        const val MEDIUM_CONFIDENCE = 0.5f

        /**
         * Every contract case after slice 6, memory cases included. A ratchet on the count, so
         * abstaining cannot pass it.
         */
        const val CORRECT_DECISION_FLOOR = 72
    }
}
