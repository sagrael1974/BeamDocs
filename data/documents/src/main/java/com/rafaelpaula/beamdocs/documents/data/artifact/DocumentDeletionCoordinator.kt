package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.common.runCatchingNonSuspending
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionIntentStore
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactDeletionRecovery
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The one way a document is deleted. It exists so callers depend on the operation rather than on
 * [DocumentDeletionCoordinator]'s five collaborators.
 */
interface DocumentDeleter {
    /** Deletes [documentId] and everything it owns. A document that is already gone is a no-op. */
    suspend fun delete(documentId: Long)

    /**
     * Deletes [documentIds] as one operation. A multi-select is a batch, not a loop: the rows go
     * in a single transaction, so a failure leaves every document the user selected still there.
     * Ids that no longer exist are skipped; an empty selection is a no-op.
     */
    suspend fun delete(documentIds: Collection<Long>)

    /**
     * Deletes [documentId] only if, inside the deletion transaction, it is still a draft created
     * before [cutoffMillis]. Returns `true` when it was deleted, and `false` when it was already gone
     * or no longer eligible — a draft saved since it was selected. An ineligible row keeps its row,
     * files, registry states, journal and intents exactly as they were.
     */
    suspend fun deleteExpiredDraft(documentId: Long, cutoffMillis: Long): Boolean
}

/**
 * Deletes documents in the only order that survives a process death.
 *
 * The order it replaces removed the files first and the row second, so a kill in between left a
 * document row pointing at files that were already gone — and nothing anywhere said so. This does
 * the opposite: the row disappears together with a durable record of what still has to be swept,
 * and the files go afterwards.
 *
 * Four steps, and each one exists because of what a crash between it and the next would leave:
 *
 * 1. **Snapshot.** After `DELETE FROM documents` the source columns are gone and CASCADE has taken
 *    the OCR rows, so everything is read first. This is not an optimisation — it is the reason the
 *    old order existed at all.
 * 2. **Prepare the legacy payloads.** Encrypted, outside the database, before the transaction. A
 *    payload whose transaction never commits is discarded immediately; one that outlives an abrupt
 *    kill is swept later by the bounded orphan cleanup. A payload that cannot be written stops the
 *    whole batch here, because its file would otherwise outlive the row with nothing to sweep it.
 * 3. **The transaction.** The journal rows, the registry transitions, the legacy intents and the
 *    document rows land together or not at all — for the whole batch, not per document. Once
 *    started it is not cancellable: what it committed must reach the tail.
 * 4. **The tail.** Files, in `NonCancellable`. A cancelled caller must not leave half the artifacts
 *    behind, and the `CancellationException` still reaches it afterwards.
 *
 * OCR text values are never journalled and never reach `deleteArtifact`: those columns hold either
 * a stored artifact's locator or the text inline, and `deleteTextArtifact` is the one member that
 * takes both.
 */
