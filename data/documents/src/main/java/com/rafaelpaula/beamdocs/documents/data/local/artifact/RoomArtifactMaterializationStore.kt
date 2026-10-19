package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.withTransaction
import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwner
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionTargetPolicy
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

/** Room transaction adapter for [ArtifactMaterializer]. */
@Singleton
class RoomArtifactMaterializationStore @Inject constructor(
    private val database: AppDatabase,
    private val registryDao: ArtifactRegistryDao,
    private val escrowDao: ArtifactEscrowDao,
    private val documentsDao: DocumentsDao,
    private val ownerReferences: ArtifactOwnerReferenceDao,
    private val targetPolicy: LegacyDeletionTargetPolicy
) : ArtifactMaterializationStore {

    override suspend fun pending(limit: Int): List<PendingArtifact> =
        registryDao.processablePending(limit).mapNotNull { entity ->
            val kind = ArtifactKind.fromToken(entity.kind) ?: return@mapNotNull null
            val id = ArtifactId.parseOrNull(entity.artifactId) ?: return@mapNotNull null
            val ownerType = ArtifactOwnerType.fromNameOrNull(entity.ownerType) ?: return@mapNotNull null
            val ownerId = entity.ownerId?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            val owner = ArtifactOwner(ownerType, ownerId)
            val escrowed = escrowDao.pendingLocator(entity.artifactId)
            val ownerColumn = if (escrowed == null) ownerColumnLocatorOf(owner) else null
            PendingArtifact(
                ref = kind.refOf(id),
                storageKey = ArtifactStorageKeys.of(kind, id),
                sourcePath = escrowed ?: ownerColumn,
                owner = owner,
                sourceInOwnerColumn = ownerColumn != null
            )
        }

    /**
     * The legacy path a lazily minted ref still lives under, read from its owner column.
     *
     * Only `DOCUMENT_PDF` is minted lazily for a document ([DocumentArtifactRefs]); the other owner
     * types were minted by the upgrade, which escrowed them. The value must be a plain path into
     * this app's legacy roots: a URI of any scheme is not a file the copy can read, and committing
     * it as missing would rewrite away a reference this class cannot judge.
     */
    private suspend fun ownerColumnLocatorOf(owner: ArtifactOwner): String? {
        if (owner.type != ArtifactOwnerType.DOCUMENT_PDF) return null
        val documentId = owner.id.toLongOrNull() ?: return null
        val stored = documentsDao.storedPdfLocator(documentId)
            ?.takeIf { it.isNotBlank() && !ArtifactRefCodec.looksLikeRef(it) && !it.contains(URI_SCHEME) }
            ?: return null
        return stored.takeIf { targetPolicy.canonicalTargetOf(it) != null }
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
                if (candidate.sourceInOwnerColumn) {
                    check(adoptOwnerColumn(candidate, locator) == 1) {
                        "Owner column changed while artifact materialized."
                    }
                } else {
                    check(
                        escrowDao.deletePendingLocatorIfUnchanged(candidate.ref.id.value, locator) == 1
                    ) { "Pending artifact escrow changed while artifact materialized." }
                }
            }
            ArtifactCommitResult.APPLIED
        }
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        ArtifactCommitResult.FAILED
    }

    /** Points the owner column at the ref just committed, so the next read adopts it, not a new one. */
    private suspend fun adoptOwnerColumn(candidate: PendingArtifact, locator: String): Int {
        val documentId = checkNotNull(candidate.owner.id.toLongOrNull()) { "Owner is not a document row." }
        return documentsDao.adoptPdfRef(documentId, locator, ArtifactRefCodec.encode(candidate.ref))
    }

    /**
     * An escrowed source was named by nothing but its escrow, so it may always go. An owner-column
     * source may be named by another document too; it stays unless no living row names it any more.
     */
    override suspend fun mayDeleteLegacySource(candidate: PendingArtifact): Boolean {
        if (!candidate.sourceInOwnerColumn) return true
        val target = candidate.sourcePath?.let(targetPolicy::canonicalTargetOf) ?: return false
        return try {
            !targetPolicy.anyNames(ownerReferences.documentLocatorsNaming(target.name), target)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            false
        }
    }

    override suspend fun processablePendingCount(): Int = registryDao.processablePendingCount()

    override suspend fun stagingPendingCount(): Int = registryDao.stagingPendingCount()

    private companion object {
        const val URI_SCHEME = "://"
    }
}
