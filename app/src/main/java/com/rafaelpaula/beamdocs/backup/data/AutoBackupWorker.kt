package com.rafaelpaula.beamdocs.backup.data

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.rafaelpaula.beamdocs.backup.domain.RunAutoBackupUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import timber.log.Timber

@HiltWorker
class AutoBackupWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val runAutoBackup: RunAutoBackupUseCase
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val documentId = inputData.getLong(KEY_DOCUMENT_ID, -1L)
        if (documentId == -1L) return Result.failure()

        val result = writeMutex.withLock {
            runAutoBackup(documentId)
        }

        val workerResult = when {
            result.errorType == BackupErrorType.ACCESS_LOST -> Result.failure()
            result.errorType != null && runAttemptCount < MAX_RETRY_ATTEMPTS -> Result.retry()
            result.errorType != null -> Result.failure()
            result.exported > 0 && result.manifestUpdated == false && runAttemptCount < MAX_RETRY_ATTEMPTS -> Result.retry()
            result.exported > 0 && result.manifestUpdated == false -> Result.failure()
            result.failed > 0 && runAttemptCount < MAX_RETRY_ATTEMPTS -> Result.retry()
            result.failed > 0 -> Result.failure()
            else -> Result.success()
        }
        logResult(documentId, result, workerResult)
        return workerResult
    }

    private fun logResult(
        documentId: Long,
        result: BackupResult,
        workerResult: Result
    ) {
        val outcome = when (workerResult) {
            is Result.Failure -> "failure"
            is Result.Retry -> "retry"
            is Result.Success -> "success"
            else -> "unknown"
        }
        Timber.d(
            "Auto backup worker result documentId=%s outcome=%s exported=%s skipped=%s failed=%s error=%s attempt=%s manifestUpdated=%s",
            documentId,
            outcome,
            result.exported,
            result.skipped,
            result.failed,
            result.errorType?.name ?: "none",
            runAttemptCount,
            result.manifestUpdated?.toString() ?: "n/a"
        )
    }

    companion object {
        const val KEY_DOCUMENT_ID = "document_id"
        const val WORK_NAME_PREFIX = "auto_backup_document_"
        private const val MAX_RETRY_ATTEMPTS = 2
        private val writeMutex = Mutex()

        fun getWorkName(documentId: Long) = "$WORK_NAME_PREFIX$documentId"
    }
}
