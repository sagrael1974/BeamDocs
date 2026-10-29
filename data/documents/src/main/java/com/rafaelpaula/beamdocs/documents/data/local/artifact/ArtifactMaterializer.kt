package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.runCatchingNonSuspending
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Moves every legacy artifact — documents, OCR and staged scans — out of the 4B dual-read window.
 *
 * File work runs before the Room transaction. The transaction then records the opaque storage key
 * and rewrites the owner column as one commit; after that point dual-read resolves the new file.
 *
 * For a row the 26 -> 27 upgrade escrowed, the upgrade already rewrote the owner column to the ref,
 * so the commit only drops the escrow. A ref minted lazily by [DocumentArtifactRefs] has no escrow:
 * its owner column still holds the legacy path, which is therefore the source, and the commit
 * rewrites that column to the same ref. Either way the ref survives materialisation, which is what
 * a revision payload bound to it depends on.
 */
@Singleton
class ArtifactMaterializer @Inject constructor(
    private val records: ArtifactMaterializationStore,
    private val documentStore: SecureDocumentStore,
    private val dispatchers: CoroutineDispatchers
) {
    suspend fun materializeBatch(limit: Int = DEFAULT_BATCH_SIZE): ArtifactMaterializationResult =
        withContext(dispatchers.io) {
            require(limit > 0) { "Materialization batch size must be positive." }
            var materialized = 0
            var missing = 0
            var failed = 0

            records.pending(limit).forEach { candidate ->
                when (materialize(candidate)) {
                    CandidateOutcome.MATERIALIZED -> materialized++
                    CandidateOutcome.MISSING -> missing++
                    CandidateOutcome.FAILED -> failed++
                    CandidateOutcome.LOST_RACE -> Unit
                }
            }

            ArtifactMaterializationResult(
                materialized = materialized,
                missing = missing,
                failed = failed,
                processablePending = records.processablePendingCount(),
                stagingPending = records.stagingPendingCount()
            )
        }

    private suspend fun materialize(candidate: PendingArtifact): CandidateOutcome {
        val sourcePath = candidate.sourcePath
        if (sourcePath == null) {
            return commitFromExistingTargetOrMissing(candidate)
        }

        return when (
            documentStore.copyArtifactToStorageKey(
                sourcePath = sourcePath,
                storageKey = candidate.storageKey,
                kind = candidate.ref.kind
            )
        ) {
            SecureArtifactCopyResult.Created,
            SecureArtifactCopyResult.AlreadyPresent -> commitRegisteredAndDeleteLegacy(candidate)
            SecureArtifactCopyResult.SourceMissing -> commitFromExistingTargetOrMissing(candidate)
            SecureArtifactCopyResult.Failed -> CandidateOutcome.FAILED
        }
    }

    /** A restart after the file-copy checkpoint may find the new target before its DB commit. */
    private suspend fun commitFromExistingTargetOrMissing(candidate: PendingArtifact): CandidateOutcome {
        val targetExists = documentStore.artifactPath(candidate.storageKey, candidate.ref.kind)
            ?.let(documentStore::exists)
            ?: false
        return if (targetExists) {
            commitRegisteredAndDeleteLegacy(candidate)
        } else {
            when (records.commit(candidate, ArtifactCommitState.MISSING)) {
                ArtifactCommitResult.APPLIED -> CandidateOutcome.MISSING
                ArtifactCommitResult.LOST_RACE -> CandidateOutcome.LOST_RACE
                ArtifactCommitResult.FAILED -> CandidateOutcome.FAILED
            }
        }
    }

    private suspend fun commitRegisteredAndDeleteLegacy(candidate: PendingArtifact): CandidateOutcome =
        when (records.commit(candidate, ArtifactCommitState.REGISTERED)) {
            ArtifactCommitResult.APPLIED -> {
                // The database now resolves the new key. A kill or IO failure here can leave only
                // an orphan legacy file; it must never turn a completed materialisation into loss.
                val source = candidate.sourcePath
                if (source != null && records.mayDeleteLegacySource(candidate)) {
                    runCatchingNonSuspending { documentStore.deleteArtifact(source) }
                }
                CandidateOutcome.MATERIALIZED
            }
            ArtifactCommitResult.LOST_RACE -> CandidateOutcome.LOST_RACE
            ArtifactCommitResult.FAILED -> CandidateOutcome.FAILED
        }

    private companion object {
        const val DEFAULT_BATCH_SIZE = 24
    }
}

/** Internal boundary makes the restart, idempotence and race policy independently testable. */
interface ArtifactMaterializationStore {
    suspend fun pending(limit: Int): List<PendingArtifact>
    suspend fun commit(candidate: PendingArtifact, target: ArtifactCommitState): ArtifactCommitResult

    /**
     * Whether the committed [candidate]'s legacy source may go. `false` keeps the file, as an orphan
     * at worst: that is the answer for a file another document still names, and for any doubt.
     */
    suspend fun mayDeleteLegacySource(candidate: PendingArtifact): Boolean
    suspend fun processablePendingCount(): Int
    suspend fun stagingPendingCount(): Int
}

/**
 * The raw locator is data-layer-only and deliberately redacted from diagnostics.
 *
 * [sourceInOwnerColumn] says where [sourcePath] came from: the owner column of a lazily minted ref
 * rather than the upgrade's escrow, which decides what the commit has to rewrite.
 */
class PendingArtifact(
    val ref: ArtifactRef,
    val storageKey: String,
    val sourcePath: String?,
    val owner: com.rafaelpaula.beamdocs.core.artifact.ArtifactOwner,
    val sourceInOwnerColumn: Boolean = false
) {
    override fun toString(): String = "PendingArtifact(redacted)"
}

enum class ArtifactCommitState { REGISTERED, MISSING }

enum class ArtifactCommitResult { APPLIED, LOST_RACE, FAILED }

data class ArtifactMaterializationResult(
    val materialized: Int,
    val missing: Int,
    val failed: Int,
    val processablePending: Int,
    /**
     * Staged scan rows still awaiting materialisation. They are a subset of [processablePending]
     * now that staging migrates too; the separate count stays so upgrade QA can tell the staging
     * queue draining apart from the document one.
     */
    val stagingPending: Int
) {
    val needsRetry: Boolean get() = failed > 0 || processablePending > 0
}

private enum class CandidateOutcome { MATERIALIZED, MISSING, FAILED, LOST_RACE }
