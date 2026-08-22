package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Reads only 26 → 27 migration escrow for a still-pending ref. */
@Singleton
class PendingArtifactLocatorResolver @Inject constructor(
    private val registry: ArtifactRegistry,
    private val escrowDao: ArtifactEscrowDao,
    private val dispatchers: CoroutineDispatchers
) {
    suspend fun locatorOf(ref: ArtifactRef): String? {
        if (registry.recordOf(ref)?.isPendingMigration != true) return null
        return withContext(dispatchers.io) {
            escrowDao.pendingLocator(ref.id.value)?.takeIf { it.isNotBlank() }
        }
    }
}
