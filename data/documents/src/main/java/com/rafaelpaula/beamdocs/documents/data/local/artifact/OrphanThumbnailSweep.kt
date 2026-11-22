package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.core.file.OrphanThumbnailCandidate
import com.rafaelpaula.beamdocs.core.file.OrphanThumbnailStore
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.core.privacy.SafeErrorCode
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
import kotlinx.coroutines.withContext
import java.time.Clock
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Removes key-addressed thumbnails that earlier builds left behind (SEC2b).
 *
 * Before SEC2a a finalized scan session kept naming its document's thumbnail, so deleting the
 * document closed the journal as `OWNED` and left the file with a `DELETED` registry row and
 * nothing naming it. Those files are what this sweep is for. It deletes one only when every piece
 * of evidence agrees:
 * - the file is `dthumb-<id>.bdthumb`, older than the grace window ([OrphanThumbnailStore]);
 * - a registry row exists for that id, of the thumbnail kind, persisting exactly that storage key,
 *   in `DELETED`. A thumbnail never expires (`ArtifactRecord`), so `EXPIRED` is corrupt and kept;
 * - no owner column names the ref, asked in its codec form through the one owner check
 *   ([isReferencedByOwner]);
 * - no journal row holds the artifact open under any intent: that is recovery's decision;
 * - no reader is inside [ArtifactReaderGate].
 *
 * Everything else stays and is only counted, by reason. **The registry row is the evidence**: a
 * file without one is unknown, not orphaned, which is why retired rows must not be pruned before
 * this sweep has run on a device.
 *
 * The batch limit bounds deletion attempts, not the listing: a library with more live thumbnails
 * than one batch must still reach its orphans. The price is that every pass stats each thumbnail
 * file and asks the registry about every key-shaped one, in chunks; the cost grows with the library.
 *
 * As with [OrphanTextArtifactSweep], a busy gate asks to come back and a failure of the sweep itself
 * is housekeeping, never the reason the worker comes back.
 */
@Singleton
class OrphanThumbnailSweep internal constructor(
    private val store: OrphanThumbnailStore,
    private val evidence: OrphanThumbnailEvidence,
    private val dispatchers: CoroutineDispatchers,
    private val clock: () -> Long,
    private val graceWindowMillis: Long,
    private val readers: ArtifactReaderGate,
    private val privacyLogger: PrivacyLogger
) {

    @Inject
    constructor(
        store: OrphanThumbnailStore,
        evidence: RoomOrphanThumbnailEvidence,
        dispatchers: CoroutineDispatchers,
        readers: ArtifactReaderGate,
        clock: Clock,
        privacyLogger: PrivacyLogger
    ) : this(
        store = store,
        evidence = evidence,
        dispatchers = dispatchers,
        clock = clock::millis,
        graceWindowMillis = OrphanTextArtifactSweep.DEFAULT_GRACE_WINDOW_MILLIS,
        readers = readers,
        privacyLogger = privacyLogger
    )

    suspend fun run(limit: Int = DEFAULT_BATCH_SIZE): OrphanThumbnailSweepResult =
        withContext(dispatchers.io) {
            require(limit > 0) { "Sweep batch size must be positive." }
            if (!readers.isIdle) return@withContext OrphanThumbnailSweepResult.READER_BUSY
            val tally = Tally()
            suspendRunCatching { sweep(limit, tally) }
                .onFailure { privacyLogger.warn(SafeErrorCode.of("orphan_thumbnail_sweep_failed")) }
            tally.toResult()
        }

    private suspend fun sweep(limit: Int, tally: Tally) {
        val listing = store.list(writtenBefore = clock() - graceWindowMillis)
        tally.keep(OrphanThumbnailKeptReason.YOUNG, listing.young)
        tally.keep(OrphanThumbnailKeptReason.NOT_KEY_SHAPED, listing.notKeyShaped)
        tally.keep(OrphanThumbnailKeptReason.TEMPORARY, listing.temporary)
        if (listing.candidates.isEmpty()) return
        val rows = listing.candidates
            .map { it.artifactId.value }
            .chunked(REGISTRY_QUERY_CHUNK)
            .flatMap { ids -> evidence.registryRows(ids) }
            .associateBy { it.artifactId }
        for (candidate in listing.candidates) {
            val reason = keepReason(candidate, rows[candidate.artifactId.value], tally.attempts >= limit)
            if (reason != null) {
                tally.keep(reason)
                continue
            }
            // A reader that entered after the pass began may hold a row read before a deletion.
            if (!readers.isIdle) {
                tally.readerBusy = true
                return
            }
            tally.attempts++
            if (store.delete(candidate)) tally.removed++ else tally.keep(OrphanThumbnailKeptReason.DELETE_FAILED)
        }
    }

    /** Why [candidate] stays, or `null` when every piece of evidence says it is an orphan. */
    private suspend fun keepReason(
        candidate: OrphanThumbnailCandidate,
        row: ArtifactRegistryEntity?,
        batchFull: Boolean
    ): OrphanThumbnailKeptReason? {
        if (row == null) return OrphanThumbnailKeptReason.NO_REGISTRY_ROW
        if (row.kind != ArtifactKind.DOCUMENT_THUMBNAIL.token) return OrphanThumbnailKeptReason.OTHER_KIND
        if (row.storageKey != candidate.storageKey ||
            ArtifactStorageKeys.of(ArtifactKind.DOCUMENT_THUMBNAIL, candidate.artifactId) != candidate.storageKey
        ) {
            return OrphanThumbnailKeptReason.STORAGE_KEY_MISMATCH
        }
        when (row.state) {
            ArtifactState.DELETED.name -> Unit
            ArtifactState.EXPIRED.name -> return OrphanThumbnailKeptReason.CORRUPT_STATE
            in LIVE_STATES -> return OrphanThumbnailKeptReason.LIVE_STATE
            else -> return OrphanThumbnailKeptReason.CORRUPT_STATE
        }
        val encodedRef = ArtifactRefCodec.encode(DocumentThumbnailRef(candidate.artifactId))
        if (evidence.isOwned(encodedRef)) return OrphanThumbnailKeptReason.OWNED
        if (evidence.hasOpenJournalRow(candidate.artifactId.value)) return OrphanThumbnailKeptReason.OPEN_JOURNAL
        if (batchFull) return OrphanThumbnailKeptReason.BATCH_FULL
        return null
    }

    private class Tally {
        var removed = 0

        /** Deletions tried, failed ones included: the batch limit bounds the work, not the successes. */
        var attempts = 0
        var readerBusy = false
        val kept = mutableMapOf<OrphanThumbnailKeptReason, Int>()

        fun keep(reason: OrphanThumbnailKeptReason, count: Int = 1) {
            if (count > 0) kept[reason] = (kept[reason] ?: 0) + count
        }

        fun toResult() = OrphanThumbnailSweepResult(removed = removed, kept = kept.toMap(), readerBusy = readerBusy)
    }

    companion object {
        const val DEFAULT_BATCH_SIZE = 24

        /** Well under SQLite's bound-variable limit of 999 on the oldest supported version. */
        private const val REGISTRY_QUERY_CHUNK = 500

        private val LIVE_STATES = setOf(
            ArtifactState.MIGRATION_PENDING.name,
            ArtifactState.REGISTERED.name,
            ArtifactState.AVAILABLE.name,
            ArtifactState.MISSING.name
        )
    }
}

