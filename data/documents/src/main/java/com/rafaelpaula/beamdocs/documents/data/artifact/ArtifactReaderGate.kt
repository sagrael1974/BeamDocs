package com.rafaelpaula.beamdocs.documents.data.artifact

import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps retired files on disk while someone may still be about to read them.
 *
 * A reader picks its refs from the row and opens the files later: `DocumentPdfSelector` between
 * the row read and the decryption, a backup between its snapshot transaction and the last entry it
 * writes, minutes later. A save or a deletion that commits in between retires those refs, and under
 * WAL it can commit while the reader's own transaction is still open, so a lease taken after reading
 * the row would come too late.
 *
 * So readers enter before they read a row, and file removal waits until none is inside. A reader
 * that enters after a retirement committed reads the new row and never names the retired refs, which
 * is why "nobody inside" is enough and no per-ref bookkeeping is needed. A deferred retirement keeps
 * its durable work — the journal row or legacy intent — and the recovery pass removes the files once
 * the gate is idle. A process death empties the gate along with every reader, so recovery after a
 * restart is never held back by it.
 *
 * Only retirement of committed artifacts waits here. Taking back a commit's own fresh reservation
 * never does: no row ever named those refs.
 */
@Singleton
class ArtifactReaderGate @Inject constructor() {
    private val readers = AtomicInteger()

    val isIdle: Boolean get() = readers.get() == 0

    /** Runs [block] as a reader. Leaving is guaranteed on every exit, cancellation included. */
    suspend fun <T> reading(block: suspend () -> T): T {
        readers.incrementAndGet()
        try {
            return block()
        } finally {
            readers.decrementAndGet()
        }
    }
}
