package com.rafaelpaula.beamdocs.worker

import androidx.work.ListenableWorker
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitRecoveryResult
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OcrDerivedCacheCleanupResult
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OrphanTextArtifactSweepResult
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OrphanThumbnailKeptReason
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OrphanThumbnailSweepResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Each remaining pass is its own reason to come back: commit recovery, the OCR orphan sweep and
 * the OCR derived-cache retirement. The pass must not report success while an interrupted commit is
 * open.
 */
class ArtifactMaterializationWorkerResultPolicyTest {

    @Test
    fun toWorkResult_succeedsWhenNeitherTheJournalNorTheQueueHasWorkLeft() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(recovered = 2),
            orphanText = orphanText(),
            orphanThumbnails = OrphanThumbnailSweepResult.NOTHING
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
            orphanText = orphanText(),
            orphanThumbnails = OrphanThumbnailSweepResult.NOTHING
        )

        assertTrue(result is ListenableWorker.Result.Retry)
    }

    @Test
    fun toWorkResult_retriesWhenTheOnlyJournalWorkIsDeferredByTheGraceWindow() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(deferred = 1, remaining = 1),
            orphanText = orphanText(),
            orphanThumbnails = OrphanThumbnailSweepResult.NOTHING
        )

        assertTrue(result is ListenableWorker.Result.Retry)
    }

    @Test
    fun toWorkResult_reportsTheOrphanTextSweepAndDropsTheLegacyDeletionCounters() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(),
            orphanText = orphanText(removed = 3),
            orphanThumbnails = OrphanThumbnailSweepResult.NOTHING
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
            orphanText = OrphanTextArtifactSweepResult.READER_BUSY,
            orphanThumbnails = OrphanThumbnailSweepResult.NOTHING
        )

        assertTrue(result is ListenableWorker.Result.Retry)
    }

    @Test
    fun toWorkResult_reportsTheDerivedCacheRetirementAsCounts() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(),
            orphanText = orphanText(),
            orphanThumbnails = OrphanThumbnailSweepResult.NOTHING,
            derivedCacheCleanup = OcrDerivedCacheCleanupResult(
                filesRemoved = 4,
                filesFailed = 1,
                needsRetry = false
            )
        )

        assertTrue(result is ListenableWorker.Result.Success)
        assertEquals(4, result.outputData.getInt(ArtifactMaterializationWorker.KEY_DERIVED_CACHE_FILES_REMOVED, -1))
        assertEquals(1, result.outputData.getInt(ArtifactMaterializationWorker.KEY_DERIVED_CACHE_FILES_FAILED, -1))
    }

    @Test
    fun toWorkResult_retriesWhenTheDerivedCacheRetirementMadeProgressWithMoreLeft() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(),
            orphanText = orphanText(),
            orphanThumbnails = OrphanThumbnailSweepResult.NOTHING,
            derivedCacheCleanup = OcrDerivedCacheCleanupResult(
                filesRemoved = 64,
                filesFailed = 0,
                needsRetry = true
            )
        )

        assertTrue(result is ListenableWorker.Result.Retry)
    }

    @Test
    fun toWorkResult_succeedsWhenEveryRemainingPassIsDone() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(recovered = 1),
            orphanText = orphanText(removed = 1),
            orphanThumbnails = OrphanThumbnailSweepResult.NOTHING,
            derivedCacheCleanup = OcrDerivedCacheCleanupResult(
                filesRemoved = 1,
                filesFailed = 0,
                needsRetry = false
            )
        )

        assertTrue(result is ListenableWorker.Result.Success)
        // D3 group 4 removed the smart-summary cleanup, group 5 the derived-cache rows: their
        // counters are gone.
        listOf("smart_summaries_deleted", "smart_summaries_failed", "derived_cache_rows_deleted").forEach { key ->
            assertFalse(key, result.outputData.keyValueMap.containsKey(key))
        }
    }

    /** SEC2b: removed and kept-per-reason counts, and nothing else, on a successful run. */
    @Test
    fun toWorkResult_reportsTheOrphanThumbnailSweepAsCountsPerReason() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(),
            orphanText = orphanText(),
            orphanThumbnails = OrphanThumbnailSweepResult(
                removed = 2,
                kept = mapOf(OrphanThumbnailKeptReason.OWNED to 3, OrphanThumbnailKeptReason.TEMPORARY to 1),
                readerBusy = false
            )
        )

        assertTrue(result is ListenableWorker.Result.Success)
        val output = result.outputData
        assertEquals(2, output.getInt(ArtifactMaterializationWorker.KEY_ORPHAN_THUMBNAILS_REMOVED, -1))
        OrphanThumbnailKeptReason.entries.forEach { reason ->
            val expected = when (reason) {
                OrphanThumbnailKeptReason.OWNED -> 3
                OrphanThumbnailKeptReason.TEMPORARY -> 1
                else -> 0
            }
            assertEquals(
                reason.name,
                expected,
                output.getInt(ArtifactMaterializationWorker.orphanThumbnailsKeptKey(reason), -1)
            )
        }
        // Counts only: every value is an Int.
        assertTrue(output.keyValueMap.values.all { it is Int })
    }

    /** A reader inside the gate stopped the thumbnail sweep: retry, and no counts on a retried run. */
    @Test
    fun toWorkResult_retriesWithoutCountsWhenTheThumbnailSweepFoundAReaderInside() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(),
            orphanText = orphanText(),
            orphanThumbnails = OrphanThumbnailSweepResult.READER_BUSY
        )

        assertTrue(result is ListenableWorker.Result.Retry)
        assertTrue(result.outputData.keyValueMap.isEmpty())
    }

    /** Kept files, failed deletions and a full batch are housekeeping, never a reason to retry. */
    @Test
    fun toWorkResult_doesNotRetryForKeptOrUndeletableThumbnails() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(),
            orphanText = orphanText(),
            orphanThumbnails = OrphanThumbnailSweepResult(
                removed = 0,
                kept = mapOf(
                    OrphanThumbnailKeptReason.DELETE_FAILED to 1,
                    OrphanThumbnailKeptReason.BATCH_FULL to 5
                ),
                readerBusy = false
            )
        )

        assertTrue(result is ListenableWorker.Result.Success)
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
