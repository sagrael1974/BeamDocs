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
     *
     * [password] passes to the implementation with the call, and the caller never closes it: the
     * implementation closes it on every exit before the backup takes it over, and the backup
     * closes it when it ends. A caller that stops waiting must not wipe a password the running
     * backup still needs.
     *
     * [includeSavedSignature] is the opt-in for this one run (BK2c); it is never remembered.
     */
    suspend fun createEncryptedBackup(
        treeUri: OperationalUri,
        password: WipeablePassword,
        includeSavedSignature: Boolean,
        onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> }
    ): EncryptedBackupResult

    /** [password] passes to the implementation with the call and is closed on every exit, cancellation included. */
    suspend fun restoreEncryptedBackup(
        source: OperationalUri,
        password: WipeablePassword
    ): EncryptedRestoreResult
}
