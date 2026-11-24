package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.ArtifactTransitionResult
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.ArtifactFailure
import com.rafaelpaula.beamdocs.core.file.ArtifactReadResult
import com.rafaelpaula.beamdocs.core.file.DocumentArtifactStore
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext

/** Ref-first storage facade. A ref resolves only through its storage key (D3 group 1). */
@Singleton
class RoomDocumentArtifactStore @Inject constructor(
    private val registry: ArtifactRegistry,
    private val paths: ArtifactStoragePathResolver,
    private val documentStore: SecureDocumentStore,
    private val dispatchers: CoroutineDispatchers
) : DocumentArtifactStore {

    override suspend fun verify(ref: ArtifactRef): ArtifactState = withContext(dispatchers.io) {
        val record = registry.recordOf(ref) ?: return@withContext ArtifactState.MISSING
        if (record.state != ArtifactState.REGISTERED && record.state != ArtifactState.MISSING) {
            return@withContext record.state
        }
        val state = paths.pathOf(ref)?.let(documentStore::exists)
            ?.let { exists -> if (exists) ArtifactState.AVAILABLE else ArtifactState.MISSING }
            ?: ArtifactState.MISSING
        registry.updateState(ref, state)
        state
    }

    override suspend fun plaintextSizeOf(ref: ArtifactRef): Long? = withContext(dispatchers.io) {
        paths.pathOf(ref)?.let(documentStore::plaintextSizeOf)
    }

    override suspend fun <T> withReadableArtifact(
        ref: ArtifactRef,
        purpose: ReadablePdfPurpose,
        block: suspend (File) -> T
    ): ArtifactReadResult<T> = withContext(dispatchers.io) {
        val path = paths.pathOf(ref) ?: return@withContext ArtifactReadResult.Missing
        if (!documentStore.exists(path)) return@withContext ArtifactReadResult.Missing
        if (ref !is DocumentPdfRef && ref !is StagedPdfRef) {
            return@withContext ArtifactReadResult.Failed(ArtifactFailure.UNREADABLE)
        }
        documentStore.withReadablePdfSuspending(path, purpose, block)
            ?.let { ArtifactReadResult.Success(it) }
            ?: ArtifactReadResult.Failed(ArtifactFailure.UNREADABLE)
    }

    override suspend fun delete(ref: ArtifactRef): ArtifactTransitionResult = withContext(dispatchers.io) {
        paths.pathOf(ref)?.let(documentStore::deleteArtifact)
        registry.updateState(ref, ArtifactState.DELETED)
    }
}
