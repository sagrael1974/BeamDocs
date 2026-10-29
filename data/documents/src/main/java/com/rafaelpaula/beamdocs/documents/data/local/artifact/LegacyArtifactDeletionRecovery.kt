package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionIntentReadResult
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionIntentStore
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionTargetPolicy
import com.rafaelpaula.beamdocs.core.file.OrphanTextArtifactStore
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Finishes the deletion of pre-registry artifacts whose owning document row is already gone.
 *
 * `RoomDocumentDeletionStore` writes the intent in the same transaction that removes the document,
 * so a surviving intent means one thing only: the file was never confirmed deleted. This takes it
 * from there, and is safe to run again at any point — every step is idempotent and every failure
 * leaves the intent for the next pass.
 *
 * Four rules hold for every intent, and the tests pin each one:
 *
 * 1. **The locator is read once, immediately before it is used.** It comes from
 *    [LegacyDeletionIntentStore], never from the database, and only a `Readable` result may lead to
 *    a deletion. A decryption failure is never read as consent.
 * 2. **A file another document still points at is not deleted.** The comparison is between
 *    canonical targets, not raw strings, because `file://` and `./` aliases name the same file.
 * 3. **Nothing closes before the file's absence is confirmed.** The store swallows its own IO
 *    failures, so the only honest confirmation is asking the filesystem again.
 * 4. **No locator reaches a log, a counter or an exception.** The report is counts only.
 *
 * The sweep of open intents needs no grace window: a commit may still be in flight when its journal
 * row is read, but a deletion intent is only ever written by a transaction that has already removed
 * the document. There is nothing to race with. The orphan-payload pass that follows it is the one
 * exception, and it is why [DEFAULT_GRACE_WINDOW_MILLIS] exists -- see [sweepOrphanPayloads].
 */
