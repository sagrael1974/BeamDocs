package com.rafaelpaula.beamdocs.documents.data.worker

import androidx.work.ListenableWorker
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitRecoveryResult
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactMaterializationResult
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyDeletionRecoveryReport
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OcrDerivedCacheCleanupResult
import com.rafaelpaula.beamdocs.worker.ArtifactMaterializationWorker
import com.rafaelpaula.beamdocs.worker.ArtifactMaterializationWorkerResultPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The journal is a second, independent reason to come back: a library with nothing left to
 * materialise must not report success while an interrupted commit is still open.
 */
class ArtifactMaterializationWorkerResultPolicyTest {

    @Test
    fun toWorkResult_succeedsWhenNeitherTheJournalNorTheQueueHasWorkLeft() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(recovered = 2),
            legacyDeletions = legacyDeletions(),
            materialization = materialization()
        )

        assertTrue(result is ListenableWorker.Result.Success)
        assertEquals(2, result.outputData.getInt(ArtifactMaterializationWorker.KEY_COMMITS_RECOVERED, -1))
        assertEquals(0, result.outputData.getInt(ArtifactMaterializationWorker.KEY_COMMIT_JOURNAL_OPEN, -1))
        assertEquals(3, result.outputData.getInt(ArtifactMaterializationWorker.KEY_MATERIALIZED, -1))
    }

    @Test
    fun toWorkResult_retriesWhenRecoveryFailedAndNothingIsPending() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(failed = 1, remaining = 1),
            legacyDeletions = legacyDeletions(),
            materialization = materialization()
        )

        assertTrue(result is ListenableWorker.Result.Retry)
    }

    @Test
    fun toWorkResult_retriesWhenTheOnlyJournalWorkIsDeferredByTheGraceWindow() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(deferred = 1, remaining = 1),
            legacyDeletions = legacyDeletions(),
            materialization = materialization()
        )

        assertTrue(result is ListenableWorker.Result.Retry)
    }

    @Test
    fun toWorkResult_retriesWhenMaterializationStillHasPendingRows() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(),
            legacyDeletions = legacyDeletions(),
            materialization = materialization(processablePending = 4)
        )

        assertTrue(result is ListenableWorker.Result.Retry)
    }

    @Test
    fun toWorkResult_reportsTheLegacyDeletionSweepAlongsideTheJournal() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(),
            legacyDeletions = legacyDeletions(deleted = 2, alreadyGone = 1, quarantined = 3),
            materialization = materialization()
        )

        assertTrue(result is ListenableWorker.Result.Success)
        assertEquals(
            3,
            result.outputData.getInt(ArtifactMaterializationWorker.KEY_LEGACY_DELETIONS_CLOSED, -1)
        )
        assertEquals(
            3,
            result.outputData.getInt(ArtifactMaterializationWorker.KEY_LEGACY_DELETIONS_QUARANTINED, -1)
        )
    }

    @Test
    fun toWorkResult_retriesWhenADeletionIntentFailedTransiently() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(),
            legacyDeletions = legacyDeletions(retryable = 1),
            materialization = materialization()
        )

        assertTrue(result is ListenableWorker.Result.Retry)
    }

    @Test
    fun toWorkResult_retriesWhenTheDeletionBacklogOutranTheBatchLimit() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(),
            legacyDeletions = legacyDeletions(deleted = 1, remaining = 5),
            materialization = materialization()
        )

        assertTrue(result is ListenableWorker.Result.Retry)
    }

    /** A refused payload stays open on purpose; coming back for it would never end. */
    @Test
    fun toWorkResult_succeedsWhenTheOnlyOpenIntentsAreQuarantined() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(),
            legacyDeletions = legacyDeletions(quarantined = 2, remaining = 2),
            materialization = materialization()
        )

        assertTrue(result is ListenableWorker.Result.Success)
        assertEquals(
            2,
            result.outputData.getInt(
                ArtifactMaterializationWorker.KEY_LEGACY_DELETION_INTENTS_OPEN,
                -1
            )
        )
    }

    @Test
    fun toWorkResult_reportsTheDerivedCacheRetirementAsCounts() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(),
            legacyDeletions = legacyDeletions(),
            materialization = materialization(),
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
            legacyDeletions = legacyDeletions(),
            materialization = materialization(),
            derivedCacheCleanup = OcrDerivedCacheCleanupResult(
                filesRemoved = 64,
                filesFailed = 0,
                rowsDeleted = 0,
                needsRetry = true
            )
        )

        assertTrue(result is ListenableWorker.Result.Retry)
    }

    private fun legacyDeletions(
        deleted: Int = 0,
        shared: Int = 0,
        alreadyGone: Int = 0,
        quarantined: Int = 0,
        retryable: Int = 0,
        remaining: Int = 0
    ) = LegacyDeletionRecoveryReport(
        deleted = deleted,
        shared = shared,
        alreadyGone = alreadyGone,
        quarantined = quarantined,
        retryable = retryable,
        remaining = remaining
    )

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

    private fun materialization(processablePending: Int = 0) = ArtifactMaterializationResult(
        materialized = 3,
        missing = 0,
        failed = 0,
        processablePending = processablePending,
        stagingPending = 0
    )
}
