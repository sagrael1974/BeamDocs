package com.rafaelpaula.beamdocs.backup.data

import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.rafaelpaula.beamdocs.backup.domain.AutoRestorePreview
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.backup.domain.BackupResult
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupResult
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.backup.data.usecase.PreviewAutoRestoreUseCase
import com.rafaelpaula.beamdocs.backup.data.usecase.RunAutoRestoreUseCase
import com.rafaelpaula.beamdocs.backup.data.usecase.RunEncryptedRestoreUseCase
import com.rafaelpaula.beamdocs.backup.data.usecase.RunManualBackupUseCase
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.common.runCatchingNonSuspending
import com.rafaelpaula.beamdocs.core.platform.backup.BackupFolderGrant
import com.rafaelpaula.beamdocs.core.platform.backup.BackupWorkContracts
import com.rafaelpaula.beamdocs.core.platform.backup.BackupRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DataBackupRepository @Inject constructor(
    private val writer: ExternalPdfBackupWriter,
    private val runManualBackup: RunManualBackupUseCase,
    private val previewAutoRestore: PreviewAutoRestoreUseCase,
    private val runAutoRestore: RunAutoRestoreUseCase,
    private val runEncryptedRestore: RunEncryptedRestoreUseCase,
    private val requestRegistry: EncryptedBackupRequestRegistry,
    private val folderAccess: SafBackupFolderAccess,
    private val workManager: WorkManager
) : BackupRepository {
    override suspend fun persistBackupFolderAccess(
        treeUri: OperationalUri,
        pickerResultFlags: Int
    ): BackupFolderGrant = folderAccess.persist(treeUri, pickerResultFlags)

    override suspend fun validateBackupFolderAccess(treeUri: OperationalUri): Boolean =
        writer.validateAccess(treeUri)

    override suspend fun runManualBackup(treeUri: OperationalUri): BackupResult =
        runManualBackup.invoke(treeUri)

    override suspend fun previewAutoRestore(treeUri: OperationalUri): List<AutoRestorePreview> =
        previewAutoRestore.invoke(treeUri)

    override suspend fun runAutoRestore(selectedRef: AutoRestoreSelectedRef): AutoRestoreResult =
        runAutoRestore.invoke(selectedRef)

    /**
     * Hands the operation to [EncryptedBackupWorker] and waits for its outcome. The wait is
     * cancellable; the work is not. If the caller's scope dies — the user leaves Settings — the
     * backup keeps writing, and only the result is no longer observed.
     *
     * [password] belongs to this call until its request is registered, and every exit before that
     * closes it: a caller cancelled while another backup holds the lock, a backup that is already
     * running. Once registered, it belongs to the worker — a caller that stops waiting must not
     * close it — and a request the worker never took is discarded when its work finishes.
     */
    override suspend fun createEncryptedBackup(
        treeUri: OperationalUri,
        password: WipeablePassword,
        includeSavedSignature: Boolean,
        onProgress: (completed: Int, total: Int) -> Unit
    ): EncryptedBackupResult {
        var registered = false
        try {
            return encryptedBackupMutex.withLock {
                createEncryptedBackupLocked(EncryptedBackupRequest(treeUri, password, includeSavedSignature), onProgress) {
                    registered = true
                }
            }
        } finally {
            if (!registered) password.close()
        }
    }

    private suspend fun createEncryptedBackupLocked(
        request: EncryptedBackupRequest,
        onProgress: (completed: Int, total: Int) -> Unit,
        onRegistered: () -> Unit
    ): EncryptedBackupResult {
        val existing = workManager.getWorkInfosForUniqueWorkFlow(
            EncryptedBackupWorker.UNIQUE_WORK_NAME
        ).first()
        if (existing.any { !it.state.isFinished }) {
            return EncryptedBackupResult(
                exported = 0,
                skipped = 0,
                error = EncryptedBackupError.CREATE_FAILED
            )
        }
        val work = OneTimeWorkRequestBuilder<EncryptedBackupWorker>()
            .addTag(BackupWorkContracts.WRITE_TAG)
            .build()
        requestRegistry.register(work.id, request)
        onRegistered()
        val enqueued = runCatchingNonSuspending {
            workManager.enqueueUniqueWork(
                EncryptedBackupWorker.UNIQUE_WORK_NAME,
                ExistingWorkPolicy.KEEP,
                work
            ).result.get()
        }.isSuccess
        if (!enqueued) {
            requestRegistry.discard(work.id)
            return EncryptedBackupResult(exported = 0, skipped = 0, error = EncryptedBackupError.CREATE_FAILED)
        }

        val finished = workManager.getWorkInfoByIdFlow(work.id)
            .filterNotNull()
            .onEach { info ->
                val total = info.progress.getInt(EncryptedBackupWorker.KEY_PROGRESS_TOTAL, 0)
                if (total > 0) {
                    onProgress(info.progress.getInt(EncryptedBackupWorker.KEY_PROGRESS_COMPLETED, 0), total)
                }
            }
            .first { info -> info.state.isFinished }
        // Work that ended before it ran never took its request; the password ends with it.
        requestRegistry.discard(work.id)

        val output = finished.outputData
        val errorName = output.getString(EncryptedBackupWorker.KEY_ERROR)
        return EncryptedBackupResult(
            exported = output.getInt(EncryptedBackupWorker.KEY_EXPORTED, 0),
            skipped = output.getInt(EncryptedBackupWorker.KEY_SKIPPED, 0),
            signatureSkipped = output.getBoolean(EncryptedBackupWorker.KEY_SIGNATURE_SKIPPED, false),
            error = when {
                errorName != null -> runCatchingNonSuspending { EncryptedBackupError.valueOf(errorName) }
                    .getOrDefault(EncryptedBackupError.CREATE_FAILED)
                finished.state == WorkInfo.State.SUCCEEDED -> null
                else -> EncryptedBackupError.CREATE_FAILED
            }
        )
    }

    override suspend fun restoreEncryptedBackup(
        source: OperationalUri,
        password: WipeablePassword
    ): EncryptedRestoreResult =
        runEncryptedRestore.invoke(source = source, password = password)

    private companion object {
        val encryptedBackupMutex = Mutex()
    }
}
