package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.withTransaction
import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwner
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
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
    private val locatorDao: LegacyArtifactLocatorDao
) : ArtifactMaterializationStore {

    override suspend fun pending(limit: Int): List<PendingArtifact> =
        registryDao.processablePending(limit).mapNotNull { entity ->
            val kind = com.rafaelpaula.beamdocs.core.artifact.ArtifactKind.fromToken(entity.kind)
                ?: return@mapNotNull null
            val id = ArtifactId.parseOrNull(entity.artifactId) ?: return@mapNotNull null
            val ownerType = ArtifactOwnerType.fromNameOrNull(entity.ownerType) ?: return@mapNotNull null
            val ownerId = entity.ownerId?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            val owner = ArtifactOwner(ownerType, ownerId)
            PendingArtifact(
                ref = kind.refOf(id),
                storageKey = ArtifactStorageKeys.of(kind, id),
                sourcePath = sourcePathOf(owner),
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

            candidate.sourcePath?.let { legacy ->
                check(replaceOwner(candidate.owner, legacy, ArtifactRefCodec.encode(candidate.ref)) == 1) {
                    "Legacy owner changed while artifact materialized."
                }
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
            ArtifactCommitResult.APPLIED
        }
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        ArtifactCommitResult.FAILED
    }

    override suspend fun processablePendingCount(): Int = registryDao.processablePendingCount()

    override suspend fun stagingPendingCount(): Int = registryDao.stagingPendingCount()

    private suspend fun sourcePathOf(owner: ArtifactOwner): String? = when (owner.type) {
        ArtifactOwnerType.DOCUMENT_PDF -> owner.rowId()?.let { locatorDao.documentPdf(it) }
        ArtifactOwnerType.DOCUMENT_THUMBNAIL -> owner.rowId()?.let { locatorDao.documentThumbnail(it) }
        ArtifactOwnerType.DOCUMENT_OCR_LAYOUT -> owner.rowId()?.let { locatorDao.ocrLayout(it) }
        ArtifactOwnerType.DOCUMENT_OCR_TEXT_SNAPSHOT -> owner.rowId()?.let { locatorDao.ocrTextSnapshot(it) }
        ArtifactOwnerType.DOCUMENT_OCR_QUALITY_SUMMARY -> owner.rowId()?.let { locatorDao.ocrQualitySummary(it) }
        ArtifactOwnerType.PENDING_SCAN_PDF -> locatorDao.pendingScanPdf(owner.id)
        ArtifactOwnerType.PENDING_SCAN_THUMBNAIL -> locatorDao.pendingScanThumbnail(owner.id)
    }?.takeUnless(ArtifactRefCodec::looksLikeRef)

    private suspend fun replaceOwner(owner: ArtifactOwner, legacy: String, ref: String): Int = when (owner.type) {
        ArtifactOwnerType.DOCUMENT_PDF -> owner.rowId()?.let { locatorDao.replaceDocumentPdf(it, legacy, ref) } ?: 0
        ArtifactOwnerType.DOCUMENT_THUMBNAIL -> owner.rowId()?.let { locatorDao.replaceDocumentThumbnail(it, legacy, ref) } ?: 0
        ArtifactOwnerType.DOCUMENT_OCR_LAYOUT -> owner.rowId()?.let { locatorDao.replaceOcrLayout(it, legacy, ref) } ?: 0
        ArtifactOwnerType.DOCUMENT_OCR_TEXT_SNAPSHOT -> owner.rowId()?.let { locatorDao.replaceOcrTextSnapshot(it, legacy, ref) } ?: 0
        ArtifactOwnerType.DOCUMENT_OCR_QUALITY_SUMMARY -> owner.rowId()?.let { locatorDao.replaceOcrQualitySummary(it, legacy, ref) } ?: 0
        ArtifactOwnerType.PENDING_SCAN_PDF -> locatorDao.replacePendingScanPdf(owner.id, legacy, ref)
        ArtifactOwnerType.PENDING_SCAN_THUMBNAIL -> locatorDao.replacePendingScanThumbnail(owner.id, legacy, ref)
    }

    private fun ArtifactOwner.rowId(): Long? = id.toLongOrNull()?.takeIf { it > 0L }
}
