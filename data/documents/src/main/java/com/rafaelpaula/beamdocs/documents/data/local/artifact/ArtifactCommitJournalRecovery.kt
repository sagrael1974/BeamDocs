package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
import com.rafaelpaula.beamdocs.documents.data.artifact.LiveCommitIntents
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
 * 1. **A commit in flight is never swept.** A row whose intent is live in [LiveCommitIntents] is
 *    only counted as deferred, whatever its age (SEC2h-b0): a copy slower than the grace window may
 *    still publish its file. The app runs in one process and so does this pass, so a commit intent
 *    that is not live belongs to a commit that finished or to a process that died, and no copy of it
 *    can still be running. Rows a deletion journals (`ArtifactRetirement`) are never registered:
 *    their refs are already `DELETED`, so only the grace window and the claim stand between them
 *    and this pass, as before. Live rows are left out of the batch itself, so a large live intent cannot
 *    keep a dead row from being recovered. The grace window ([DEFAULT_GRACE_WINDOW_MILLIS]) stays as
 *    a second guard: a row younger than it is only counted, never touched.
 * 2. **Only an artifact recovery has claimed is deleted.** The claim checks that no owner
 *    references the ref and moves it `REGISTERED` -> `DELETED` in one transaction
 *    ([ArtifactCommitJournalStore.claim]); `commitRow` refuses a ref that is no longer `REGISTERED`.
 *    So a commit and a claim cannot both win, and the grace window only keeps recovery out of the
 *    way of a commit in flight — correctness rests on neither it nor the live check. A row that does own the ref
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
    private val liveIntents: LiveCommitIntents,
    private val readers: ArtifactReaderGate = ArtifactReaderGate()
) {

    @Inject
    constructor(
        journal: ArtifactCommitJournalStore,
        documentStore: SecureDocumentStore,
        dispatchers: CoroutineDispatchers,
        clock: Clock,
        liveIntents: LiveCommitIntents,
        readers: ArtifactReaderGate = ArtifactReaderGate()
    ) : this(
        journal = journal,
        documentStore = documentStore,
        dispatchers = dispatchers,
        clock = clock::millis,
        graceWindowMillis = DEFAULT_GRACE_WINDOW_MILLIS,
        liveIntents = liveIntents,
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

        // The snapshot keeps live rows out of the batch. An intent registered after it can only own
        // rows reserved after it registered, so the check made after a row was read is the one that
        // decides.
        journal.due(dueBefore, limit, liveIntents.snapshot()).forEach { intent ->
            if (liveIntents.isLive(intent.intentId)) return@forEach
            if (recoverOne(intent)) recovered++ else failed++
        }

        return ArtifactCommitRecoveryResult(
            recovered = recovered,
            deferred = journal.deferredCount(dueBefore, liveIntents.snapshot()),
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
     * explain. The live-intent check belongs to the pass, not here: the committer's own rollback
     * runs while its intent is still live and must not be held back by it.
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
        // The store answers by end state: a file that stays keeps the journal row open for a retry.
        return documentStore.deleteArtifact(path)
    }

    companion object {
        /**
         * The second guard. A commit in flight is kept out of the pass by [LiveCommitIntents] at any
         * age (SEC2h-b0); the window still covers journal rows nothing registers as live, such as
         * deletion retirements. Short enough that a real interruption is cleaned up within one
         * background pass.
         */
        val DEFAULT_GRACE_WINDOW_MILLIS: Long = TimeUnit.MINUTES.toMillis(5)
        const val DEFAULT_BATCH_SIZE = 24
    }
}

/** Internal boundary makes the grace, ownership and failure policy testable without Room. */
interface ArtifactCommitJournalStore {
    /** Up to [limit] rows no younger than [dueBefore], oldest first, none of [liveIntentIds]. */
    suspend fun due(dueBefore: Long, limit: Int, liveIntentIds: Set<String>): List<OpenCommitIntent>

    /** Rows younger than [dueBefore] or of [liveIntentIds], each counted once. */
    suspend fun deferredCount(dueBefore: Long, liveIntentIds: Set<String>): Int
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
    /** Rows held back by the grace window or a live commit. They are due work, only not yet. */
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
