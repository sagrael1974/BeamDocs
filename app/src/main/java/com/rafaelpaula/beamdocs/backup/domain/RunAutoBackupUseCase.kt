package com.rafaelpaula.beamdocs.backup.domain

import com.rafaelpaula.beamdocs.BuildConfig
import com.rafaelpaula.beamdocs.backup.data.AutoBackupDocument
import com.rafaelpaula.beamdocs.backup.data.BackupErrorType
import com.rafaelpaula.beamdocs.backup.data.BackupResult
import com.rafaelpaula.beamdocs.backup.data.ExternalPdfBackupWriter
import com.rafaelpaula.beamdocs.core.preferences.BackupFolderAccessState
import com.rafaelpaula.beamdocs.core.preferences.BackupLastOutcomeState
import com.rafaelpaula.beamdocs.core.preferences.SettingsRepository
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class RunAutoBackupUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val documentsRepository: DocumentsRepository,
    private val foldersRepository: FoldersRepository,
    private val writer: ExternalPdfBackupWriter
) {
    suspend operator fun invoke(documentId: Long): BackupResult {
        val settings = settingsRepository.backupSettingsFlow.first()
        if (!settings.autoBackupEnabled) {
            return BackupResult(0, 0, 0)
        }
        val treeUri = settings.treeUri?.takeIf { it.isNotBlank() }
            ?: return BackupResult(0, 1, 0, BackupErrorType.NO_FOLDER)

        val document = documentsRepository.getDocument(documentId)
            ?: return BackupResult(0, 1, 0)
        if (document.isPending) {
            return BackupResult(0, 1, 0)
        }

        val folderName = document.folderId?.let { foldersRepository.getFolderById(it)?.name }
        val result = writer.writeAutoDocument(
            treeUri = OperationalUri.fromPersistedSafToken(treeUri),
            backupDocument = AutoBackupDocument(
                document = document,
                folderName = folderName,
                createdAt = System.currentTimeMillis(),
                appVersion = BuildConfig.VERSION_NAME
            )
        )
        persistOutcome(result)
        return result
    }

    private suspend fun persistOutcome(result: BackupResult) {
        val outcome = when {
            result.errorType != null && result.exported == 0 -> BackupLastOutcomeState.FAILED
            result.hasIssues -> BackupLastOutcomeState.COMPLETED_WITH_ISSUES
            else -> BackupLastOutcomeState.COMPLETED
        }
        if (result.errorType == BackupErrorType.ACCESS_LOST) {
            settingsRepository.updateBackupFolderAccessState(BackupFolderAccessState.ACCESS_LOST)
        }
        settingsRepository.updateBackupOutcome(
            outcome = outcome,
            exportedCount = result.exported,
            skippedCount = result.skipped,
            failedCount = result.failed,
            errorType = result.errorType?.name,
            initialFullBackupCompleted = false
        )
    }
}
