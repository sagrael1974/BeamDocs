package com.rafaelpaula.beamdocs.core.platform.backup

import com.rafaelpaula.beamdocs.backup.domain.AutoRestorePreview
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.backup.domain.BackupResult
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupResult
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri

interface BackupRepository {
    /**
     * Persists access to a picked backup folder. [pickerResultFlags] are the grant flags the
     * picker returned; the implementation normalises them, takes the persistable permission and
     * resolves the folder name on its own IO dispatcher.
     */
    suspend fun persistBackupFolderAccess(
        treeUri: OperationalUri,
        pickerResultFlags: Int
    ): BackupFolderGrant

    suspend fun validateBackupFolderAccess(treeUri: OperationalUri): Boolean
    suspend fun runManualBackup(treeUri: OperationalUri): BackupResult
    suspend fun previewAutoRestore(treeUri: OperationalUri): List<AutoRestorePreview>
    suspend fun runAutoRestore(selectedRef: AutoRestoreSelectedRef): AutoRestoreResult
    /**
     * Runs the encrypted backup outside the caller's scope: cancelling the coroutine that awaits
     * the result stops the waiting, not the backup. [onProgress] reports completed/total documents.
     *
     * [treeUri] is the remembered backup folder; the archive's own name is chosen inside.
     */
    suspend fun createEncryptedBackup(
        treeUri: OperationalUri,
        password: WipeablePassword,
        onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> }
    ): EncryptedBackupResult

    suspend fun restoreEncryptedBackup(
        source: OperationalUri,
        password: WipeablePassword
    ): EncryptedRestoreResult
}
