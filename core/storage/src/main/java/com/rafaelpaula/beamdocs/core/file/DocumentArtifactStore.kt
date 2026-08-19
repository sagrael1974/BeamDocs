package com.rafaelpaula.beamdocs.core.file

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.ArtifactTransitionResult
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import java.io.File

/**
 * Ref-shaped storage API. It owns where an artifact lives; callers only ever hold an
 * [ArtifactRef].
 *
 * **Dispatcher.** Every member is `suspend` and every implementation performs its file work on the
 * repository-owned IO dispatcher. Unlike `SecureDocumentStore`, no member is blocking and no member
 * takes or returns a path.
 *
 * **Lifecycle ownership.** Writes register their ref before the bytes land, so an interrupted write
 * leaves a [ArtifactState.REGISTERED] row that verification resolves to [ArtifactState.MISSING]
 * rather than an orphan file with no row. Deletion is the only path to [ArtifactState.DELETED];
 * staging cleanup and retention pruning are owned by the cleanup worker, not by call sites.
 */
interface DocumentArtifactStore {

    /**
     * Verifies presence and reports the resulting state. This is the
     * [ArtifactState.REGISTERED] → [ArtifactState.AVAILABLE] / [ArtifactState.MISSING] transition of
     * ADR-2; it is never run lazily from a read.
     */
    suspend fun verify(ref: ArtifactRef): ArtifactState

    /** Plaintext size, envelope overhead excluded. `null` when the artifact is not readable. */
    suspend fun plaintextSizeOf(ref: ArtifactRef): Long?

    /**
     * Opens a readable copy of the artifact for the duration of [block]. The copy is cleaned up
     * before this returns, including when [block] throws.
     */
    suspend fun <T> withReadableArtifact(
        ref: ArtifactRef,
        purpose: ReadablePdfPurpose,
        block: suspend (File) -> T
    ): ArtifactReadResult<T>

    /**
     * Moves a staged artifact to its permanent location and returns the ref it is known by
     * afterwards. The staged ref is retired, never re-pointed.
     */
    suspend fun promoteStaged(ref: StagedPdfRef, kind: ArtifactKind): ArtifactWriteResult

    suspend fun delete(ref: ArtifactRef): ArtifactTransitionResult
}

sealed interface ArtifactReadResult<out T> {
    data class Success<T>(val value: T) : ArtifactReadResult<T>

    /** The registry knows the ref, the artifact is gone. The owning document stays untouched. */
    data object Missing : ArtifactReadResult<Nothing>

    /** Read failed for a reason other than absence: decryption, I/O, or a revoked grant. */
    data class Failed(val reason: ArtifactFailure) : ArtifactReadResult<Nothing>
}

sealed interface ArtifactWriteResult {
    data class Written(val ref: ArtifactRef) : ArtifactWriteResult
    data class Failed(val reason: ArtifactFailure) : ArtifactWriteResult
}

/**
 * Failure categories. Deliberately coarse and value-free: no message carries a path, a title or an
 * artifact identity.
 */
enum class ArtifactFailure {
    UNREADABLE,
    OUT_OF_SPACE,
    ACCESS_DENIED,
    IO_ERROR
}
