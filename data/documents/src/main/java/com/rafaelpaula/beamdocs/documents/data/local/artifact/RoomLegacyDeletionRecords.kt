package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.ArtifactTransitionRejection
import com.rafaelpaula.beamdocs.core.artifact.ArtifactTransitionResult
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Room side of [LegacyDeletionRecords]. It maps rows and outcomes; every decision belongs to
 * [LegacyArtifactDeletionRecovery], which is why that class needs no database to be tested.
 */
@Singleton
class RoomLegacyDeletionRecords @Inject constructor(
    private val intentDao: LegacyArtifactDeleteIntentDao,
    private val documentsDao: DocumentsDao,
    private val ownerReferenceDao: ArtifactOwnerReferenceDao,
    private val escrowDao: ArtifactEscrowDao,
    private val registry: ArtifactRegistry
) : LegacyDeletionRecords {

    override suspend fun pending(limit: Int): List<OpenLegacyDeletionIntent> =
        intentDao.pending(limit).map { entity ->
            OpenLegacyDeletionIntent(
                intentId = entity.intentId,
                kind = entity.kind,
                artifactId = entity.artifactId,
                createdAt = entity.createdAt
            )
        }

    override suspend fun markAttempted(intentIds: List<String>, at: Long) {
        if (intentIds.isEmpty()) return
        intentDao.markAttempted(intentIds, at)
    }

    override suspend fun openCount(): Int = intentDao.openCount()

    override suspend fun allOpenIntentIds(): Set<String> = intentDao.allOpenIntentIds().toSet()

    override suspend fun existingDocumentIds(candidates: Set<Long>): Set<Long> =
        if (candidates.isEmpty()) emptySet() else documentsDao.existingIds(candidates.toList()).toSet()

    override suspend fun close(intentId: String): Boolean = intentDao.delete(intentId) > 0

    override suspend fun locatorsNaming(fileName: String): List<String> =
        ownerReferenceDao.documentLocatorsNaming(fileName)

    /**
     * `Applied` and `Unchanged` are success, and so is `TERMINAL` — the record is already `DELETED`,
     * which is where we were taking it. `NOT_ALLOWED` means the record vanished or its kind
     * disagrees, and that is worth another pass rather than a silent close.
     */
    override suspend fun retireMigrationPending(artifactId: String, kind: ArtifactKind): Boolean {
        val id = ArtifactId.parseOrNull(artifactId) ?: return true
        return when (val result = registry.updateState(kind.refOf(id), ArtifactState.DELETED)) {
            is ArtifactTransitionResult.Applied, is ArtifactTransitionResult.Unchanged -> true
            is ArtifactTransitionResult.Rejected ->
                result.reason == ArtifactTransitionRejection.TERMINAL
        }
    }

    override suspend fun deleteEscrowLocator(artifactId: String) {
        escrowDao.deletePendingLocator(artifactId)
    }
}
