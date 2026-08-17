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
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactMaterializationResult
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactMaterializer
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/** Background-only 4E pass. Backup work wins; no in-memory flag or user progress is created. */
@HiltWorker
class ArtifactMaterializationWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val materializer: ArtifactMaterializer,
    private val workManager: WorkManager
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val backupInProgress = workManager.getWorkInfosByTagFlow(BackupWorkContracts.WRITE_TAG)
            .first()
            .any { info -> info.state == WorkInfo.State.RUNNING || info.state == WorkInfo.State.ENQUEUED }
        if (backupInProgress) return Result.retry()
        return ArtifactMaterializationWorkerResultPolicy.toWorkResult(materializer.materializeBatch())
    }

    companion object {
        const val UNIQUE_WORK_NAME = "artifact_materialization"
        const val KEY_MATERIALIZED = "materialized"
        const val KEY_MISSING = "missing"
        const val KEY_FAILED = "failed"
        const val KEY_PROCESSABLE_PENDING = "processable_pending"
        const val KEY_STAGING_PENDING = "staging_pending"
        private const val BACKOFF_SECONDS = 30L

        fun createRequest(): OneTimeWorkRequest =
            OneTimeWorkRequestBuilder<ArtifactMaterializationWorker>()
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
                .build()
    }
}

internal object ArtifactMaterializationWorkerResultPolicy {
    fun toWorkResult(result: ArtifactMaterializationResult): ListenableWorker.Result {
        val output: Data = workDataOf(
            ArtifactMaterializationWorker.KEY_MATERIALIZED to result.materialized,
            ArtifactMaterializationWorker.KEY_MISSING to result.missing,
            ArtifactMaterializationWorker.KEY_FAILED to result.failed,
            ArtifactMaterializationWorker.KEY_PROCESSABLE_PENDING to result.processablePending,
            ArtifactMaterializationWorker.KEY_STAGING_PENDING to result.stagingPending
        )
        return if (result.needsRetry) ListenableWorker.Result.retry() else ListenableWorker.Result.success(output)
    }
}
