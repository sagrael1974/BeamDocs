package com.rafaelpaula.beamdocs.documents.data.worker

import androidx.work.ListenableWorker
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitRecoveryResult
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OcrDerivedCacheCleanupResult
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OrphanTextArtifactSweepResult
import com.rafaelpaula.beamdocs.documents.data.local.artifact.SmartSummaryCleanupResult
import com.rafaelpaula.beamdocs.worker.ArtifactMaterializationWorker
import com.rafaelpaula.beamdocs.worker.ArtifactMaterializationWorkerResultPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Each remaining pass is its own reason to come back: commit recovery, the OCR orphan sweep and
 * the two retirement cleanups. The pass must not report success while an interrupted commit is open.
 */
class ArtifactMaterializationWorkerResultPolicyTest {

    @Test
    fun toWorkResult_succeedsWhenNeitherTheJournalNorTheQueueHasWorkLeft() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(recovered = 2),
            orphanText = orphanText()
        )

        assertTrue(result is ListenableWorker.Result.Success)
        assertEquals(2, result.outputData.getInt(ArtifactMaterializationWorker.KEY_COMMITS_RECOVERED, -1))
        assertEquals(0, result.outputData.getInt(ArtifactMaterializationWorker.KEY_COMMIT_JOURNAL_OPEN, -1))
        // D3 group 1: the pass no longer materialises, so its five counters are gone.
        listOf("materialized", "missing", "failed", "processable_pending", "staging_pending").forEach { key ->
            assertFalse(key, result.outputData.keyValueMap.containsKey(key))
        }
    }

    @Test
    fun toWorkResult_retriesWhenRecoveryFailedAndNothingIsPending() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(failed = 1, remaining = 1),
            orphanText = orphanText()
        )

        assertTrue(result is ListenableWorker.Result.Retry)
    }

    @Test
    fun toWorkResult_retriesWhenTheOnlyJournalWorkIsDeferredByTheGraceWindow() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(deferred = 1, remaining = 1),
            orphanText = orphanText()
        )

        assertTrue(result is ListenableWorker.Result.Retry)
    }

    @Test
    fun toWorkResult_reportsTheOrphanTextSweepAndDropsTheLegacyDeletionCounters() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(),
            orphanText = orphanText(removed = 3)
        )

        assertTrue(result is ListenableWorker.Result.Success)
        assertEquals(3, result.outputData.getInt(ArtifactMaterializationWorker.KEY_ORPHAN_TEXT_ARTIFACTS_REMOVED, -1))
        // D3 group 2: no legacy deletion is left to recover, so its counters are gone.
        listOf(
            "legacy_deletions_closed",
            "legacy_deletions_quarantined",
            "legacy_deletion_intents_open",
            "legacy_orphan_payloads_removed",
            "legacy_orphan_text_artifacts_removed"
        ).forEach { key ->
            assertFalse(key, result.outputData.keyValueMap.containsKey(key))
        }
    }

    /** A reader inside the gate skipped the sweep, so the pass has to come back for it. */
    @Test
    fun toWorkResult_retriesWhenTheOrphanTextSweepFoundAReaderInside() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(),
            orphanText = OrphanTextArtifactSweepResult.READER_BUSY
        )

        assertTrue(result is ListenableWorker.Result.Retry)
    }

    @Test
    fun toWorkResult_reportsTheDerivedCacheRetirementAsCounts() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(),
            orphanText = orphanText(),
            derivedCacheCleanup = OcrDerivedCacheCleanupResult(
                filesRemoved = 4,
                filesFailed = 1,
                rowsDeleted = 2,
                needsRetry = false
            )
        )

        assertTrue(result is ListenableWorker.Result.Success)
        assertEquals(4, result.outputData.getInt(ArtifactMaterializationWorker.KEY_DERIVED_CACHE_FILES_REMOVED, -1))
        assertEquals(1, result.outputData.getInt(ArtifactMaterializationWorker.KEY_DERIVED_CACHE_FILES_FAILED, -1))
        assertEquals(2, result.outputData.getInt(ArtifactMaterializationWorker.KEY_DERIVED_CACHE_ROWS_DELETED, -1))
    }

    @Test
    fun toWorkResult_retriesWhenTheDerivedCacheRetirementMadeProgressWithMoreLeft() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(),
            orphanText = orphanText(),
            derivedCacheCleanup = OcrDerivedCacheCleanupResult(
                filesRemoved = 64,
                filesFailed = 0,
                rowsDeleted = 0,
                needsRetry = true
            )
        )

        assertTrue(result is ListenableWorker.Result.Retry)
    }

    @Test
    fun toWorkResult_retriesWhenASmartSummaryCleanupFailed() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(),
            orphanText = orphanText(),
            smartSummaryCleanup = SmartSummaryCleanupResult(deleted = 1, failed = 1)
        )

        assertTrue(result is ListenableWorker.Result.Retry)
    }

    @Test
    fun toWorkResult_succeedsWhenEveryRemainingPassIsDone() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(recovered = 1),
            orphanText = orphanText(removed = 1),
            smartSummaryCleanup = SmartSummaryCleanupResult(deleted = 2, failed = 0),
            derivedCacheCleanup = OcrDerivedCacheCleanupResult(
                filesRemoved = 1,
                filesFailed = 0,
                rowsDeleted = 1,
                needsRetry = false
            )
        )

        assertTrue(result is ListenableWorker.Result.Success)
        assertEquals(2, result.outputData.getInt(ArtifactMaterializationWorker.KEY_SMART_SUMMARIES_DELETED, -1))
    }

    private fun orphanText(removed: Int = 0) = OrphanTextArtifactSweepResult(removed = removed, readerBusy = false)

    private fun recovery(
        recovered: Int = 0,
        deferred: Int = 0,
        failed: Int = 0,
        remaining: Int = 0
    ) = ArtifactCommitRecoveryResult(
        recovered = recovered,
        deferred = deferred,
        failed = failed,
        remaining = remaining
    )
}
