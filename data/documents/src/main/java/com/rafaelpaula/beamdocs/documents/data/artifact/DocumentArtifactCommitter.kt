package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OpenCommitIntent
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Commits already-produced artifacts under fresh refs, together with the row that owns them.
 *
 * This is the ref-first write path for newly created documents (S0-c). It generalises the two
 * primitives that already existed rather than adding a third: `RoomDocumentArtifactStore.promoteStaged`
 * for "mint, copy under the storage key, retire the ref if the copy fails", and
 * `RoomArtifactMaterializationStore.commit` for "registry row and owner column, atomically".
 *
 * The order is the materialiser's, and each step exists because of the crash it survives:
 *
 * 1. **Reserve** — one transaction mints the `REGISTERED` refs *and* journals them, before any byte
 *    is written. Minting first would leave a window in which an interrupted commit has artifacts
 *    nothing can name.
 * 2. **Copy** the bytes under each reserved storage key.
 * 3. **Write the owning row and close the journal in one transaction.** A surviving journal row
 *    therefore means exactly one thing — the row was never written — so
 *    [ArtifactCommitJournalRecovery] never has to guess what a kill interrupted.
 * 4. **Delete the plaintext sources**, best effort: the row already owns encrypted copies, and a
 *    failed delete must never turn a committed document into a lost one.
 *
 * **What it takes back, and what it never touches.** Every exit that does not commit retires exactly
 * the refs this call reserved and the files it copied under them — through
 * [ArtifactCommitJournalRecovery.retireReserved], so an in-process rollback and a rollback finished
 * by a later background pass do the identical thing. The caller's source files are *not* part of
 * that: they were produced before the commit and stay the caller's to discard, which is what keeps a
 * source document safe on every failing branch.
 *
 * **Dispatcher:** this class owns [CoroutineDispatchers.io] for the store, the copies and the
 * transactions. The caller does not pick one.
 */