@Singleton
class LegacyArtifactDeletionRecovery internal constructor(
    private val records: LegacyDeletionRecords,
    private val intentStore: LegacyDeletionIntentStore,
    private val targetPolicy: LegacyDeletionTargetPolicy,
    private val documentStore: SecureDocumentStore,
    private val orphanTextArtifacts: OrphanTextArtifactStore,
    private val dispatchers: CoroutineDispatchers,
    private val clock: () -> Long,
    private val graceWindowMillis: Long,
    private val readers: ArtifactReaderGate = ArtifactReaderGate()
) {

    @Inject
    constructor(
        records: LegacyDeletionRecords,
        intentStore: LegacyDeletionIntentStore,
        targetPolicy: LegacyDeletionTargetPolicy,
        documentStore: SecureDocumentStore,
        orphanTextArtifacts: OrphanTextArtifactStore,
        dispatchers: CoroutineDispatchers,
        readers: ArtifactReaderGate = ArtifactReaderGate()
    ) : this(
        records = records,
        intentStore = intentStore,
        targetPolicy = targetPolicy,
        documentStore = documentStore,
        orphanTextArtifacts = orphanTextArtifacts,
        dispatchers = dispatchers,
        clock = System::currentTimeMillis,
        graceWindowMillis = DEFAULT_GRACE_WINDOW_MILLIS,
        readers = readers
    )

    suspend fun runPending(limit: Int = DEFAULT_BATCH_SIZE): LegacyDeletionRecoveryReport =
        withContext(dispatchers.io) {
            require(limit > 0) { "Recovery batch size must be positive." }
            try {
                runPass(limit)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                LegacyDeletionRecoveryReport.UNREADABLE
            }
        }

    private suspend fun runPass(limit: Int): LegacyDeletionRecoveryReport {
        // A legacy locator may be a file a reader picked before the deletion committed.
        if (!readers.isIdle) return LegacyDeletionRecoveryReport.UNREADABLE.copy(remaining = records.openCount())
        var deleted = 0
        var shared = 0
        var alreadyGone = 0
        var quarantined = 0
        var retryable = 0
        val stillOpen = mutableListOf<String>()

        records.pending(limit).forEach { intent ->
            when (sweep(intent)) {
                Outcome.DELETED -> deleted++
                Outcome.SHARED -> shared++
                Outcome.ALREADY_GONE -> alreadyGone++
                Outcome.QUARANTINED -> {
                    quarantined++
                    stillOpen += intent.intentId
                }
                Outcome.RETRYABLE -> {
                    retryable++
                    stillOpen += intent.intentId
                }
            }
        }

        // One write for the whole batch, after the sweep rather than inside it: an intent this
        // pass could not close must not be able to hold the head of the next one. Both outcomes
        // are marked, because a payload that never becomes readable and a file that never confirms
        // deleted block the queue in exactly the same way.
        markAttempted(stillOpen)

        return LegacyDeletionRecoveryReport(
            deleted = deleted,
            shared = shared,
            alreadyGone = alreadyGone,
            quarantined = quarantined,
            retryable = retryable,
            remaining = records.openCount(),
            orphanPayloadsRemoved = sweepOrphanPayloads(),
            orphanTextArtifactsRemoved = sweepOrphanTextArtifacts(limit)
        )
    }

    /**
     * Best-effort ordering mark. It must never fail the pass that earned it: the sweep already
     * did its work, and a failed mark only costs the next pass its head start.
     */
    private suspend fun markAttempted(intentIds: List<String>) {
        if (intentIds.isEmpty()) return
        try {
            records.markAttempted(intentIds, clock())
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            // Intentionally silent: the intents stay open and the next pass retries them anyway.
        }
    }

    /**
     * Removes payloads whose intent was never published.
     *
     * `prepare` writes the payload before the deleting transaction, so a crash in between leaves a
     * file no row will ever name. It is not dangerous -- it is an encrypted path to a file that may
     * well still be in use -- but it is unreachable, and unreachable ciphertext of a path is exactly
     * what should not accumulate in `filesDir`.
     *
     * Two things keep this off a live payload, and the first one only holds because the store
     * owns the order: it lists the directory and then calls back for the open ids, so an intent
     * published in between is in the id set even though its file was already on the list. Reading
     * the ids here and passing them in would reverse that and leave only the second guard --
     * nothing younger than [graceWindowMillis] is touched, which covers the window between
     * `prepare` and the commit that publishes it.
     *
     * Failures here are not reported as retryable. A payload that could not be deleted is house-
     * keeping, not a broken deletion, and it must never be the reason the worker comes back.
     */
    private suspend fun sweepOrphanPayloads(): Int {
        val writtenBefore = clock() - graceWindowMillis
        return suspendRunCatching {
            intentStore.sweepOrphans(
                liveIntentIds = { records.allOpenIntentIds() },
                writtenBefore = writtenBefore
            ).removed
        }.getOrDefault(0)
    }

    /**
     * Removes the OCR text files of documents that no longer exist.
     *
     * The five OCR columns are journalled nowhere, so a process death between the deleting
     * transaction and the tail that removes them leaves their files with nothing naming them --
     * the row is gone and the CASCADE took the OCR row with it. The file name is what survives:
     * every text artifact is `document_<id>_<kind>.bdtxt`, so the owner can be read back and
     * checked against the database.
     *
     * Same order as the payload sweep, for the same reason: the directory is listed first and
     * the database asked second, so an artifact written for a row created in between is simply
     * not on the list. The grace window holds back anything young enough to belong to a write
     * still in flight.
     *
     * **A missing ref is not evidence.** A living document may hold its OCR text inline or in a
     * file no column currently points at. Only the absence of the document row counts here.
     *
     * Failures are not retryable, exactly as for the payloads: housekeeping must never be the
     * reason the worker comes back.
     */
    private suspend fun sweepOrphanTextArtifacts(limit: Int): Int = suspendRunCatching {
        val candidates = orphanTextArtifacts.candidates(
            writtenBefore = clock() - graceWindowMillis,
            limit = limit
        )
        if (candidates.isEmpty()) return@suspendRunCatching 0
        val living = records.existingDocumentIds(candidates.map { it.documentId }.toSet())
        candidates.count { candidate ->
            candidate.documentId !in living && orphanTextArtifacts.delete(candidate)
        }
    }.getOrDefault(0)


    private suspend fun sweep(intent: OpenLegacyDeletionIntent): Outcome = try {
        sweepOne(intent)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        Outcome.RETRYABLE
    }

    private suspend fun sweepOne(intent: OpenLegacyDeletionIntent): Outcome {
        val kind = ArtifactKind.fromToken(intent.kind)
        return when (val payload = intentStore.read(intent.intentId)) {
            // A kind that does not decode leaves no registry record to finalize, but the target is
            // known and still ours to remove: the file is the part that matters.
            is LegacyDeletionIntentReadResult.Readable ->
                deleteAndClose(intent, payload.target, kind)

            // No payload: either it was never written, or an earlier pass already removed it after
            // confirming the file was gone. Both mean there is nothing left to delete.
            LegacyDeletionIntentReadResult.Missing -> {
                finalizeRegistry(intent, kind)
                close(intent)
                Outcome.ALREADY_GONE
            }

            // Transient. The intent stays untouched so the next pass can try again.
            LegacyDeletionIntentReadResult.KeyUnavailable -> Outcome.RETRYABLE

            // The payload is unreadable or its target is not one we may delete. Neither is consent
            // to delete anything, and neither is a reason to forget the intent: it stays, counted.
            LegacyDeletionIntentReadResult.Corrupt,
            LegacyDeletionIntentReadResult.Quarantined -> Outcome.QUARANTINED
        }
    }

    private suspend fun deleteAndClose(
        intent: OpenLegacyDeletionIntent,
        target: File,
        kind: ArtifactKind?
    ): Outcome {
        if (isStillOwned(target)) {
            // Another document points at the same file. Its owner is gone, so the intent is done,
            // but the file belongs to someone else now.
            close(intent)
            return Outcome.SHARED
        }

        if (!deleteConfirmed(target)) return Outcome.RETRYABLE
        if (!finalizeRegistry(intent, kind)) return Outcome.RETRYABLE
        close(intent)
        return Outcome.DELETED
    }

    /**
     * The store reports no IO failure of its own, so the absence of the file is the only evidence
     * the deletion worked. A file that is still there leaves the intent open.
     */
    private fun deleteConfirmed(target: File): Boolean {
        val path = target.absolutePath
        if (!documentStore.exists(path)) return true
        documentStore.deleteArtifact(path)
        return !documentStore.exists(path)
    }

    private suspend fun isStillOwned(target: File): Boolean =
        targetPolicy.anyNames(records.locatorsNaming(target.name), target)

    /**
     * Carries the deleted owner's `MIGRATION_PENDING` record to `DELETED` and drops the escrow
     * locator that pointed at the file we just removed. Both are skipped when the document had no
     * registry record at all, which is the common pre-registry case.
     */
    private suspend fun finalizeRegistry(
        intent: OpenLegacyDeletionIntent,
        kind: ArtifactKind?
    ): Boolean {
        val artifactId = intent.artifactId ?: return true
        if (kind == null) return true
        if (!records.retireMigrationPending(artifactId, kind)) return false
        records.deleteEscrowLocator(artifactId)
        return true
    }

    /**
     * Payload first, row second. A kill in between leaves an intent whose next read is `Missing`,
     * which closes cleanly; the other order would leave a payload nothing points at.
     */
    private suspend fun close(intent: OpenLegacyDeletionIntent) {
        intentStore.discard(intent.intentId)
        records.close(intent.intentId)
    }

    private enum class Outcome { DELETED, SHARED, ALREADY_GONE, QUARANTINED, RETRYABLE }

    companion object {
        const val DEFAULT_BATCH_SIZE = 24

        /**
         * How long a payload is left alone before it counts as orphaned. It only has to outlast the
         * gap between `prepare` and the transaction that publishes the intent, which is one Room
         * write; five minutes matches the commit journal and is generous by orders of magnitude.
         */
        val DEFAULT_GRACE_WINDOW_MILLIS: Long = TimeUnit.MINUTES.toMillis(5)
    }
}

