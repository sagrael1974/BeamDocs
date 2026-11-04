package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resolves a ref to the file under its storage key. Since D3 group 1 this is the only way a ref is
 * read: a `MIGRATION_PENDING` row has no storage key and resolves to `null`.
 */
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
