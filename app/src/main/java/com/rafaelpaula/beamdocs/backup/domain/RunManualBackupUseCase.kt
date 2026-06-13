package com.rafaelpaula.beamdocs.backup.domain

import android.net.Uri
import com.rafaelpaula.beamdocs.BuildConfig
import com.rafaelpaula.beamdocs.backup.data.BackupNamePolicy
import com.rafaelpaula.beamdocs.backup.data.BackupResult
import com.rafaelpaula.beamdocs.backup.data.BackupSnapshot
import com.rafaelpaula.beamdocs.backup.data.ExternalPdfBackupWriter
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class RunManualBackupUseCase @Inject constructor(
    private val documentsRepository: DocumentsRepository,
    private val foldersRepository: FoldersRepository,
    private val writer: ExternalPdfBackupWriter
) {
    suspend operator fun invoke(treeUri: Uri): BackupResult {
        return invoke(OperationalUri.from(treeUri))
    }

    suspend operator fun invoke(treeUri: OperationalUri): BackupResult {
        val now = System.currentTimeMillis()
        val snapshot = BackupSnapshot(
            sessionId = BackupNamePolicy.sessionId(now),
            backupType = "manual",
            createdAt = now,
            appVersion = BuildConfig.VERSION_NAME,
            documents = documentsRepository.getDocuments().first(),
            folders = foldersRepository.getFolders().first()
        )
        return writer.writeManualSnapshot(treeUri, snapshot)
    }
}
