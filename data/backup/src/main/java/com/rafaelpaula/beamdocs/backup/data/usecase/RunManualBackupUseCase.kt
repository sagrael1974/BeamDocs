package com.rafaelpaula.beamdocs.backup.data.usecase

import com.rafaelpaula.beamdocs.backup.data.BackupNamePolicy
import com.rafaelpaula.beamdocs.backup.data.BackupSnapshot
import com.rafaelpaula.beamdocs.backup.data.ExternalPdfBackupWriter
import com.rafaelpaula.beamdocs.backup.domain.BackupResult
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.data.backup.BuildConfig
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import java.time.Clock
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class RunManualBackupUseCase @Inject constructor(
    private val documentsRepository: DocumentQueries,
    private val foldersRepository: FoldersRepository,
    private val writer: ExternalPdfBackupWriter,
    private val clock: Clock,
    private val readers: ArtifactReaderGate = ArtifactReaderGate()
) {
    /** The library is listed first and copied afterwards; the whole run is one reader. */
    suspend operator fun invoke(treeUri: OperationalUri): BackupResult = readers.reading { backUp(treeUri) }

    private suspend fun backUp(treeUri: OperationalUri): BackupResult {
        val now = clock.millis()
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
