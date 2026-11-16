package com.rafaelpaula.beamdocs.backup.data

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.rafaelpaula.beamdocs.backup.data.usecase.RunAutoBackupUseCase
import com.rafaelpaula.beamdocs.backup.domain.BackupResult
import com.rafaelpaula.beamdocs.core.privacy.DocumentRef
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@HiltWorker
class AutoBackupWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val runAutoBackup: RunAutoBackupUseCase,
    private val privacyLogger: PrivacyLogger
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val documentId = inputData.getLong(KEY_DOCUMENT_ID, -1L)
        if (documentId == -1L) return Result.failure()

        val result = writeMutex.withLock {
            runAutoBackup(documentId)
        }

        val outcome = AutoBackupOutcome.decide(result, runAttemptCount)
        logResult(documentId, result, outcome)
        return outcome.toWorkerResult()
    }

    private fun logResult(
        documentId: Long,
        result: BackupResult,
        outcome: AutoBackupOutcome
    ) {
        privacyLogger.debug(
            SafeErrorCode.of("auto_backup_worker_done"),
            PrivacyMetadata.of(
                "documentRef" to DocumentRef.fromId(documentId).asMetadataValue(),
                "outcome" to PrivacySafeString.safe(outcome.logName),
                "exported" to PrivacySafeString.count(result.exported),
                "skipped" to PrivacySafeString.count(result.skipped),
                "failed" to PrivacySafeString.count(result.failed),
                "error" to PrivacySafeString.fromAllowlisted(result.errorType?.name ?: "none"),
                "attempt" to PrivacySafeString.count(runAttemptCount),
                "manifestUpdated" to PrivacySafeString.fromAllowlisted(result.manifestUpdated?.toString() ?: "na")
            )
        )
    }

    companion object {
        const val KEY_DOCUMENT_ID = "document_id"
        const val WORK_NAME_PREFIX = "auto_backup_document_"
        private val writeMutex = Mutex()

        fun getWorkName(documentId: Long) = "$WORK_NAME_PREFIX$documentId"
    }
}