@Singleton
class DocumentArtifactCommitter internal constructor(
    private val store: ArtifactCommitStore,
    private val recovery: ArtifactCommitJournalRecovery,
    private val documentStore: SecureDocumentStore,
    private val dispatchers: CoroutineDispatchers,
    private val intentIds: () -> String
) {

    @Inject
    constructor(
        store: ArtifactCommitStore,
        recovery: ArtifactCommitJournalRecovery,
        documentStore: SecureDocumentStore,
        dispatchers: CoroutineDispatchers
    ) : this(
        store = store,
        recovery = recovery,
        documentStore = documentStore,
        dispatchers = dispatchers,
        intentIds = { UUID.randomUUID().toString() }
    )

    /**
     * Adopts [pdfSourcePath] and [thumbnailSourcePath] under fresh refs and calls [writeRow] with
     * their encoded form inside the committing transaction.
     *
     * [writeRow] returns `null` to mean "I decided not to write this row" — a reached limit, a
     * rejected constraint. That rolls the transaction back, journal row included, and the artifacts
     * are taken back. An exception thrown by [writeRow] does the same and then propagates, so a
     * cancelled scope stays cancelled instead of being reported as a business failure.
     */
    suspend fun <T : Any> commit(
        pdfSourcePath: String,
        thumbnailSourcePath: String?,
        writeRow: suspend (pdfRef: String, thumbnailRef: String?) -> T?
    ): DocumentCommitResult<T> {
        val sources = buildList {
            add(CommitArtifactSource.File(ArtifactKind.DOCUMENT_PDF, pdfSourcePath))
            thumbnailSourcePath?.let { add(CommitArtifactSource.File(ArtifactKind.DOCUMENT_THUMBNAIL, it)) }
        }
        return commitSources(sources) { refs ->
            writeRow(ArtifactRefCodec.encode(refs.first()), refs.getOrNull(1)?.let(ArtifactRefCodec::encode))
        }
    }

    /**
     * The half of [commit] a caller needs when the PDF is already ref-shaped before the row exists —
     * a finalized scan session, whose staged PDF was promoted under its own ref by the data layer.
     * Only the thumbnail still has to be adopted, and it is adopted the same way: reserved and
     * journalled first, written into the row inside the committing transaction.
     *
     * A `null` [thumbnailSourcePath] means there is nothing to adopt, so there is nothing to reserve
     * and no journal row to close: [writeRow] still runs in a transaction. A missing thumbnail must never turn a
     * saveable document into a failed one.
     */
    suspend fun <T : Any> commitThumbnail(
        thumbnailSourcePath: String?,
        writeRow: suspend (thumbnailRef: String?) -> T?
    ): DocumentCommitResult<T> {
        if (thumbnailSourcePath == null) {
            val written = withContext(dispatchers.io) {
                store.commitRow(intentIds(), 0) { writeRow(null) }
            }
                ?: return DocumentCommitResult.Failed(DocumentCommitFailure.ROW_NOT_WRITTEN)
            return DocumentCommitResult.Committed(written)
        }
        val sources = listOf(CommitArtifactSource.File(ArtifactKind.DOCUMENT_THUMBNAIL, thumbnailSourcePath))
        return commitSources(sources) { refs -> writeRow(ArtifactRefCodec.encode(refs.first())) }
    }

    /**
     * Adopts the artifacts of many documents under **one** intent and calls [writeRows] with their
     * encoded refs, grouped back per entry, inside the single committing transaction.
     *
     * This is what a `.bdbak` restore needs and what [commit] cannot express: the archive's whole
     * workspace — folders, documents, reminders — is written all-or-nothing, so the refs those rows
     * own have to be reserved, copied and closed all-or-nothing with them. Splitting the restore
     * into N independent intents would buy nothing and would leave recovery reasoning about a
     * partially restored workspace that the transaction makes impossible.
     *
     * Ordering, rollback and source ownership are [commitSources]', unchanged: a failing exit
     * retires every ref this call reserved and every copy it made, and never touches the sources it
     * was handed. An empty [entries] list reserves nothing and runs [writeRows] on its own — an
     * archive without documents may still carry folders worth restoring.
     */
    suspend fun <T : Any> commitBatch(
        entries: List<BatchArtifactSources>,
        writeRows: suspend (refs: List<CommittedArtifactRefs>) -> T?
    ): DocumentCommitResult<T> {
        if (entries.isEmpty()) {
            val written = withContext(dispatchers.io) { writeRows(emptyList()) }
                ?: return DocumentCommitResult.Failed(DocumentCommitFailure.ROW_NOT_WRITTEN)
            return DocumentCommitResult.Committed(written)
        }
        val sources = entries.flatMap { entry ->
            buildList {
                add(CommitArtifactSource.File(ArtifactKind.DOCUMENT_PDF, entry.pdfSourcePath))
                entry.thumbnailSourcePath?.let { add(CommitArtifactSource.File(ArtifactKind.DOCUMENT_THUMBNAIL, it)) }
            }
        }
        return commitSources(sources) { refs ->
            writeRows(refs.map(ArtifactRefCodec::encode).groupPerEntry(entries))
        }
    }

    /**
     * Walks the flat ref list back into one pair per entry. It consumes the refs in the same order
     * [commitBatch] flattened the sources, so an entry without a thumbnail source consumes one ref
     * and the next entry still starts on its own PDF.
     */
    private fun List<String>.groupPerEntry(
        entries: List<BatchArtifactSources>
    ): List<CommittedArtifactRefs> {
        var index = 0
        return entries.map { entry ->
            val pdfRef = this[index++]
            val thumbnailRef = entry.thumbnailSourcePath?.let { this[index++] }
            CommittedArtifactRefs(pdfRef = pdfRef, thumbnailRef = thumbnailRef)
        }
    }

    /**
     * The general form behind [commit]: adopts [sources] in order and hands [writeRow] their typed
     * refs in that same order. File sources are copied under their storage key and deleted after
     * the commit; [CommitArtifactSource.EncryptedBytes] are produced after every ref is reserved,
     * so a payload may name the artifacts it is committed with.
     *
     * An empty [sources] list reserves nothing and runs [writeRow] in the committing transaction.
     */
    suspend fun <T : Any> commitArtifacts(
        sources: List<CommitArtifactSource>,
        writeRow: suspend (refs: List<ArtifactRef>) -> T?
    ): DocumentCommitResult<T> {
        if (sources.isEmpty()) {
            val written = withContext(dispatchers.io) {
                store.commitRow(intentIds(), 0) { writeRow(emptyList()) }
            }
                ?: return DocumentCommitResult.Failed(DocumentCommitFailure.ROW_NOT_WRITTEN)
            return DocumentCommitResult.Committed(written)
        }
        return commitSources(sources, writeRow)
    }

    private suspend fun <T : Any> commitSources(
        sources: List<CommitArtifactSource>,
        writeRow: suspend (refs: List<ArtifactRef>) -> T?
    ): DocumentCommitResult<T> = withContext(dispatchers.io) {
        val intentId = intentIds()
        val kinds = sources.map { it.kind }

        val reserved = try {
            store.reserve(intentId, kinds)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            // Nothing was minted that the transaction did not roll back, so there is nothing to take
            // back and no journal row left behind.
            return@withContext DocumentCommitResult.Failed(DocumentCommitFailure.RESERVATION_FAILED)
        }
        if (reserved.map { it.ref.kind } != kinds) {
            rollback(intentId, reserved)
            return@withContext DocumentCommitResult.Failed(DocumentCommitFailure.RESERVATION_FAILED)
        }

        val refs = reserved.map { it.ref }
        val written = try {
            reserved.indices.all { index -> writeUnderStorageKey(sources[index], reserved[index], refs) }
        } catch (cancellation: CancellationException) {
            rollback(intentId, reserved)
            throw cancellation
        } catch (_: Exception) {
            false
        }
        if (!written) {
            rollback(intentId, reserved)
            return@withContext DocumentCommitResult.Failed(DocumentCommitFailure.COPY_FAILED)
        }

        val row = try {
            // Room returns from a committed transaction through `withContext`, which reports a
            // cancellation that arrived meanwhile as an exception. Taking the artifacts back then
            // would delete what the written row owns, so the commit step finishes once started.
            withContext(NonCancellable) { store.commitRow(intentId, reserved.size) { writeRow(refs) } }
        } catch (cancellation: CancellationException) {
            rollback(intentId, reserved)
            throw cancellation
        } catch (failure: Exception) {
            rollback(intentId, reserved)
            throw failure
        }

        if (row == null) {
            rollback(intentId, reserved)
            return@withContext DocumentCommitResult.Failed(DocumentCommitFailure.ROW_NOT_WRITTEN)
        }

        deleteCommittedSources(sources.filterIsInstance<CommitArtifactSource.File>().map { it.path })
        DocumentCommitResult.Committed(row)
    }

    private fun writeUnderStorageKey(
        source: CommitArtifactSource,
        artifact: ReservedArtifact,
        refs: List<ArtifactRef>
    ): Boolean = when (source) {
        is CommitArtifactSource.File -> copyUnderStorageKey(source.path, artifact)
        is CommitArtifactSource.EncryptedBytes -> source.write(artifact.storageKey, refs)
    }

    private fun copyUnderStorageKey(sourcePath: String, artifact: ReservedArtifact): Boolean =
        when (
            documentStore.copyArtifactToStorageKey(
                sourcePath = sourcePath,
                storageKey = artifact.storageKey,
                kind = artifact.ref.kind
            )
        ) {
            SecureArtifactCopyResult.Created, SecureArtifactCopyResult.AlreadyPresent -> true
            SecureArtifactCopyResult.SourceMissing, SecureArtifactCopyResult.Failed -> false
        }

    /**
     * Takes back only what this commit created. It runs [NonCancellable] because it is cleanup for a
     * failure the caller is already carrying, and it swallows its own failures on purpose: the
     * journal row outlives them, so the background recovery pass finishes whatever this could not.
     * Rethrowing here would replace the exception the caller needs to see with a secondary one.
     */
    private suspend fun rollback(intentId: String, reserved: List<ReservedArtifact>) {
        withContext(NonCancellable) {
            reserved.forEach { artifact ->
                try {
                    recovery.retireReserved(artifact.asOpenIntent(intentId))
                } catch (_: Throwable) {
                    // Deliberate: the journal row is the durable signal that survives this.
                }
            }
        }
    }

    /**
     * The row owns encrypted copies now, so the plaintext originals are duplicates. Failing to
     * delete one leaves a stale file, which is strictly better than reporting a document that exists
     * as failed — the same trade the materialiser makes at the same step.
     */
    private fun deleteCommittedSources(paths: List<String>) {
        paths.forEach { path ->
            try {
                documentStore.deleteArtifact(path)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                // Best effort by contract.
            }
        }
    }

    private fun ReservedArtifact.asOpenIntent(intentId: String): OpenCommitIntent = OpenCommitIntent(
        intentId = intentId,
        artifactId = ref.id.value,
        kind = ref.kind.token,
        storageKey = storageKey,
        createdAt = createdAt
    )
}

