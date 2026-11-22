package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.withTransaction
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import javax.inject.Inject
import javax.inject.Singleton

/** Room adapter for [ArtifactCommitJournalRecovery]. It holds no policy, only queries. */
@Singleton
class RoomArtifactCommitJournalStore @Inject constructor(
    private val database: AppDatabase,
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

    /**
     * The owner check and the state change share one transaction, so no owning write can land
     * between them. `RoomArtifactCommitStore.commitRow` checks the other side: a ref this claim moved
     * to `DELETED` can no longer be committed. A finalized session does not count as its thumbnail's
     * owner ([ArtifactOwnerReferenceDao.pendingScanSessionsReference]): the document is.
     */
    override suspend fun claim(
        artifactId: String,
        encodedRef: String,
        updatedAt: Long
    ): ArtifactClaimOutcome = database.withTransaction {
        if (isReferencedByOwner(encodedRef)) return@withTransaction ArtifactClaimOutcome.OWNED
        when (retireRegistered(artifactId, updatedAt)) {
            ArtifactRetireOutcome.RETIRED -> ArtifactClaimOutcome.CLAIMED
            ArtifactRetireOutcome.ALREADY_RETIRED -> ArtifactClaimOutcome.ALREADY_RETIRED
            ArtifactRetireOutcome.STILL_LIVE -> ArtifactClaimOutcome.STILL_LIVE
        }
    }

    override suspend fun retireUndecodable(artifactId: String, updatedAt: Long): ArtifactRetireOutcome =
        database.withTransaction { retireRegistered(artifactId, updatedAt) }

    override suspend fun close(intentId: String, artifactId: String) {
        journalDao.delete(intentId, artifactId)
    }

    private suspend fun isReferencedByOwner(encodedRef: String): Boolean =
        ownerReferences.documentsReference(encodedRef) ||
            ownerReferences.pendingScanSessionsReference(encodedRef) ||
            ownerReferences.ocrArtifactsReference(encodedRef)

    private suspend fun retireRegistered(artifactId: String, updatedAt: Long): ArtifactRetireOutcome {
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
}
