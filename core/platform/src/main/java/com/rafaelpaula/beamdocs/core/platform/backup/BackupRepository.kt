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
    suspend fun validateBackupFolderAccess(treeUri: OperationalUri): Boolean
    suspend fun runManualBackup(treeUri: OperationalUri): BackupResult
    suspend fun previewAutoRestore(treeUri: OperationalUri): List<AutoRestorePreview>
    suspend fun runAutoRestore(selectedRef: AutoRestoreSelectedRef): AutoRestoreResult
    suspend fun createEncryptedBackup(
        destination: OperationalUri,
        password: WipeablePassword
    ): EncryptedBackupResult

    suspend fun restoreEncryptedBackup(
        source: OperationalUri,
        password: WipeablePassword
    ): EncryptedRestoreResult
}