/** One artifact a commit adopts. */
sealed interface CommitArtifactSource {
    val kind: ArtifactKind

    /** A file the caller produced and still owns until the commit succeeds. */
    class File(override val kind: ArtifactKind, val path: String) : CommitArtifactSource {
        override fun toString(): String = "CommitArtifactSource.File(redacted)"
    }

    /**
     * Bytes written by [write] under the reserved storage key, given every ref of the commit in
     * source order. `false` takes the whole commit back. Nothing is left for the caller to delete.
     */
    class EncryptedBytes(
        override val kind: ArtifactKind,
        val write: (storageKey: String, refs: List<ArtifactRef>) -> Boolean
    ) : CommitArtifactSource {
        override fun toString(): String = "CommitArtifactSource.EncryptedBytes(redacted)"
    }
}

/**
 * The two transactions a ref-first commit needs, behind one boundary so the ordering and rollback
 * policy above stays testable without Room.
 */
interface ArtifactCommitStore {

    /**
     * One transaction: mint a `REGISTERED` registry row per kind and journal it. Either both writes
     * land for every kind, or none do.
     */
    suspend fun reserve(intentId: String, kinds: List<ArtifactKind>): List<ReservedArtifact>

    /**
     * One transaction: run [writeRow] and close the [artifacts] journal rows of [intentId]. A `null`
     * from [writeRow] rolls the whole transaction back and is reported as `null` here; a thrown
     * exception rolls it back and propagates.
     */
    suspend fun <T : Any> commitRow(
        intentId: String,
        artifacts: Int,
        writeRow: suspend () -> T?
    ): T?
}

