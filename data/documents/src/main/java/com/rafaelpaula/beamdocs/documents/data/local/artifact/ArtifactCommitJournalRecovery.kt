package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
import java.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Finishes ref-first commits (S0-c) that a process death interrupted.
 *
 * A commit reserves its refs, journals them, copies the bytes, and then writes the owning row while
 * deleting its journal rows in the same transaction. In-process rollback cannot cover a kill between
 * the copy and that transaction: the bytes sit under their storage key and the refs are `REGISTERED`,
 * but no row owns them. A surviving journal row is the durable signal that this happened.
 *
 * Three invariants hold for every row, and the tests pin each one:
 *
 * 1. **Nothing is swept before the grace window.** A commit in flight is younger than
 *    [DEFAULT_GRACE_WINDOW_MILLIS] and is only counted, never touched.
 * 2. **Only an artifact recovery has claimed is deleted.** The claim checks that no owner
 *    references the ref and moves it `REGISTERED` -> `DELETED` in one transaction
 *    ([ArtifactCommitJournalStore.claim]); `commitRow` refuses a ref that is no longer `REGISTERED`.
 *    So a commit and a claim cannot both win, and the grace window only keeps recovery out of the
 *    way of a commit in flight — correctness no longer rests on it. A row that does own the ref
 *    closes the journal and nothing else.
 * 3. **Every database or storage failure leaves the journal row behind.** The pass is re-entrant by
 *    design — it never trades an unfinished cleanup for a lost signal. Cancellation is not one of
 *    those failures: it is not a business outcome, so it propagates and the worker stops instead of
 *    reporting a swept or failed journal it never looked at.
 *
 * The claim, the file deletion and the journal close are three steps, in that order. A kill after
 * the claim leaves a `DELETED` ref with an open journal row; the next pass finds the claim already
 * made, deletes the file and closes the journal.
 */
@Singleton
class ArtifactCommitJournalRecovery internal constructor(
    private val journal: ArtifactCommitJournalStore,
    private val documentStore: SecureDocumentStore,
    private val dispatchers: CoroutineDispatchers,
    private val clock: () -> Long,
    private val graceWindowMillis: Long,
    private val readers: ArtifactReaderGate = ArtifactReaderGate()
) {

    @Inject
    constructor(
        journal: ArtifactCommitJournalStore,
        documentStore: SecureDocumentStore,
        dispatchers: CoroutineDispatchers,
        clock: Clock,
        readers: ArtifactReaderGate = ArtifactReaderGate()
    ) : this(
        journal = journal,
        documentStore = documentStore,
        dispatchers = dispatchers,
        clock = clock::millis,
        graceWindowMillis = DEFAULT_GRACE_WINDOW_MILLIS,
        readers = readers
    )

    suspend fun recover(limit: Int = DEFAULT_BATCH_SIZE): ArtifactCommitRecoveryResult =
        withContext(dispatchers.io) {
            require(limit > 0) { "Recovery batch size must be positive." }
            try {
                runPass(limit)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                ArtifactCommitRecoveryResult.UNREADABLE
            }
        }

    private suspend fun runPass(limit: Int): ArtifactCommitRecoveryResult {
        // A due row may be a retirement whose files a reader is still about to open. Nothing is
        // swept while one is inside the gate; every open row stays due for the next pass.
        if (!readers.isIdle) {
            val open = journal.openCount()
            return ArtifactCommitRecoveryResult(recovered = 0, deferred = open, failed = 0, remaining = open)
        }
        val dueBefore = clock() - graceWindowMillis
        var recovered = 0
        var failed = 0

        journal.due(dueBefore, limit).forEach { intent ->
            if (recoverOne(intent)) recovered++ else failed++
        }

        return ArtifactCommitRecoveryResult(
            recovered = recovered,
            deferred = journal.deferredCount(dueBefore),
            failed = failed,
            remaining = journal.openCount()
        )
    }

    private suspend fun recoverOne(intent: OpenCommitIntent): Boolean = try {
        retireReserved(intent)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        false
    }

    /**
     * Takes one journalled artifact back: the claim, then the file under its storage key, then the
     * journal row that named both. The order matters — the claim is what makes the file ours to
     * delete, and closing the journal before the file is gone would drop the only durable signal that
     * the artifact still needs taking back.
     *
     * Every caller goes through the claim: this recovery pass, the in-process rollback of
     * `DocumentArtifactCommitter` and the file tail of `ArtifactRetirement.retireTyped`. None of them
     * deletes a file an owner still references, or one whose ref is in a state recovery cannot
     * explain.
     */
    internal suspend fun retireReserved(intent: OpenCommitIntent): Boolean {
        val kind = ArtifactKind.fromToken(intent.kind)
        val id = ArtifactId.parseOrNull(intent.artifactId)
        if (kind == null || id == null) return retireUndecodable(intent)

        when (journal.claim(intent.artifactId, ArtifactRefCodec.encode(kind.refOf(id)), clock())) {
            ArtifactClaimOutcome.CLAIMED, ArtifactClaimOutcome.ALREADY_RETIRED -> Unit
            ArtifactClaimOutcome.OWNED -> {
                // The owning write did land. Close the signal and leave file and ref exactly as they are.
                journal.close(intent.intentId, intent.artifactId)
                return true
            }
            // Some other state owns the row. Keep the file and the journal row; do not guess.
            ArtifactClaimOutcome.STILL_LIVE -> return false
        }
        if (!deleteArtifact(intent.storageKey, kind)) return false
        journal.close(intent.intentId, intent.artifactId)
        return true
    }

    /**
     * The one path without a claim. A corrupt kind or id cannot be encoded into a ref, so no owner
     * column can hold it and there is nothing to look up; it cannot name a directory either, so
     * there is nothing to delete. Retiring the reserved row is still worth doing, and closing the
     * journal stops an unrecoverable row from retrying forever.
     */
    private suspend fun retireUndecodable(intent: OpenCommitIntent): Boolean {
        when (journal.retireUndecodable(intent.artifactId, clock())) {
            ArtifactRetireOutcome.RETIRED, ArtifactRetireOutcome.ALREADY_RETIRED -> Unit
            ArtifactRetireOutcome.STILL_LIVE -> return false
        }
        journal.close(intent.intentId, intent.artifactId)
        return true
    }

    private fun deleteArtifact(storageKey: String, kind: ArtifactKind): Boolean {
        val path = documentStore.artifactPath(storageKey, kind) ?: return true
        if (!documentStore.exists(path)) return true
        documentStore.deleteArtifact(path)
        // The store swallows its own IO failure, so looking again is the only honest confirmation.
        return !documentStore.exists(path)
    }

    companion object {
        /**
         * Long enough that a commit between its copy step and its transaction is never swept, short
         * enough that a real interruption is cleaned up within one background pass.
         */
        val DEFAULT_GRACE_WINDOW_MILLIS: Long = TimeUnit.MINUTES.toMillis(5)
        const val DEFAULT_BATCH_SIZE = 24
    }
}

