package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.backup.domain.AutoRestorePreview
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreResult
import com.rafaelpaula.beamdocs.backup.domain.AutoRestoreSelectedRef
import com.rafaelpaula.beamdocs.backup.domain.BackupResult
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupResult
import com.rafaelpaula.beamdocs.backup.domain.EncryptedRestoreResult
import com.rafaelpaula.beamdocs.backup.data.usecase.PreviewAutoRestoreUseCase
import com.rafaelpaula.beamdocs.backup.data.usecase.RunAutoRestoreUseCase
import com.rafaelpaula.beamdocs.backup.data.usecase.RunEncryptedBackupUseCase
import com.rafaelpaula.beamdocs.backup.data.usecase.RunEncryptedRestoreUseCase
import com.rafaelpaula.beamdocs.backup.data.usecase.RunManualBackupUseCase
import com.rafaelpaula.beamdocs.backup.domain.WipeablePassword
import com.rafaelpaula.beamdocs.core.platform.backup.BackupRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DataBackupRepository @Inject constructor(
    private val writer: ExternalPdfBackupWriter,
    private val runManualBackup: RunManualBackupUseCase,
    private val previewAutoRestore: PreviewAutoRestoreUseCase,
    private val runAutoRestore: RunAutoRestoreUseCase,
    private val runEncryptedBackup: RunEncryptedBackupUseCase,
    private val runEncryptedRestore: RunEncryptedRestoreUseCase
) : BackupRepository {
    override suspend fun validateBackupFolderAccess(treeUri: OperationalUri): Boolean =
        writer.validateAccess(treeUri)

    override suspend fun runManualBackup(treeUri: OperationalUri): BackupResult =
        runManualBackup.invoke(treeUri)

    override suspend fun previewAutoRestore(treeUri: OperationalUri): List<AutoRestorePreview> =
        previewAutoRestore.invoke(treeUri)

    override suspend fun runAutoRestore(selectedRef: AutoRestoreSelectedRef): AutoRestoreResult =
        runAutoRestore.invoke(selectedRef)

    override suspend fun createEncryptedBackup(
        destination: OperationalUri,
        password: WipeablePassword
    ): EncryptedBackupResult =
        runEncryptedBackup.invoke(destination = destination, password = password)

    override suspend fun restoreEncryptedBackup(
        source: OperationalUri,
        password: WipeablePassword
    ): EncryptedRestoreResult =
        runEncryptedRestore.invoke(source = source, password = password)
}