/**
 * The artifacts one document contributes to a batch commit. Both paths are sources the caller
 * produced and still owns until the commit succeeds.
 */
class BatchArtifactSources(
    val pdfSourcePath: String,
    val thumbnailSourcePath: String?
) {
    override fun toString(): String = "BatchArtifactSources(redacted)"
}

/** The encoded refs one document owns after a batch commit, in the order it was handed in. */
class CommittedArtifactRefs(
    val pdfRef: String,
    val thumbnailRef: String?
) {
    override fun toString(): String = "CommittedArtifactRefs(redacted)"
}

/** A minted, journalled ref whose bytes do not exist yet. The storage key is opaque, never a path. */
class ReservedArtifact(
    val ref: ArtifactRef,
    val storageKey: String,
    val createdAt: Long
) {
    override fun toString(): String = "ReservedArtifact(redacted)"
}

sealed interface DocumentCommitResult<out T> {
    data class Committed<T>(val value: T) : DocumentCommitResult<T>
    data class Failed(val reason: DocumentCommitFailure) : DocumentCommitResult<Nothing>
}

enum class DocumentCommitFailure {
    /** The refs could not be minted and journalled. Nothing was created. */
    RESERVATION_FAILED,

    /** A source could not be copied under its storage key. */
    COPY_FAILED,

    /** `writeRow` declined the row - a reached limit, a rejected constraint. */
    ROW_NOT_WRITTEN
}
