package com.rafaelpaula.beamdocs.documents.data.local.artifact

import android.database.sqlite.SQLiteConstraintException
import com.rafaelpaula.beamdocs.core.artifact.ArtifactIdFactory
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.RandomArtifactIdFactory
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mints registry rows for a restored document's still-legacy storage columns.
 *
 * A `.bdbak` entry ref identifies one payload inside its archive; it is not an artifact identity
 * that may be imported into this device. Consequently every restored locator gets a fresh pending
 * ref. A collision, including with a terminal `DELETED` row, retries with a new id instead of
 * changing the existing row. The caller must invoke this inside the same Room transaction that
 * inserts the document rows, otherwise an interrupted restore could leave a document untracked by
 * the later materialiser.
 */
@Singleton
class RestoredArtifactRegistryWriter internal constructor(
    private val artifactRegistryDao: ArtifactRegistryDao,
    private val artifactIdFactory: ArtifactIdFactory,
    private val nowMillis: () -> Long
) {

    @Inject
    constructor(artifactRegistryDao: ArtifactRegistryDao) : this(
        artifactRegistryDao = artifactRegistryDao,
        artifactIdFactory = RandomArtifactIdFactory,
        nowMillis = System::currentTimeMillis
    )

    suspend fun mintPendingForRestoredDocument(documentId: Long, hasThumbnail: Boolean) {
        val now = nowMillis()
        insertPendingArtifact(documentId, ArtifactOwnerType.DOCUMENT_PDF, now)
        if (hasThumbnail) {
            insertPendingArtifact(documentId, ArtifactOwnerType.DOCUMENT_THUMBNAIL, now)
        }
    }

    private suspend fun insertPendingArtifact(
        documentId: Long,
        ownerType: ArtifactOwnerType,
        now: Long
    ) {
        repeat(MAX_ARTIFACT_ID_ATTEMPTS) {
            val artifactId = artifactIdFactory.newId()
            if (artifactRegistryDao.getById(artifactId.value) == null) {
                try {
                    artifactRegistryDao.insert(
                        ArtifactRegistryEntity(
                            artifactId = artifactId.value,
                            kind = ownerType.kind.token,
                            state = ArtifactState.MIGRATION_PENDING.name,
                            ownerType = ownerType.name,
                            ownerId = documentId.toString(),
                            updatedAt = now
                        )
                    )
                    return
                } catch (error: SQLiteConstraintException) {
                    // A row may win the race after the lookup. Retry only an actual id collision;
                    // another constraint indicates a broken restore transaction and must roll back.
                    if (artifactRegistryDao.getById(artifactId.value) == null) throw error
                }
            }
        }
        error("Unable to mint a unique artifact identity for restored content.")
    }

    private companion object {
        const val MAX_ARTIFACT_ID_ATTEMPTS = 8
    }
}