/** Internal boundary: makes the sweep policy testable without Room. */
interface LegacyDeletionRecords {
    suspend fun pending(limit: Int): List<OpenLegacyDeletionIntent>

    suspend fun openCount(): Int

    /**
     * Moves the intents a pass could not close behind the ones it never saw.
     *
     * They stay open and stay counted -- this is an ordering mark, not a close. Without it the
     * oldest permanently unclosable intents would fill every batch and no later intent would be
     * swept again.
     */
    suspend fun markAttempted(intentIds: List<String>, at: Long)

    suspend fun close(intentId: String): Boolean

    /** Raw locators of living documents that could name a file called [fileName]. */
    suspend fun locatorsNaming(fileName: String): List<String>

    /** `MIGRATION_PENDING` -> `DELETED` through the state machine. `false` means try again later. */
    suspend fun retireMigrationPending(artifactId: String, kind: ArtifactKind): Boolean

    /** Drops the escrow locator of an artifact whose file is confirmed gone. */
    suspend fun deleteEscrowLocator(artifactId: String)

    /** Every open intent id, not just one batch: a payload is an orphan only if none names it. */
    suspend fun allOpenIntentIds(): Set<String>

    /**
     * Which of [candidates] still have a document row.
     *
     * Asked about a bounded set rather than answered with every id in the table, so the query
     * stays the size of one sweep batch. A missing id is the only evidence the orphan sweep
     * accepts: whether any column still points at the file is irrelevant and never consulted.
     */
    suspend fun existingDocumentIds(candidates: Set<Long>): Set<Long>
}

