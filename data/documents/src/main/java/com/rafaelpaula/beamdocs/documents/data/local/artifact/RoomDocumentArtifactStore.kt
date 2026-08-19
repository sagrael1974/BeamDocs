package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.ArtifactTransitionResult
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.ArtifactFailure
import com.rafaelpaula.beamdocs.core.file.ArtifactReadResult
import com.rafaelpaula.beamdocs.core.file.ArtifactWriteResult
import com.rafaelpaula.beamdocs.core.file.DocumentArtifactStore
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.withContext

/** Ref-first storage facade. The materializer is the only writer of legacy records (4E-2). */
@Singleton
class RoomDocumentArtifactStore @Inject constructor(
    private val registry: ArtifactRegistry,
    private val paths: ArtifactStoragePathResolver,
    private val readPaths: ArtifactReadPathResolver,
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
        readPaths.readPathOf(ref)?.let(documentStore::plaintextSizeOf)
    }

    override suspend fun <T> withReadableArtifact(
        ref: ArtifactRef,
        purpose: ReadablePdfPurpose,
        block: suspend (File) -> T
    ): ArtifactReadResult<T> = withContext(dispatchers.io) {
        val path = readPaths.readPathOf(ref) ?: return@withContext ArtifactReadResult.Missing
        if (!documentStore.exists(path)) return@withContext ArtifactReadResult.Missing
        if (ref !is DocumentPdfRef && ref !is StagedPdfRef) {
            return@withContext ArtifactReadResult.Failed(ArtifactFailure.UNREADABLE)
        }
        documentStore.withReadablePdfSuspending(path, purpose, block)
            ?.let { ArtifactReadResult.Success(it) }
            ?: ArtifactReadResult.Failed(ArtifactFailure.UNREADABLE)
    }

    /**
     * Copies the staged artifact under a freshly minted ref of [kind] and returns that ref. The
     * staged ref is left alone rather than re-pointed, as the contract requires: its owner deletes
     * it when the staging session goes away, which is what keeps the source recoverable if the
     * caller never commits the row that owns the promoted copy.
     */
    override suspend fun promoteStaged(
        ref: StagedPdfRef,
        kind: ArtifactKind
    ): ArtifactWriteResult = withContext(dispatchers.io) {
        val source = paths.pathOf(ref)?.takeIf(documentStore::exists)
            ?: return@withContext ArtifactWriteResult.Failed(ArtifactFailure.UNREADABLE)
        val target = registry.mint(kind)
        val storageKey = registry.recordOf(target)?.storageKey
            ?: return@withContext failPromotion(target, ArtifactFailure.IO_ERROR)

        when (documentStore.copyArtifactToStorageKey(source, storageKey, kind)) {
            SecureArtifactCopyResult.Created,
            SecureArtifactCopyResult.AlreadyPresent -> ArtifactWriteResult.Written(target)
            SecureArtifactCopyResult.SourceMissing -> failPromotion(target, ArtifactFailure.UNREADABLE)
            SecureArtifactCopyResult.Failed -> failPromotion(target, ArtifactFailure.IO_ERROR)
        }
    }

    private suspend fun failPromotion(
        target: ArtifactRef,
        reason: ArtifactFailure
    ): ArtifactWriteResult {
        registry.updateState(target, ArtifactState.DELETED)
        return ArtifactWriteResult.Failed(reason)
    }

    override suspend fun delete(ref: ArtifactRef): ArtifactTransitionResult = withContext(dispatchers.io) {
        paths.pathOf(ref)?.let(documentStore::deleteArtifact)
        registry.updateState(ref, ArtifactState.DELETED)
    }
}