/** Internal boundary makes the grace, ownership and failure policy testable without Room. */
interface ArtifactCommitJournalStore {
    suspend fun due(dueBefore: Long, limit: Int): List<OpenCommitIntent>
    suspend fun deferredCount(dueBefore: Long): Int
    suspend fun openCount(): Int

    /**
     * In one transaction: answers [ArtifactClaimOutcome.OWNED] when any owner column holds
     * [encodedRef], whatever the ref's state; otherwise moves the ref `REGISTERED` -> `DELETED`.
     */
    suspend fun claim(artifactId: String, encodedRef: String, updatedAt: Long): ArtifactClaimOutcome

    /** `REGISTERED` -> `DELETED` without an owner check, for a journal row whose ref cannot be encoded. */
    suspend fun retireUndecodable(artifactId: String, updatedAt: Long): ArtifactRetireOutcome

    suspend fun close(intentId: String, artifactId: String)
}

/** One journalled artifact of an unfinished commit. The storage key is opaque, never a path. */
class OpenCommitIntent(
    val intentId: String,
    val artifactId: String,
    val kind: String,
    val storageKey: String,
    val createdAt: Long
) {
    override fun toString(): String = "OpenCommitIntent(redacted)"
}

enum class ArtifactClaimOutcome {
    /** No owner references the ref, and this claim moved it `REGISTERED` -> `DELETED`. */
    CLAIMED,

    /** No owner references the ref, and it is already gone or already `DELETED`. */
    ALREADY_RETIRED,

    /** An owner column holds the ref. The file and the ref stay as they are. */
    OWNED,

    /** Some other state owns the row. Recovery refuses to guess and leaves file and journal row. */
    STILL_LIVE
}

enum class ArtifactRetireOutcome {
    /** The reserved ref moved `REGISTERED` -> `DELETED`. */
    RETIRED,

    /** Already gone or already `DELETED`; a re-run of the same pass finds this. */
    ALREADY_RETIRED,

    /** Some other state owns the row. Recovery refuses to guess and leaves the journal row. */
    STILL_LIVE
}

data class ArtifactCommitRecoveryResult(
    val recovered: Int,
    /** Rows held back by the grace window. They are due work, only not yet. */
    val deferred: Int,
    val failed: Int,
    /** Open journal rows after the pass, deferred ones included. */
    val remaining: Int
) {
    val needsRetry: Boolean get() = failed > 0 || deferred > 0 || remaining > 0

    companion object {
        /** The journal could not be read at all: nothing was swept, so the worker must come back. */
        val UNREADABLE = ArtifactCommitRecoveryResult(
            recovered = 0,
            deferred = 0,
            failed = 1,
            remaining = 0
        )
    }
}
