package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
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
 * 2. **Only an artifact no owner references is deleted.** The owner check runs before the file is
 *    removed; a row that does own the ref closes the journal and nothing else.
 * 3. **Every database or storage failure leaves the journal row behind.** The pass is re-entrant by
 *    design — it never trades an unfinished cleanup for a lost signal. Cancellation is not one of
 *    those failures: it is not a business outcome, so it propagates and the worker stops instead of
 *    reporting a swept or failed journal it never looked at.
 *
 * The steps are deliberately not wrapped in one transaction. Retiring the ref and closing the
 * journal are separately idempotent, so a kill between them costs one more pass, and keeping them
 * apart is what makes the whole decision testable outside an instrumented environment.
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
        readers: ArtifactReaderGate = ArtifactReaderGate()
    ) : this(
        journal = journal,
        documentStore = documentStore,
        dispatchers = dispatchers,
        clock = System::currentTimeMillis,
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
        sweep(intent)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        false
    }

    private suspend fun sweep(intent: OpenCommitIntent): Boolean {
        val kind = ArtifactKind.fromToken(intent.kind)
        val id = ArtifactId.parseOrNull(intent.artifactId)
        if (kind == null || id == null) return retireUnusable(intent)

        if (journal.isReferencedByOwner(ArtifactRefCodec.encode(kind.refOf(id)))) {
            // The owning write did land. Close the signal and leave file and ref exactly as they are.
            journal.close(intent.intentId, intent.artifactId)
            return true
        }

        return retireReserved(intent)
    }

    /**
     * Takes one reserved artifact back: the file under its storage key, then the ref, then the
     * journal row that named both. The order matters — closing the journal first would drop the only
     * durable signal that the artifact still needs taking back.
     *
     * `DocumentArtifactCommitter` calls this directly for its in-process rollback, so a commit that
     * fails while the process is alive and one that is finished by a later recovery pass retire the
     * artifact in exactly the same way. The only difference is that the committer already knows no
     * owner references the ref, because it never wrote the row.
     */
    internal suspend fun retireReserved(intent: OpenCommitIntent): Boolean {
        val kind = ArtifactKind.fromToken(intent.kind) ?: return retireUnusable(intent)
        if (!deleteArtifact(intent.storageKey, kind)) return false
        if (!retire(intent.artifactId)) return false
        journal.close(intent.intentId, intent.artifactId)
        return true
    }

    /**
     * A corrupt kind or id cannot name a directory, and no owner column can hold a ref that does not
     * decode — so there is nothing to look up and nothing to delete. Retiring the reserved row is
     * still worth doing, and closing the journal stops an unrecoverable row from retrying forever.
     */
    private suspend fun retireUnusable(intent: OpenCommitIntent): Boolean {
        if (!retire(intent.artifactId)) return false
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

    private suspend fun retire(artifactId: String): Boolean =
        when (journal.retire(artifactId, clock())) {
            ArtifactRetireOutcome.RETIRED, ArtifactRetireOutcome.ALREADY_RETIRED -> true
            ArtifactRetireOutcome.STILL_LIVE -> false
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
    suspend fun isReferencedByOwner(encodedRef: String): Boolean
    suspend fun retire(artifactId: String, updatedAt: Long): ArtifactRetireOutcome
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
