package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OpenCommitIntent
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Commits already-produced artifacts under fresh refs, together with the row that owns them.
 *
 * This is the ref-first write path for newly created documents (S0-c). It generalised the two
 * primitives that existed then rather than adding a third: the former staged-PDF promotion (removed
 * in SEC2h-b, finalize now commits the staged copy here) for "mint, copy under the storage key,
 * retire the ref if the copy fails", and the former materializer's commit (removed in D3 group 1)
 * for "registry row and owner column, atomically".
 *
 * The order was the materialiser's, and each step exists because of the crash it survives:
 *
 * 1. **Reserve** — one transaction mints the `REGISTERED` refs *and* journals them, before any byte
 *    is written. Minting first would leave a window in which an interrupted commit has artifacts
 *    nothing can name.
 * 2. **Copy** the bytes under each reserved storage key.
 * 3. **Write the owning row and close the journal in one transaction.** A surviving journal row
 *    therefore means exactly one thing — the row was never written — so
 *    [ArtifactCommitJournalRecovery] never has to guess what a kill interrupted.
 * 4. **Delete the plaintext sources**, best effort: the row already owns encrypted copies, and a
 *    failed delete must never turn a committed document into a lost one. A
 *    [CommitArtifactSource.KeptFile] is copied the same way and never deleted.
 *
 * **What it takes back, and what it never touches.** Every exit that does not commit retires exactly
 * the refs this call reserved and the files it copied under them — through
 * [ArtifactCommitJournalRecovery.retireReserved], so an in-process rollback and a rollback finished
 * by a later background pass do the identical thing. The caller's source files are *not* part of
 * that: they were produced before the commit and stay the caller's to discard, which is what keeps a
 * source document safe on every failing branch.
 *
 * **Live while it runs (SEC2h-b0).** Every commit that reserves registers its intent in
 * [LiveCommitIntents] before [ArtifactCommitStore.reserve] and unregisters it only after its commit
 * or its rollback has finished, on every exit. The recovery pass never claims a live intent, so a
 * copy slower than the grace window cannot publish a file under a ref recovery already took back.
 * The rollback itself calls [ArtifactCommitJournalRecovery.retireReserved] directly and is never
 * held back by its own registration. [commitRowOnly] reserves nothing and registers nothing.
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
    private val liveIntents: LiveCommitIntents,
    private val intentIds: () -> String
) {

    @Inject
    constructor(
        store: ArtifactCommitStore,
        recovery: ArtifactCommitJournalRecovery,
        documentStore: SecureDocumentStore,
        dispatchers: CoroutineDispatchers,
        liveIntents: LiveCommitIntents
    ) : this(
        store = store,
        recovery = recovery,
        documentStore = documentStore,
        dispatchers = dispatchers,
        liveIntents = liveIntents,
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
     * a document whose thumbnail is replaced. Only the thumbnail still has to be adopted, and it is
     * adopted the same way: reserved and journalled first, written into the row inside the
     * committing transaction.
     *
     * A `null` [thumbnailSourcePath] means there is nothing to adopt, so there is nothing to reserve
     * and no journal row to close: [writeRow] still runs in a transaction. A missing thumbnail must never turn a
     * saveable document into a failed one.
     */
    suspend fun <T : Any> commitThumbnail(
        thumbnailSourcePath: String?,
        writeRow: suspend (thumbnailRef: String?) -> T?
    ): DocumentCommitResult<T> {
        if (thumbnailSourcePath == null) return commitRowOnly { writeRow(null) }
        val sources = listOf(CommitArtifactSource.File(ArtifactKind.DOCUMENT_THUMBNAIL, thumbnailSourcePath))
        return commitSources(sources) { refs -> writeRow(ArtifactRefCodec.encode(refs.first())) }
    }

    /**
     * The general form behind [commit]: adopts [sources] in order and hands [writeRow] their typed
     * refs in that same order. A `.bdbak` restore adopts its whole workspace through one call, so
     * every document of the archive is reserved, copied and closed under one intent. File sources are copied under their storage key and deleted after
     * the commit, [CommitArtifactSource.KeptFile] sources are copied and left where they are; [CommitArtifactSource.EncryptedBytes] are produced after every ref is reserved,
     * so a payload may name the artifacts it is committed with.
     *
     * An empty [sources] list reserves nothing and runs [writeRow] in the committing transaction.
     */
    suspend fun <T : Any> commitArtifacts(
        sources: List<CommitArtifactSource>,
        writeRow: suspend (refs: List<ArtifactRef>) -> T?
    ): DocumentCommitResult<T> {
        if (sources.isEmpty()) return commitRowOnly { writeRow(emptyList()) }
        return commitSources(sources, writeRow)
    }

    /**
     * The commit with nothing to adopt: no reservation, no journal row, only the transaction - run
     * through the same [commitRow] as every other commit (SEC2h-0). Without it, a cancellation could
     * abort the transaction half-way or reach the caller before Room finished committing, and a
     * caller cleaning up after that cancellation would read the database before the row it owns
     * is visible. Here the transaction always runs to its end first, and a cancellation that arrived
     * meanwhile reaches the caller after it, as from [commitSources].
     */
    private suspend fun <T : Any> commitRowOnly(writeRow: suspend () -> T?): DocumentCommitResult<T> =
        withContext(dispatchers.io) {
            val row = commitRow(intentIds(), emptyList(), writeRow)
                ?: return@withContext DocumentCommitResult.Failed(DocumentCommitFailure.ROW_NOT_WRITTEN)
            ensureActive()
            DocumentCommitResult.Committed(row)
        }

    private suspend fun <T : Any> commitSources(
        sources: List<CommitArtifactSource>,
        writeRow: suspend (refs: List<ArtifactRef>) -> T?
    ): DocumentCommitResult<T> = withContext(dispatchers.io) {
        val intentId = intentIds()
        // Before the reservation: a journal row of this intent must never exist unregistered while
        // this call can still copy under it.
        liveIntents.register(intentId)
        try {
            commitRegistered(intentId, sources, writeRow)
        } finally {
            // Synchronous, so a cancellation cannot skip it; it runs after every rollback finished.
            liveIntents.unregister(intentId)
        }
    }

    private suspend fun <T : Any> CoroutineScope.commitRegistered(
        intentId: String,
        sources: List<CommitArtifactSource>,
        writeRow: suspend (refs: List<ArtifactRef>) -> T?
    ): DocumentCommitResult<T> {
        val kinds = sources.map { it.kind }

        val reserved = try {
            store.reserve(intentId, kinds)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            // Nothing was minted that the transaction did not roll back, so there is nothing to take
            // back and no journal row left behind.
            return DocumentCommitResult.Failed(DocumentCommitFailure.RESERVATION_FAILED)
        }
        if (reserved.map { it.ref.kind } != kinds) {
            rollback(intentId, reserved)
            return DocumentCommitResult.Failed(DocumentCommitFailure.RESERVATION_FAILED)
        }

        val refs = reserved.map { it.ref }
        val failedSource = try {
            reserved.indices.firstOrNull { index -> !writesUnderStorageKey(sources[index], reserved[index], refs) }
        } catch (cancellation: CancellationException) {
            rollback(intentId, reserved)
            throw cancellation
        }
        if (failedSource != null) {
            rollback(intentId, reserved)
            return DocumentCommitResult.Failed(DocumentCommitFailure.COPY_FAILED, failedSource)
        }

        val row = commitRow(intentId, reserved) { writeRow(refs) }
            ?: run {
                rollback(intentId, reserved)
                return DocumentCommitResult.Failed(DocumentCommitFailure.ROW_NOT_WRITTEN)
            }

        deleteCommittedSources(sources.filterIsInstance<CommitArtifactSource.File>().map { it.path })
        // A cancellation that arrived during the commit reaches the caller only after the committed
        // document's cleanup.
        ensureActive()
        return DocumentCommitResult.Committed(row)
    }

    /**
     * Runs the committing transaction and returns the row it wrote, or `null` when [writeRow]
     * declined it. A failure is rethrown only when no row was written, after the reserved artifacts
     * have been taken back.
     *
     * Room can commit and still report the caller's cancellation on the way out. Treated as a
     * failure, that cancellation would take back the artifacts the written row owns and leave the
     * plaintext sources behind. `NonCancellable` keeps the transaction itself from seeing the
     * cancellation, but not the hand back: Room's transaction coroutine is a child of this one and
     * can finish after the result is delivered, and `withContext` then resumes a cancelled caller
     * with the exception. So the row is captured inside the block, and the decision rests on whether
     * it exists, never on whether an exception arrived. The caller rethrows the cancellation after
     * the committed document's cleanup.
     */
    private suspend fun <T : Any> commitRow(
        intentId: String,
        reserved: List<ReservedArtifact>,
        writeRow: suspend () -> T?
    ): T? {
        var row: T? = null
        try {
            withContext(NonCancellable) { row = store.commitRow(intentId, reserved.size, writeRow) }
        } catch (failure: Exception) {
            row?.let { committed -> return committed }
            rollback(intentId, reserved)
            throw failure
        }
        return row
    }

    /** `false` for a write that failed or threw; a cancellation still propagates. */
    private fun writesUnderStorageKey(
        source: CommitArtifactSource,
        artifact: ReservedArtifact,
        refs: List<ArtifactRef>
    ): Boolean = try {
        when (source) {
            is CommitArtifactSource.File -> copyUnderStorageKey(source.path, artifact)
            is CommitArtifactSource.KeptFile -> copyUnderStorageKey(source.path, artifact)
            is CommitArtifactSource.EncryptedBytes -> source.write(artifact.storageKey, refs)
        }
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        false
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
                // Deliberate: the journal row is the durable signal that survives a failure here.
                suspendRunCatching { recovery.retireReserved(artifact.asOpenIntent(intentId)) }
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
     * A file copied like [File] that stays its owner's on every exit: never deleted after the
     * commit, never touched by a rollback. A finalized scan commits its staged PDF this way, so the
     * session keeps its scan until the session itself goes (SEC2h-b).
     */
    class KeptFile(override val kind: ArtifactKind, val path: String) : CommitArtifactSource {
        override fun toString(): String = "CommitArtifactSource.KeptFile(redacted)"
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
    /**
     * [failedSourceIndex] names the source, in the order the caller passed them, whose write failed
     * for [DocumentCommitFailure.COPY_FAILED]; it is `null` for every other reason.
     */
    data class Failed(
        val reason: DocumentCommitFailure,
        val failedSourceIndex: Int? = null
    ) : DocumentCommitResult<Nothing>
}

enum class DocumentCommitFailure {
    /** The refs could not be minted and journalled. Nothing was created. */
    RESERVATION_FAILED,

    /** A source could not be copied under its storage key. */
    COPY_FAILED,

    /** `writeRow` declined the row - a reached limit, a rejected constraint. */
    ROW_NOT_WRITTEN
}
