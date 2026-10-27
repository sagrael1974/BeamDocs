package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef

/**
 * The one transaction a document deletion depends on being atomic.
 *
 * Today's order is files first, row second, which loses a file whenever the process dies in
 * between and leaves nothing behind that says so. This inverts it: the row and the record of what
 * still has to be swept are written together, and the files are removed afterwards by a caller
 * that can be interrupted without consequence. After the transaction the row does not exist and
 * the files still do — which is a state recovery can read, unlike the current one.
 *
 * The store holds no policy. What to delete, and how each artifact was classified, is decided
 * before it is called; this only makes the writes land together or not at all.
 */
interface DocumentDeletionStore {
    /**
     * Commits [commits] together. A multi-select is one transaction, not one per document: the
     * batch either removes every row it names or none of them, so a failure half-way leaves the
     * selection the user is still looking at intact.
     *
     * Every row is compared with [DocumentDeletionCommit.expectedFingerprint] before anything is
     * written. A row that is gone or changed — a revision saved since the snapshot — makes the
     * whole batch write nothing and come back in [DocumentDeletionOutcome.staleDocumentIds].
     *
     * Before that, every existing row is checked against [DocumentDeletionCommit.precondition]. A
     * row that no longer meets it makes the whole batch write nothing and comes back in
     * [DocumentDeletionOutcome.skippedDocumentIds]: it must be left alone, not planned again.
     */
    suspend fun commitDeletion(commits: List<DocumentDeletionCommit>): DocumentDeletionOutcome
}

/**
 * Everything one deletion writes.
 *
 * [journalIntentId] groups this deletion's [typedArtifacts] in `artifact_commit_journal`, exactly
 * as a commit does — the existing recovery then sweeps them with no change of its own. Each entry
 * of [legacyIntents] carries its own id, because the encrypted locator behind it is addressed by
 * that id alone.
 */
class DocumentDeletionCommit(
    val documentId: Long,
    val journalIntentId: String,
    val typedArtifacts: List<TypedArtifactDeletion>,
    val legacyIntents: List<LegacyArtifactDeleteIntent>,
    /** The snapshot's token of the row; see [DocumentDeletionStore.commitDeletion]. */
    val expectedFingerprint: Any,
    /** What must still hold for the row inside the transaction; see [DocumentDeletionPrecondition]. */
    val precondition: DocumentDeletionPrecondition = DocumentDeletionPrecondition.None
) {
    override fun toString(): String = "DocumentDeletionCommit(redacted)"
}

/**
 * Why the row may be deleted, re-checked inside the deletion transaction.
 *
 * A fingerprint cannot carry this. The coordinator re-plans a changed row from a fresh snapshot, so
 * a draft that was saved between selection and transaction arrives with the saved row's
 * fingerprint and would simply be deleted. Only a check against the row as the transaction sees it
 * can tell that it is no longer what the caller selected.
 */
sealed interface DocumentDeletionPrecondition {
    /** A user delete: the row goes whatever it holds. */
    data object None : DocumentDeletionPrecondition

    /** Startup cleanup: the row must still be a draft (`isPending`) created before [cutoffMillis]. */
    data class ExpiredDraft(val cutoffMillis: Long) : DocumentDeletionPrecondition
}

/**
 * A registry-backed artifact of the document being deleted.
 *
 * [storageKey] is opaque and comes from the registry record, never from a path. It is journalled so
 * recovery can find the bytes after the owning row is gone.
 */
class TypedArtifactDeletion(
    val ref: ArtifactRef,
    val storageKey: String
)

/**
 * A pre-registry artifact of the document being deleted, named only by [intentId].
 *
 * [artifactId] is set when the document also had a `MIGRATION_PENDING` registry record, which
 * recovery carries to `DELETED` once the file is confirmed gone. The locator itself is not here and
 * never will be: it lives encrypted in `LegacyDeletionIntentStore` under [intentId].
 */
class LegacyArtifactDeleteIntent(
    val intentId: String,
    val kind: ArtifactKind,
    val artifactId: String?
)

/**
 * What the transaction did.
 *
 * [unexpectedTransitions] counts only the case worth reporting: a typed ref whose registry record
 * has vanished or whose kind disagrees. A ref already `DELETED` is not counted — someone else got
 * there first, which is a success.
 */
class DocumentDeletionOutcome(
    val typedArtifactsRetired: Int,
    val legacyIntentsOpened: Int,
    val unexpectedTransitions: Int,
    /** Rows that changed or vanished since their snapshot. Non-empty means nothing was written. */
    val staleDocumentIds: List<Long> = emptyList(),
    /** Rows that no longer meet their precondition. Non-empty means nothing was written. */
    val skippedDocumentIds: List<Long> = emptyList()
) {
    companion object {
        fun stale(documentIds: List<Long>) = DocumentDeletionOutcome(0, 0, 0, staleDocumentIds = documentIds)

        fun skipped(documentIds: List<Long>) = DocumentDeletionOutcome(0, 0, 0, skippedDocumentIds = documentIds)
    }
}
