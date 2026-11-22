package com.rafaelpaula.beamdocs.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.rafaelpaula.beamdocs.core.platform.backup.BackupWorkContracts
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitRecoveryResult
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OcrDerivedCacheCleanup
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OcrDerivedCacheCleanupResult
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OrphanTextArtifactSweep
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OrphanTextArtifactSweepResult
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OrphanThumbnailKeptReason
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OrphanThumbnailSweep
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OrphanThumbnailSweepResult
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Background-only artifact maintenance pass. Backup work wins; no in-memory flag or user progress
 * is created.
 *
 * The name is historical and stays, because WorkManager persists worker class names: since D3
 * group 1 the pass no longer materialises legacy artifacts, and since group 2 there is no legacy
 * deletion left to recover. It keeps commit recovery, the OCR orphan sweep, the orphan thumbnail
 * sweep (SEC2b) and one retirement cleanup, the OCR derived cache.
 */
@HiltWorker
class ArtifactMaterializationWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val commitRecovery: ArtifactCommitJournalRecovery,
    private val orphanTextSweep: OrphanTextArtifactSweep,
    private val orphanThumbnailSweep: OrphanThumbnailSweep,
    private val derivedCacheCleanup: OcrDerivedCacheCleanup,
    private val workManager: WorkManager
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val backupInProgress = workManager.getWorkInfosByTagFlow(BackupWorkContracts.WRITE_TAG)
            .first()
            .any { info -> info.state == WorkInfo.State.RUNNING || info.state == WorkInfo.State.ENQUEUED }
        if (backupInProgress) return Result.retry()
        // Recovery runs first: an unfinished commit owns bytes, and its journal must drain even in a
        // library with nothing else to do.
        val recovery = commitRecovery.recover()
        // A process death between a deleting transaction and its tail leaves OCR text files no
        // journal names; their file names are what this sweep reads back.
        val orphanText = orphanTextSweep.run()
        // Thumbnails earlier builds left with a DELETED row and no owner (SEC2b); after recovery, so
        // a commit recovery can still decide is never taken from it.
        val orphanThumbnails = orphanThumbnailSweep.run()
        return ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery,
            orphanText = orphanText,
            orphanThumbnails = orphanThumbnails,
            derivedCacheCleanup = derivedCacheCleanup.runBatch()
        )
    }

    companion object {
        const val UNIQUE_WORK_NAME = "artifact_materialization"
        const val KEY_COMMITS_RECOVERED = "commits_recovered"
        const val KEY_COMMIT_JOURNAL_OPEN = "commit_journal_open"
        const val KEY_ORPHAN_TEXT_ARTIFACTS_REMOVED = "orphan_text_artifacts_removed"
        const val KEY_DERIVED_CACHE_FILES_REMOVED = "derived_cache_files_removed"
        const val KEY_DERIVED_CACHE_FILES_FAILED = "derived_cache_files_failed"
        const val KEY_ORPHAN_THUMBNAILS_REMOVED = "orphan_thumbnails_removed"

        /** One count per [OrphanThumbnailKeptReason]; counts only, never a name or an id. */
        fun orphanThumbnailsKeptKey(reason: OrphanThumbnailKeptReason): String =
            "orphan_thumbnails_kept_${reason.name.lowercase()}"

        private const val BACKOFF_SECONDS = 30L

        fun createRequest(): OneTimeWorkRequest =
            OneTimeWorkRequestBuilder<ArtifactMaterializationWorker>()
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
                .build()
    }
}

internal object ArtifactMaterializationWorkerResultPolicy {
    fun toWorkResult(
        recovery: ArtifactCommitRecoveryResult,
        orphanText: OrphanTextArtifactSweepResult,
        orphanThumbnails: OrphanThumbnailSweepResult = OrphanThumbnailSweepResult.NOTHING,
        derivedCacheCleanup: OcrDerivedCacheCleanupResult =
            OcrDerivedCacheCleanupResult(filesRemoved = 0, filesFailed = 0, needsRetry = false)
    ): ListenableWorker.Result {
        val counts = listOf(
            ArtifactMaterializationWorker.KEY_COMMITS_RECOVERED to recovery.recovered,
            ArtifactMaterializationWorker.KEY_COMMIT_JOURNAL_OPEN to recovery.remaining,
            ArtifactMaterializationWorker.KEY_ORPHAN_TEXT_ARTIFACTS_REMOVED to orphanText.removed,
            ArtifactMaterializationWorker.KEY_DERIVED_CACHE_FILES_REMOVED to derivedCacheCleanup.filesRemoved,
            ArtifactMaterializationWorker.KEY_DERIVED_CACHE_FILES_FAILED to derivedCacheCleanup.filesFailed,
            ArtifactMaterializationWorker.KEY_ORPHAN_THUMBNAILS_REMOVED to orphanThumbnails.removed
        ) + OrphanThumbnailKeptReason.entries.map { reason ->
            ArtifactMaterializationWorker.orphanThumbnailsKeptKey(reason) to orphanThumbnails.keptFor(reason)
        }
        val output: Data = workDataOf(*counts.toTypedArray())
        // An open journal retries on its own account: the pass must not report success while an
        // interrupted commit is still waiting out its grace window.
        val needsRetry = recovery.needsRetry || orphanText.needsRetry || orphanThumbnails.needsRetry ||
            derivedCacheCleanup.needsRetry
        return if (needsRetry) {
            ListenableWorker.Result.retry()
        } else {
            ListenableWorker.Result.success(output)
        }
    }
}
