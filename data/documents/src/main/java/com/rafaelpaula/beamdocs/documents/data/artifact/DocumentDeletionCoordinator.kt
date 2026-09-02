package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.file.LegacyDeletionIntentPrepareResult
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionIntentStore
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactDeletionRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OpenCommitIntent
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Deletes one document in the only order that survives a process death.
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
 *    kill is swept later by the bounded orphan cleanup.
 * 3. **The transaction.** The journal rows, the registry transitions, the legacy intents and the
 *    document row land together or not at all.
 * 4. **The tail.** Files, in `NonCancellable`. A cancelled caller must not leave half the artifacts
 *    behind, and the `CancellationException` still reaches it afterwards.
 *
 * OCR text values are never journalled and never reach `deleteArtifact`: those columns hold either
 * a stored artifact's locator or the text inline, and `deleteTextArtifact` is the one member that
 * takes both.
 */
/**
 * The one way a document is deleted. It exists so callers depend on the operation rather than on
 * [DocumentDeletionCoordinator]'s five collaborators.
 */
interface DocumentDeleter {
    /** Deletes [documentId] and everything it owns. A document that is already gone is a no-op. */
    suspend fun delete(documentId: Long)
}

@Singleton
class DocumentDeletionCoordinator internal constructor(
    private val snapshots: DocumentDeletionSnapshotReader,
    private val deletionStore: DocumentDeletionStore,
    private val intentStore: LegacyDeletionIntentStore,
    private val journalRecovery: ArtifactCommitJournalRecovery,
    private val legacyRecovery: LegacyArtifactDeletionRecovery,
    private val documentStore: SecureDocumentStore,
    private val newIntentId: () -> String
) : DocumentDeleter {

    @Inject
    constructor(
        snapshots: DocumentDeletionSnapshotReader,
        deletionStore: DocumentDeletionStore,
        intentStore: LegacyDeletionIntentStore,
        journalRecovery: ArtifactCommitJournalRecovery,
        legacyRecovery: LegacyArtifactDeletionRecovery,
        documentStore: SecureDocumentStore
    ) : this(
        snapshots = snapshots,
        deletionStore = deletionStore,
        intentStore = intentStore,
        journalRecovery = journalRecovery,
        legacyRecovery = legacyRecovery,
        documentStore = documentStore,
        newIntentId = { UUID.randomUUID().toString() }
    )

    override suspend fun delete(documentId: Long) {
        val snapshot = snapshots.snapshot(documentId) ?: return
        val journalIntentId = newIntentId()
        val prepared = prepareLegacyIntents(snapshot)

        try {
            deletionStore.commitDeletion(
                DocumentDeletionCommit(
                    documentId = documentId,
                    journalIntentId = journalIntentId,
                    typedArtifacts = snapshot.typedArtifacts,
                    legacyIntents = prepared.map { it.intent }
                )
            )
        } catch (failure: Throwable) {
            // The row is still there, so nothing may claim its artifacts. Take the payloads back
            // before they can be mistaken for work left by a crash.
            prepared.forEach { intentStore.discard(it.intent.intentId) }
            throw failure
        }

        runTail(snapshot, journalIntentId, prepared.isNotEmpty())
    }

    /**
     * A locator the target policy refuses is dropped here rather than journalled: an intent that can
     * never become `Readable` would sit in the table forever. The file is left untouched, which is
     * the safe half of a refusal — we do not delete what we cannot verify is ours.
     */
    private fun prepareLegacyIntents(snapshot: DocumentDeletionSnapshot): List<PreparedIntent> =
        snapshot.legacyArtifacts.mapNotNull { target ->
            val intentId = newIntentId()
            when (intentStore.prepare(intentId, target.locator)) {
                LegacyDeletionIntentPrepareResult.Prepared -> PreparedIntent(
                    LegacyArtifactDeleteIntent(
                        intentId = intentId,
                        kind = target.kind,
                        artifactId = target.artifactId
                    )
                )
                LegacyDeletionIntentPrepareResult.Quarantined,
                LegacyDeletionIntentPrepareResult.Failed -> null
            }
        }

    /**
     * The row is already gone, so nothing here may fail the caller. `NonCancellable` is what keeps a
     * cancelled coroutine from leaving half the artifacts on disk; the journal and the intents cover
     * the rest if the process dies mid-tail.
     */
    private suspend fun runTail(
        snapshot: DocumentDeletionSnapshot,
        journalIntentId: String,
        hasLegacyWork: Boolean
    ) {
        withContext(NonCancellable) {
            snapshot.typedArtifacts.forEach { artifact ->
                // The journal already covers this if we die here; running it now is what makes the
                // deletion feel immediate instead of waiting for a background pass.
                runCatching {
                    journalRecovery.retireReserved(
                        OpenCommitIntent(
                            intentId = journalIntentId,
                            artifactId = artifact.ref.id.value,
                            kind = artifact.ref.kind.token,
                            storageKey = artifact.storageKey,
                            createdAt = 0L
                        )
                    )
                }
            }
            snapshot.ocrTextValues.forEach { value ->
                runCatching { documentStore.deleteTextArtifact(value) }
            }
            if (hasLegacyWork) {
                runCatching { legacyRecovery.runPending() }
            }
        }
    }

    private class PreparedIntent(val intent: LegacyArtifactDeleteIntent)
}
