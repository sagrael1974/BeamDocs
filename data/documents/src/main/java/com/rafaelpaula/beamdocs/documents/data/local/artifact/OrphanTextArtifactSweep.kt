package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.core.file.OrphanTextArtifactStore
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import java.time.Clock
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Removes the OCR text files of documents that no longer exist.
 *
 * The five OCR columns are journalled nowhere, so a process death between the deleting
 * transaction and the tail that removes them leaves their files with nothing naming them --
 * the row is gone and the CASCADE took the OCR row with it. The file name is what survives:
 * every text artifact is `document_<id>_<kind>.bdtxt`, so the owner can be read back and
 * checked against the database (D1 F4: this is a runtime job, not legacy cleanup).
 *
 * The directory is listed first and the database asked second, so an artifact written for a row
 * created in between is simply not on the list. The grace window holds back anything young
 * enough to belong to a write still in flight.
 *
 * **A missing ref is not evidence.** A living document may hold its OCR text inline or in a
 * file no column currently points at. Only the absence of the document row counts here.
 *
 * Two results, kept apart on purpose: a reader inside [ArtifactReaderGate] skips the pass and asks
 * to come back, because the file may be one it picked before the deletion committed; a failure
 * of the sweep itself is housekeeping and never the reason the worker comes back.
 */
@Singleton
class OrphanTextArtifactSweep internal constructor(
    private val store: OrphanTextArtifactStore,
    private val existingDocumentIds: suspend (Set<Long>) -> Set<Long>,
    private val dispatchers: CoroutineDispatchers,
    private val clock: () -> Long,
    private val graceWindowMillis: Long,
    private val readers: ArtifactReaderGate
) {

    @Inject
    constructor(
        store: OrphanTextArtifactStore,
        documentsDao: DocumentsDao,
        dispatchers: CoroutineDispatchers,
        readers: ArtifactReaderGate,
        clock: Clock
    ) : this(
        store = store,
        existingDocumentIds = { candidates ->
            if (candidates.isEmpty()) emptySet() else documentsDao.existingIds(candidates.toList()).toSet()
        },
        dispatchers = dispatchers,
        clock = clock::millis,
        graceWindowMillis = DEFAULT_GRACE_WINDOW_MILLIS,
        readers = readers
    )

    suspend fun run(limit: Int = DEFAULT_BATCH_SIZE): OrphanTextArtifactSweepResult =
        withContext(dispatchers.io) {
            require(limit > 0) { "Sweep batch size must be positive." }
            if (!readers.isIdle) return@withContext OrphanTextArtifactSweepResult.READER_BUSY
            OrphanTextArtifactSweepResult(removed = sweep(limit), readerBusy = false)
        }

    private suspend fun sweep(limit: Int): Int = suspendRunCatching {
        val candidates = store.candidates(
            writtenBefore = clock() - graceWindowMillis,
            limit = limit
        )
        if (candidates.isEmpty()) return@suspendRunCatching 0
        val living = existingDocumentIds(candidates.map { it.documentId }.toSet())
        candidates.count { candidate ->
            candidate.documentId !in living && store.delete(candidate)
        }
    }.getOrDefault(0)

    companion object {
        const val DEFAULT_BATCH_SIZE = 24

        /** Anything younger may belong to a write still in flight; matches the commit journal. */
        val DEFAULT_GRACE_WINDOW_MILLIS: Long = TimeUnit.MINUTES.toMillis(5)
    }
}

/** Counts only: a text artifact's name carries a document id, so no file is ever listed here. */
data class OrphanTextArtifactSweepResult(
    val removed: Int,
    /** A reader was inside the gate, so nothing was looked at. */
    val readerBusy: Boolean
) {
    /** Only a skipped pass comes back; a failed one is housekeeping. */
    val needsRetry: Boolean get() = readerBusy

    companion object {
        val READER_BUSY = OrphanTextArtifactSweepResult(removed = 0, readerBusy = true)
    }
}
