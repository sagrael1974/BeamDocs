package com.rafaelpaula.beamdocs.documents.data.worker

import androidx.work.ListenableWorker
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitRecoveryResult
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactMaterializationResult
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
            materialization = materialization()
        )

        assertTrue(result is ListenableWorker.Result.Retry)
    }

    @Test
    fun toWorkResult_retriesWhenTheOnlyJournalWorkIsDeferredByTheGraceWindow() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(deferred = 1, remaining = 1),
            materialization = materialization()
        )

        assertTrue(result is ListenableWorker.Result.Retry)
    }

    @Test
    fun toWorkResult_retriesWhenMaterializationStillHasPendingRows() {
        val result = ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery(),
            materialization = materialization(processablePending = 4)
        )

        assertTrue(result is ListenableWorker.Result.Retry)
    }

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