/** Why a thumbnail file stayed on disk. The names are worker output keys; never add a name or id. */
enum class OrphanThumbnailKeptReason {
    YOUNG,
    NOT_KEY_SHAPED,
    TEMPORARY,
    NO_REGISTRY_ROW,
    OTHER_KIND,
    STORAGE_KEY_MISMATCH,
    LIVE_STATE,
    CORRUPT_STATE,
    OWNED,
    OPEN_JOURNAL,
    BATCH_FULL,
    DELETE_FAILED
}

/** Counts only: a thumbnail's key carries an artifact id, so no file is ever listed here. */
data class OrphanThumbnailSweepResult(
    val removed: Int,
    val kept: Map<OrphanThumbnailKeptReason, Int>,
    /** A reader was inside the gate, so the pass stopped before deleting anything more. */
    val readerBusy: Boolean
) {
    /** Only a skipped pass comes back; a failed one is housekeeping. */
    val needsRetry: Boolean get() = readerBusy

    fun keptFor(reason: OrphanThumbnailKeptReason): Int = kept[reason] ?: 0

    companion object {
        val READER_BUSY = OrphanThumbnailSweepResult(removed = 0, kept = emptyMap(), readerBusy = true)
        val NOTHING = OrphanThumbnailSweepResult(removed = 0, kept = emptyMap(), readerBusy = false)
    }
}

/** What the sweep asks the database. Split out so the decision is testable on the JVM. */
interface OrphanThumbnailEvidence {
    suspend fun registryRows(artifactIds: List<String>): List<ArtifactRegistryEntity>

    /** [encodedRef] is the `ArtifactRefCodec` form; a storage key never matches an owner column. */
    suspend fun isOwned(encodedRef: String): Boolean

    suspend fun hasOpenJournalRow(artifactId: String): Boolean
}

@Singleton
class RoomOrphanThumbnailEvidence @Inject constructor(
    private val registryDao: ArtifactRegistryDao,
    private val journalDao: ArtifactCommitJournalDao,
    private val ownerReferences: ArtifactOwnerReferenceDao
) : OrphanThumbnailEvidence {

    override suspend fun registryRows(artifactIds: List<String>): List<ArtifactRegistryEntity> =
        registryDao.getByIds(artifactIds)

    override suspend fun isOwned(encodedRef: String): Boolean = ownerReferences.isReferencedByOwner(encodedRef)

    override suspend fun hasOpenJournalRow(artifactId: String): Boolean = journalDao.hasOpenRow(artifactId)
}
