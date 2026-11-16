package com.rafaelpaula.beamdocs.backup.data

import androidx.work.ListenableWorker
import com.rafaelpaula.beamdocs.backup.domain.BackupErrorType
import com.rafaelpaula.beamdocs.backup.domain.BackupResult

/**
 * What one auto-backup run tells WorkManager. [logName] is the `outcome` value of the
 * `auto_backup_worker_done` privacy event, so the log always names the result the worker returned.
 */
internal enum class AutoBackupOutcome(val logName: String) {
    SUCCESS("success"),
    RETRY("retry"),
    FAILURE("failure");

    fun toWorkerResult(): ListenableWorker.Result = when (this) {
        SUCCESS -> ListenableWorker.Result.success()
        RETRY -> ListenableWorker.Result.retry()
        FAILURE -> ListenableWorker.Result.failure()
    }

    companion object {
        /**
         * The only place that decides retry versus failure for auto-backup. Lost folder access never
         * retries; any other error, an unwritten manifest after an export, or a failed copy retries
         * while [runAttemptCount] (0 on the first run) is below [MAX_RETRY_ATTEMPTS], then fails.
         */
        fun decide(result: BackupResult, runAttemptCount: Int): AutoBackupOutcome {
            val mayRetry = runAttemptCount < MAX_RETRY_ATTEMPTS
            return when {
                result.errorType == BackupErrorType.ACCESS_LOST -> FAILURE
                result.errorType != null -> if (mayRetry) RETRY else FAILURE
                result.exported > 0 && result.manifestUpdated == false -> if (mayRetry) RETRY else FAILURE
                result.failed > 0 -> if (mayRetry) RETRY else FAILURE
                else -> SUCCESS
            }
        }

        const val MAX_RETRY_ATTEMPTS = 2
    }
}
