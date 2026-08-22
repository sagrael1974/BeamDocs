package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import javax.inject.Inject
import javax.inject.Singleton

/** Room adapter for [ArtifactCommitJournalRecovery]. It holds no policy, only queries. */
@Singleton
class RoomArtifactCommitJournalStore @Inject constructor(
    private val journalDao: ArtifactCommitJournalDao,
    private val registryDao: ArtifactRegistryDao,
    private val ownerReferences: ArtifactOwnerReferenceDao
) : ArtifactCommitJournalStore {

    override suspend fun due(dueBefore: Long, limit: Int): List<OpenCommitIntent> =
        journalDao.due(dueBefore, limit).map { entity ->
            OpenCommitIntent(
                intentId = entity.intentId,
                artifactId = entity.artifactId,
                kind = entity.kind,
                storageKey = entity.storageKey,
                createdAt = entity.createdAt
            )
        }

    override suspend fun deferredCount(dueBefore: Long): Int = journalDao.deferredCount(dueBefore)

    override suspend fun openCount(): Int = journalDao.openCount()

    override suspend fun isReferencedByOwner(encodedRef: String): Boolean =
        ownerReferences.documentsReference(encodedRef) ||
            ownerReferences.pendingScanSessionsReference(encodedRef) ||
            ownerReferences.ocrArtifactsReference(encodedRef)

    override suspend fun retire(artifactId: String, updatedAt: Long): ArtifactRetireOutcome {
        val applied = registryDao.updateState(
            artifactId = artifactId,
            fromState = ArtifactState.REGISTERED.name,
            toState = ArtifactState.DELETED.name,
            updatedAt = updatedAt
        )
        if (applied == 1) return ArtifactRetireOutcome.RETIRED

        val state = registryDao.getById(artifactId)?.state
        return if (state == null || state == ArtifactState.DELETED.name) {
            ArtifactRetireOutcome.ALREADY_RETIRED
        } else {
            ArtifactRetireOutcome.STILL_LIVE
        }
    }

    override suspend fun close(intentId: String, artifactId: String) {
        journalDao.delete(intentId, artifactId)
    }
}