/** One open deletion intent. It names no file: [intentId] resolves to the locator, elsewhere. */
class OpenLegacyDeletionIntent(
    val intentId: String,
    val kind: String,
    val artifactId: String?,
    val createdAt: Long
) {
    override fun toString(): String = "OpenLegacyDeletionIntent(redacted)"
}

/**
 * Counts only. A locator never appears here, which is why the quarantined cases are a number and
 * not a list of what was refused.
 */
data class LegacyDeletionRecoveryReport(
    val deleted: Int,
    /** Files another living document still points at. The intent closed; the file stayed. */
    val shared: Int,
    /** Intents whose payload was already gone. Nothing to delete, so they closed. */
    val alreadyGone: Int,
    /** Unreadable payloads and targets outside the allowed roots. Kept, never deleted. */
    val quarantined: Int,
    val retryable: Int,
    val remaining: Int,
    /** Payloads whose intent was never published. Housekeeping -- never a reason to retry. */
    val orphanPayloadsRemoved: Int = 0,
    /** OCR text files of documents that no longer exist. Housekeeping, like the payloads. */
    val orphanTextArtifactsRemoved: Int = 0
) {
    /** Intents this pass took off the table. Quarantined ones are not among them. */
    val closed: Int get() = deleted + shared + alreadyGone

    /**
     * Retry while the sweep is still draining. A transient failure always earns another attempt,
     * and so does a backlog the batch limit cut short. A pass that closed nothing does not: a
     * quarantined intent stays open by design, so `remaining > 0` on its own would make the worker
     * come back forever for payloads it has already refused.
     */
    val needsRetry: Boolean get() = retryable > 0 || (closed > 0 && remaining > 0)

    companion object {
        /** The intent table could not be read: nothing was swept, so a later pass must come back. */
        val UNREADABLE = LegacyDeletionRecoveryReport(
            deleted = 0,
            shared = 0,
            alreadyGone = 0,
            quarantined = 0,
            retryable = 1,
            remaining = 0
        )
    }
}
