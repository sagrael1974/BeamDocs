package com.rafaelpaula.beamdocs.worker

import androidx.work.ListenableWorker
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitRecoveryResult
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OcrDerivedCacheCleanupResult
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OrphanTextArtifactSweepResult
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OrphanThumbnailSweepResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The order of one artifact maintenance pass: a backup in progress stops everything; otherwise
 * commit recovery runs before either orphan sweep (SEC2b: a file recovery can still decide about is
 * never swept underneath it), and the derived-cache retirement runs last.
 */
class ArtifactMaintenancePassTest {

    private val steps = mutableListOf<String>()

    @Test
    fun recoveryRunsBeforeTheOrphanSweepsAndTheDerivedCacheRunsLast() = runTest {
        val result = pass(backupInProgress = false)

        assertTrue(result is ListenableWorker.Result.Success)
        assertEquals(listOf("backup", "recovery", "orphanText", "orphanThumbnails", "derivedCache"), steps)
    }

    @Test
    fun aBackupInProgressRetriesAndRunsNoStep() = runTest {
        val result = pass(backupInProgress = true)

        assertTrue(result is ListenableWorker.Result.Retry)
        assertEquals(listOf("backup"), steps)
    }

    private suspend fun pass(backupInProgress: Boolean) = ArtifactMaintenancePass.run(
        backupInProgress = { steps += "backup"; backupInProgress },
        recoverCommits = {
            steps += "recovery"
            ArtifactCommitRecoveryResult(recovered = 0, deferred = 0, failed = 0, remaining = 0)
        },
        sweepOrphanText = {
            steps += "orphanText"
            OrphanTextArtifactSweepResult(removed = 0, readerBusy = false)
        },
        sweepOrphanThumbnails = {
            steps += "orphanThumbnails"
            OrphanThumbnailSweepResult.NOTHING
        },
        cleanDerivedCache = {
            steps += "derivedCache"
            OcrDerivedCacheCleanupResult(filesRemoved = 0, filesFailed = 0, needsRetry = false)
        }
    )
}