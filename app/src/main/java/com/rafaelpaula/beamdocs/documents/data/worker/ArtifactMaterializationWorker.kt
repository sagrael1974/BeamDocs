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
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactMaterializationResult
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactMaterializer
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactDeletionRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyDeletionRecoveryReport
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OcrDerivedCacheCleanup
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OcrDerivedCacheCleanupResult
import com.rafaelpaula.beamdocs.documents.data.local.artifact.SmartSummaryCleanup
import com.rafaelpaula.beamdocs.documents.data.local.artifact.SmartSummaryCleanupResult
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/** Background-only 4E pass. Backup work wins; no in-memory flag or user progress is created. */
@HiltWorker
class ArtifactMaterializationWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val commitRecovery: ArtifactCommitJournalRecovery,
    private val legacyDeletionRecovery: LegacyArtifactDeletionRecovery,
    private val materializer: ArtifactMaterializer,
    private val smartSummaryCleanup: SmartSummaryCleanup,
    private val derivedCacheCleanup: OcrDerivedCacheCleanup,
    private val workManager: WorkManager
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val backupInProgress = workManager.getWorkInfosByTagFlow(BackupWorkContracts.WRITE_TAG)
            .first()
            .any { info -> info.state == WorkInfo.State.RUNNING || info.state == WorkInfo.State.ENQUEUED }
        if (backupInProgress) return Result.retry()
        // Recovery runs first: an unfinished commit owns bytes that materialisation would otherwise
        // walk past, and its journal must drain even in a library with nothing left to materialise.
        val recovery = commitRecovery.recover()
        // Deletion recovery comes before materialisation for the same reason: an intent that
        // outlived its document owns bytes materialisation would otherwise treat as live. The
        // coordinator's tail only ever sweeps the intents it created itself, so a process death
        // between the transaction and that tail is finished here and nowhere else.
        val legacyDeletions = legacyDeletionRecovery.runPending()
        return ArtifactMaterializationWorkerResultPolicy.toWorkResult(
            recovery = recovery,
            legacyDeletions = legacyDeletions,
            materialization = materializer.materializeBatch(),
            smartSummaryCleanup = smartSummaryCleanup.runBatch(),
            derivedCacheCleanup = derivedCacheCleanup.runBatch()
        )
    }

    companion object {
        const val UNIQUE_WORK_NAME = "artifact_materialization"
        const val KEY_MATERIALIZED = "materialized"
        const val KEY_MISSING = "missing"
        const val KEY_FAILED = "failed"
        const val KEY_PROCESSABLE_PENDING = "processable_pending"
        const val KEY_STAGING_PENDING = "staging_pending"
        const val KEY_COMMITS_RECOVERED = "commits_recovered"
        const val KEY_COMMIT_JOURNAL_OPEN = "commit_journal_open"
        const val KEY_LEGACY_DELETIONS_CLOSED = "legacy_deletions_closed"
        const val KEY_LEGACY_DELETIONS_QUARANTINED = "legacy_deletions_quarantined"
        const val KEY_LEGACY_DELETION_INTENTS_OPEN = "legacy_deletion_intents_open"
        const val KEY_LEGACY_ORPHAN_PAYLOADS_REMOVED = "legacy_orphan_payloads_removed"
        const val KEY_LEGACY_ORPHAN_TEXT_ARTIFACTS_REMOVED = "legacy_orphan_text_artifacts_removed"
        const val KEY_SMART_SUMMARIES_DELETED = "smart_summaries_deleted"
        const val KEY_SMART_SUMMARIES_FAILED = "smart_summaries_failed"
        const val KEY_DERIVED_CACHE_FILES_REMOVED = "derived_cache_files_removed"
        const val KEY_DERIVED_CACHE_FILES_FAILED = "derived_cache_files_failed"
        const val KEY_DERIVED_CACHE_ROWS_DELETED = "derived_cache_rows_deleted"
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
        legacyDeletions: LegacyDeletionRecoveryReport,
        materialization: ArtifactMaterializationResult,
        smartSummaryCleanup: SmartSummaryCleanupResult = SmartSummaryCleanupResult(deleted = 0, failed = 0),
        derivedCacheCleanup: OcrDerivedCacheCleanupResult =
            OcrDerivedCacheCleanupResult(filesRemoved = 0, filesFailed = 0, rowsDeleted = 0, needsRetry = false)
    ): ListenableWorker.Result {
        val output: Data = workDataOf(
            ArtifactMaterializationWorker.KEY_MATERIALIZED to materialization.materialized,
            ArtifactMaterializationWorker.KEY_MISSING to materialization.missing,
            ArtifactMaterializationWorker.KEY_FAILED to materialization.failed,
            ArtifactMaterializationWorker.KEY_PROCESSABLE_PENDING to materialization.processablePending,
            ArtifactMaterializationWorker.KEY_STAGING_PENDING to materialization.stagingPending,
            ArtifactMaterializationWorker.KEY_COMMITS_RECOVERED to recovery.recovered,
            ArtifactMaterializationWorker.KEY_COMMIT_JOURNAL_OPEN to recovery.remaining,
            ArtifactMaterializationWorker.KEY_LEGACY_DELETIONS_CLOSED to legacyDeletions.closed,
            ArtifactMaterializationWorker.KEY_LEGACY_DELETIONS_QUARANTINED to legacyDeletions.quarantined,
            ArtifactMaterializationWorker.KEY_LEGACY_DELETION_INTENTS_OPEN to legacyDeletions.remaining,
            ArtifactMaterializationWorker.KEY_LEGACY_ORPHAN_PAYLOADS_REMOVED to
                legacyDeletions.orphanPayloadsRemoved,
            ArtifactMaterializationWorker.KEY_LEGACY_ORPHAN_TEXT_ARTIFACTS_REMOVED to
                legacyDeletions.orphanTextArtifactsRemoved,
            ArtifactMaterializationWorker.KEY_SMART_SUMMARIES_DELETED to smartSummaryCleanup.deleted,
            ArtifactMaterializationWorker.KEY_SMART_SUMMARIES_FAILED to smartSummaryCleanup.failed,
            ArtifactMaterializationWorker.KEY_DERIVED_CACHE_FILES_REMOVED to derivedCacheCleanup.filesRemoved,
            ArtifactMaterializationWorker.KEY_DERIVED_CACHE_FILES_FAILED to derivedCacheCleanup.filesFailed,
            ArtifactMaterializationWorker.KEY_DERIVED_CACHE_ROWS_DELETED to derivedCacheCleanup.rowsDeleted
        )
        // An open journal retries on its own account. A library with no MIGRATION_PENDING rows must
        // not report success while an interrupted commit is still waiting out its grace window.
        return if (
            recovery.needsRetry ||
            legacyDeletions.needsRetry ||
            materialization.needsRetry ||
            smartSummaryCleanup.needsRetry ||
            derivedCacheCleanup.needsRetry
        ) {
            ListenableWorker.Result.retry()
        } else {
            ListenableWorker.Result.success(output)
        }
    }
}
