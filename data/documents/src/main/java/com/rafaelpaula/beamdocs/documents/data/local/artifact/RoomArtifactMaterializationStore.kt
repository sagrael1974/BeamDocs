package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.withTransaction
import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwner
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

/** Room transaction adapter for [ArtifactMaterializer]. */
@Singleton
class RoomArtifactMaterializationStore @Inject constructor(
    private val database: AppDatabase,
    private val registryDao: ArtifactRegistryDao,
    private val escrowDao: ArtifactEscrowDao
) : ArtifactMaterializationStore {

    override suspend fun pending(limit: Int): List<PendingArtifact> =
        registryDao.processablePending(limit).mapNotNull { entity ->
            val kind = com.rafaelpaula.beamdocs.core.artifact.ArtifactKind.fromToken(entity.kind)
                ?: return@mapNotNull null
            val id = ArtifactId.parseOrNull(entity.artifactId) ?: return@mapNotNull null
            val ownerType = com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType.fromNameOrNull(entity.ownerType) ?: return@mapNotNull null
            val ownerId = entity.ownerId?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            val owner = ArtifactOwner(ownerType, ownerId)
            PendingArtifact(
                ref = kind.refOf(id),
                storageKey = ArtifactStorageKeys.of(kind, id),
                sourcePath = escrowDao.pendingLocator(entity.artifactId),
                owner = owner
            )
        }

    /**
     * A failed transaction is a business outcome the batch counts and retries. Cancellation is not:
     * the scope carrying the materialisation is dying, so it propagates and the batch stops instead
     * of reporting a candidate as failed and then working on the next one under a cancelled job.
     */
    override suspend fun commit(
        candidate: PendingArtifact,
        target: ArtifactCommitState
    ): ArtifactCommitResult = try {
        database.withTransaction {
            if (
                registryDao.markMaterialized(
                    artifactId = candidate.ref.id.value,
                    fromState = ArtifactState.MIGRATION_PENDING.name,
                    toState = ArtifactState.REGISTERED.name,
                    storageKey = candidate.storageKey,
                    updatedAt = System.currentTimeMillis()
                ) == 0
            ) {
                return@withTransaction ArtifactCommitResult.LOST_RACE
            }

            if (target == ArtifactCommitState.MISSING) {
                check(
                    registryDao.updateState(
                        artifactId = candidate.ref.id.value,
                        fromState = ArtifactState.REGISTERED.name,
                        toState = ArtifactState.MISSING.name,
                        updatedAt = System.currentTimeMillis()
                    ) == 1
                ) { "Materialized artifact was not available for missing transition." }
            }
            candidate.sourcePath?.let { locator ->
                check(
                    escrowDao.deletePendingLocatorIfUnchanged(candidate.ref.id.value, locator) == 1
                ) { "Pending artifact escrow changed while artifact materialized." }
            }
            ArtifactCommitResult.APPLIED
        }
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        ArtifactCommitResult.FAILED
    }

    override suspend fun processablePendingCount(): Int = registryDao.processablePendingCount()

    override suspend fun stagingPendingCount(): Int = registryDao.stagingPendingCount()

}
