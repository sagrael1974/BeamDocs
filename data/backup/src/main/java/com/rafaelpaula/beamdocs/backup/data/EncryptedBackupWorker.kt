package com.rafaelpaula.beamdocs.backup.data

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.rafaelpaula.beamdocs.backup.data.usecase.RunEncryptedBackupUseCase
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.PrivacyMetadata
import com.rafaelpaula.beamdocs.core.privacy.PrivacySafeString
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.core.platform.backup.BackupWorkContracts
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Runs an encrypted backup outside the Settings ViewModel.
 *
 * A whole-library backup is a multi-minute operation; in `viewModelScope` it died the moment the
 * user navigated away from Settings, mid-write. Here it survives leaving the screen — but only for
 * as long as the process lives, because the password is deliberately process-local (see
 * [EncryptedBackupRequestRegistry]).
 */
@HiltWorker
class EncryptedBackupWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val runEncryptedBackup: RunEncryptedBackupUseCase,
    private val requestRegistry: EncryptedBackupRequestRegistry,
    private val privacyLogger: PrivacyLogger
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // No request means the process restarted after the work was enqueued. Retrying could only
        // spin forever — the registry is empty by construction — so this is a terminal failure.
        val request = requestRegistry.take(id) ?: return Result.failure(
            errorData(EncryptedBackupError.CREATE_FAILED)
        )

        val result = runEncryptedBackup(
            treeUri = request.treeUri,
            password = request.password
        ) { completed, total ->
            setProgressAsync(
                workDataOf(
                    KEY_PROGRESS_COMPLETED to completed,
                    KEY_PROGRESS_TOTAL to total
                )
            )
        }

        val output = workDataOf(
            KEY_EXPORTED to result.exported,
            KEY_SKIPPED to result.skipped,
            KEY_ERROR to result.error?.name
        )
        privacyLogger.debug(
            SafeErrorCode.of("encrypted_backup_worker_done"),
            PrivacyMetadata.of(
                "exported" to PrivacySafeString.count(result.exported),
                "skipped" to PrivacySafeString.count(result.skipped),
                "error" to PrivacySafeString.fromAllowlisted(result.error?.name ?: "none")
            )
        )
        return if (result.error == null) Result.success(output) else Result.failure(output)
    }

    private fun errorData(error: EncryptedBackupError): Data =
        workDataOf(
            KEY_EXPORTED to 0,
            KEY_SKIPPED to 0,
            KEY_ERROR to error.name
        )

    companion object {
        const val UNIQUE_WORK_NAME = BackupWorkContracts.ENCRYPTED_UNIQUE_WORK_NAME
        const val KEY_EXPORTED = "exported"
        const val KEY_SKIPPED = "skipped"
        const val KEY_ERROR = "error"
        const val KEY_PROGRESS_COMPLETED = "progress_completed"
        const val KEY_PROGRESS_TOTAL = "progress_total"
    }
}
