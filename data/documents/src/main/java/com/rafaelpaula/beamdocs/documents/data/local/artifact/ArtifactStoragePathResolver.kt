package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import javax.inject.Inject
import javax.inject.Singleton

/** Resolves only materialised refs. Legacy locators remain owned by [LegacyArtifactLocatorResolver]. */
@Singleton
class ArtifactStoragePathResolver @Inject constructor(
    private val registry: ArtifactRegistry,
    private val documentStore: SecureDocumentStore
) {
    suspend fun hasRecord(ref: ArtifactRef): Boolean = registry.recordOf(ref) != null

    suspend fun pathOf(ref: ArtifactRef): String? = registry.recordOf(ref)
        ?.storageKey
        ?.let { key -> documentStore.artifactPath(key, ref.kind) }
}
