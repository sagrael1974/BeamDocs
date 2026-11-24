package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.core.file.OrphanTextArtifact
import com.rafaelpaula.beamdocs.core.file.OrphanTextArtifactStore
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
import com.rafaelpaula.beamdocs.documents.data.artifact.LiveOcrResultWrites
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import java.time.Clock
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Removes OCR text files nothing will ever name again.
 *
 * Every text artifact is `document_<id>_<kind>.bdtxt`, so the owner can be read back from the
 * name and checked against the database without a journal (D1 F4: a runtime job, not legacy
 * cleanup). Two kinds of file qualify:
 * - **a deleted document's files**, every kind: the five OCR columns are journalled nowhere, so a
 *   process death between the deleting transaction and its tail leaves them behind;
 * - **a living document's OCR result files** (layout, text snapshot, quality summary, suffixed or
 *   not) that none of its three columns resolves to (SEC2j, superseding "a missing ref is never
 *   evidence"): a result written but killed before its commit, or a previous result a failed delete
 *   left after one.
 *
 * The order is what keeps a committing write safe: the directory is listed first, then the
 * [LiveOcrResultWrites] snapshot is taken, then the database is read. A document live in that
 * snapshot is skipped whatever its files' age; a write that registers later cannot own a listed
 * file, because it registers before it writes one; and the columns, read last, already hold any
 * result committed by a write that left the registry before the snapshot. The grace window holds
 * back anything young enough to belong to a write still in flight in any case.
 *
 * The batch limit bounds deletion attempts, not the listing, so files still in use never hide an
 * orphan behind it; the database is asked in chunks.
 *
 * Two results, kept apart on purpose: a reader inside [ArtifactReaderGate] -- at the start or before
 * any deletion -- stops the pass and asks to come back, because the file may be one it picked before
 * a retirement committed; a failure of the sweep itself is housekeeping and never the reason the
 * worker comes back.
 */
@Singleton
class OrphanTextArtifactSweep internal constructor(
    private val store: OrphanTextArtifactStore,
    private val evidence: OrphanTextArtifactEvidence,
    private val liveWrites: LiveOcrResultWrites,
    private val dispatchers: CoroutineDispatchers,
    private val clock: () -> Long,
    private val graceWindowMillis: Long,
    private val readers: ArtifactReaderGate
) {

    @Inject
    constructor(
        store: OrphanTextArtifactStore,
        evidence: RoomOrphanTextArtifactEvidence,
        liveWrites: LiveOcrResultWrites,
        dispatchers: CoroutineDispatchers,
        readers: ArtifactReaderGate,
        clock: Clock
    ) : this(
        store = store,
        evidence = evidence,
        liveWrites = liveWrites,
        dispatchers = dispatchers,
        clock = clock::millis,
        graceWindowMillis = DEFAULT_GRACE_WINDOW_MILLIS,
        readers = readers
    )

    suspend fun run(limit: Int = DEFAULT_BATCH_SIZE): OrphanTextArtifactSweepResult =
        withContext(dispatchers.io) {
            require(limit > 0) { "Sweep batch size must be positive." }
            if (!readers.isIdle) return@withContext OrphanTextArtifactSweepResult.READER_BUSY
            val tally = Tally()
            suspendRunCatching { sweep(limit, tally) }
            OrphanTextArtifactSweepResult(removed = tally.removed, readerBusy = tally.readerBusy)
        }

    private suspend fun sweep(limit: Int, tally: Tally) {
        val candidates = store.candidates(writtenBefore = clock() - graceWindowMillis)
        if (candidates.isEmpty()) return
        val live = liveWrites.snapshot()
        val documentIds = candidates.map { it.documentId }.distinct()
        val existing = documentIds.chunked(QUERY_CHUNK).flatMapTo(HashSet()) { evidence.existingDocumentIds(it) }
        val columns = candidates
            .filter { it.documentId in existing && it.documentId !in live && it.isOcrResult }
            .map { it.documentId }
            .distinct()
            .chunked(QUERY_CHUNK)
            .fold(HashMap<Long, List<String>>()) { values, ids -> values.apply { putAll(evidence.ocrResultValues(ids)) } }
        for (candidate in candidates) {
            if (!isOrphan(candidate, live, existing, columns)) continue
            if (tally.attempts >= limit) return
            // A reader that entered after the pass began may hold a value read before a retirement.
            if (!readers.isIdle) {
                tally.readerBusy = true
                return
            }
            tally.attempts++
            // Decided again at the file: a write registered since the snapshot, or a file written
            // under a freed name since the listing, is not the orphan the evidence was about.
            val removed = liveWrites.unlessLive(candidate.documentId) {
                candidate.isUnchangedSinceListing() && store.delete(candidate)
            }
            if (removed == true) tally.removed++
        }
    }

    private fun isOrphan(
        candidate: OrphanTextArtifact,
        live: Set<Long>,
        existing: Set<Long>,
        columns: Map<Long, List<String>>
    ): Boolean = when {
        candidate.documentId in live -> false
        candidate.documentId !in existing -> true
        !candidate.isOcrResult -> false
        else -> !candidate.isNamedByAny(columns[candidate.documentId].orEmpty())
    }

    private class Tally {
        var removed = 0

        /** Deletions tried, failed ones included: the batch limit bounds the work, not the successes. */
        var attempts = 0
        var readerBusy = false
    }

    companion object {
        const val DEFAULT_BATCH_SIZE = 24

        /** Anything younger may belong to a write still in flight; matches the commit journal. */
        val DEFAULT_GRACE_WINDOW_MILLIS: Long = TimeUnit.MINUTES.toMillis(5)

        /** Well under SQLite's bound-variable limit of 999 on the oldest supported version. */
        private const val QUERY_CHUNK = 500
    }
}

/** Counts only: a text artifact's name carries a document id, so no file is ever listed here. */
data class OrphanTextArtifactSweepResult(
    val removed: Int,
    /** A reader was inside the gate, so the pass stopped before deleting anything more. */
    val readerBusy: Boolean
) {
    /** Only a skipped pass comes back; a failed one is housekeeping. */
    val needsRetry: Boolean get() = readerBusy

    companion object {
        val READER_BUSY = OrphanTextArtifactSweepResult(removed = 0, readerBusy = true)
    }
}

/** What the sweep asks the database. Split out so the decision is testable on the JVM. */
interface OrphanTextArtifactEvidence {
    /** Which of [documentIds] still have a row, pending drafts included. */
    suspend fun existingDocumentIds(documentIds: List<Long>): Set<Long>

    /**
     * The values the three OCR result columns of each of [documentIds] resolve to (through
     * [DocumentArtifactPaths.ocrTextValue]); a document without an OCR row is absent.
     */
    suspend fun ocrResultValues(documentIds: List<Long>): Map<Long, List<String>>
}

@Singleton
class RoomOrphanTextArtifactEvidence @Inject constructor(
    private val documentsDao: DocumentsDao,
    private val ocrArtifactDao: DocumentOcrArtifactDao,
    private val artifactPaths: DocumentArtifactPaths
) : OrphanTextArtifactEvidence {

    override suspend fun existingDocumentIds(documentIds: List<Long>): Set<Long> =
        if (documentIds.isEmpty()) emptySet() else documentsDao.existingIds(documentIds).toSet()

    override suspend fun ocrResultValues(documentIds: List<Long>): Map<Long, List<String>> {
        if (documentIds.isEmpty()) return emptyMap()
        return ocrArtifactDao.getResultColumns(documentIds).associate { row ->
            row.documentId to listOf(row.qualitySummaryJson, row.layoutJson, row.extractedTextSnapshot)
                .mapNotNull { stored -> artifactPaths.ocrTextValue(stored) }
        }
    }
}