@Singleton
class DocumentDeletionCoordinator internal constructor(
    private val snapshots: DocumentDeletionSnapshotReader,
    private val deletionStore: DocumentDeletionStore,
    intentStore: LegacyDeletionIntentStore,
    journalRecovery: ArtifactCommitJournalRecovery,
    legacyRecovery: LegacyArtifactDeletionRecovery,
    private val documentStore: SecureDocumentStore,
    newIntentId: () -> String,
    readers: ArtifactReaderGate = ArtifactReaderGate(),
    materialization: ArtifactMaterializationScheduler = NoArtifactMaterialization
) : DocumentDeleter {

    private val retirement =
        ArtifactRetirement(intentStore, journalRecovery, legacyRecovery, readers, materialization, newIntentId)

    @Inject
    constructor(
        snapshots: DocumentDeletionSnapshotReader,
        deletionStore: DocumentDeletionStore,
        intentStore: LegacyDeletionIntentStore,
        journalRecovery: ArtifactCommitJournalRecovery,
        legacyRecovery: LegacyArtifactDeletionRecovery,
        documentStore: SecureDocumentStore,
        readers: ArtifactReaderGate,
        materialization: ArtifactMaterializationScheduler
    ) : this(
        snapshots = snapshots,
        deletionStore = deletionStore,
        intentStore = intentStore,
        journalRecovery = journalRecovery,
        legacyRecovery = legacyRecovery,
        documentStore = documentStore,
        newIntentId = { UUID.randomUUID().toString() },
        readers = readers,
        materialization = materialization
    )

    override suspend fun delete(documentId: Long) = delete(listOf(documentId))

    /**
     * A row that changed between its snapshot and the transaction — typically a revision saved
     * meanwhile — would leave the new revision's artifacts with no owner and no journal. The store
     * refuses such a batch whole, and the batch is planned again from fresh snapshots.
     */
    override suspend fun delete(documentIds: Collection<Long>) {
        deleteWhere(documentIds.distinct(), DocumentDeletionPrecondition.None)
    }

    /**
     * The stale re-plan above is exactly what made this unsafe: a draft saved after it was selected
     * came back with a fresh snapshot and was deleted anyway. The precondition travels into the
     * transaction instead, and a row that fails it is left alone rather than planned again.
     */
    override suspend fun deleteExpiredDraft(documentId: Long, cutoffMillis: Long): Boolean =
        deleteWhere(listOf(documentId), DocumentDeletionPrecondition.ExpiredDraft(cutoffMillis))

    /** Returns `true` when the rows were deleted, `false` when none was left or one was skipped. */
    private suspend fun deleteWhere(ids: List<Long>, precondition: DocumentDeletionPrecondition): Boolean {
        repeat(MAX_ATTEMPTS) {
            val planned = planAll(ids, precondition)
            if (planned.isEmpty()) return false

            val outcome = commit(planned)
            // Each branch does the cleanup its outcome calls for first; a cancellation that arrived
            // during the commit reaches the caller only after it.
            if (outcome.skippedDocumentIds.isNotEmpty()) {
                retirement.discard(planned.map(PlannedDeletion::retirement))
                currentCoroutineContext().ensureActive()
                return false
            }
            if (outcome.staleDocumentIds.isEmpty()) {
                runTail(planned)
                currentCoroutineContext().ensureActive()
                return true
            }
            retirement.discard(planned.map(PlannedDeletion::retirement))
            currentCoroutineContext().ensureActive()
        }
        throw IllegalStateException("Documents kept changing during deletion.")
    }

    /**
     * Runs the transaction and returns what it did. A failure is rethrown only when the transaction
     * returned nothing, after every prepared payload has been taken back.
     *
     * Room can commit and still report the caller's cancellation on the way out. Treated as a
     * failure, that cancellation would take back the payloads of intents the commit had just
     * published, and recovery would close them as `Missing` with their files still on disk.
     * `NonCancellable` keeps the transaction itself from seeing the cancellation, but not the hand
     * back: Room's transaction coroutine is a child of this one and can finish after the result is
     * delivered, and `withContext` then resumes a cancelled caller with the exception. So the outcome
     * is captured inside the block, and the decision rests on whether it exists, never on whether
     * an exception arrived. The caller rethrows the cancellation after the outcome's cleanup.
     */
    private suspend fun commit(planned: List<PlannedDeletion>): DocumentDeletionOutcome {
        var outcome: DocumentDeletionOutcome? = null
        try {
            // The last point where a cancellation still stops the deletion.
            currentCoroutineContext().ensureActive()
            withContext(NonCancellable) {
                outcome = deletionStore.commitDeletion(planned.map(PlannedDeletion::commit))
            }
        } catch (failure: Throwable) {
            outcome?.let { committed -> return committed }
            // The rows are still there, so nothing may claim their artifacts. Take every payload
            // back before it can be mistaken for work left by a crash — including the payloads of
            // the documents that would have succeeded, because none of them was written.
            retirement.discard(planned.map(PlannedDeletion::retirement))
            throw failure
        }
        return checkNotNull(outcome)
    }

    /** Plans every document or none: a failure part-way takes back what the earlier ones wrote. */
    private suspend fun planAll(ids: List<Long>, precondition: DocumentDeletionPrecondition): List<PlannedDeletion> {
        val planned = mutableListOf<PlannedDeletion>()
        try {
            ids.forEach { id -> plan(id, precondition)?.let(planned::add) }
        } catch (failure: Throwable) {
            retirement.discard(planned.map(PlannedDeletion::retirement))
            throw failure
        }
        return planned
    }

    /** Reads what one document owns and writes its payloads, before anything is committed. */
    private suspend fun plan(documentId: Long, precondition: DocumentDeletionPrecondition): PlannedDeletion? {
        val snapshot = snapshots.snapshot(documentId) ?: return null
        return PlannedDeletion(
            snapshot,
            retirement.plan(snapshot.typedArtifacts, snapshot.legacyArtifacts),
            precondition
        )
    }

    /**
     * The rows are already gone, so nothing here may fail the caller. `NonCancellable` is what keeps
     * a cancelled coroutine from leaving half the artifacts on disk; the journal and the intents
     * cover the rest if the process dies mid-tail.
     *
     * `runPending()` sweeps every open intent, not this batch's own, so a batch runs it once at the
     * end rather than once per document.
     */
    private suspend fun runTail(planned: List<PlannedDeletion>) {
        withContext(NonCancellable) {
            planned.forEach { deletion ->
                retirement.retireTyped(deletion.retirement)
                deletion.snapshot.ocrTextValues.forEach { value ->
                    runCatchingNonSuspending { documentStore.deleteTextArtifact(value) }
                }
            }
            retirement.runPendingLegacy(planned.map(PlannedDeletion::retirement))
        }
    }

    /** One document's share of the batch: what it owns, and what was written for it up front. */
    private class PlannedDeletion(
        val snapshot: DocumentDeletionSnapshot,
        val retirement: ArtifactRetirementPlan,
        val precondition: DocumentDeletionPrecondition
    ) {
        val commit: DocumentDeletionCommit
            get() = DocumentDeletionCommit(
                documentId = snapshot.documentId,
                journalIntentId = retirement.journalIntentId,
                typedArtifacts = retirement.typedArtifacts,
                legacyIntents = retirement.legacyIntents,
                expectedFingerprint = snapshot.fingerprint,
                precondition = precondition
            )
    }

    private companion object {
        /** Each attempt loses only to a save that committed in between; three is generous. */
        const val MAX_ATTEMPTS = 3
    }
}
