package com.rafaelpaula.beamdocs.documents.data.artifact

import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The documents whose OCR result this process is still writing (SEC2j).
 *
 * `DocumentOcrStateImpl` registers a document before it writes the first OCR text file and
 * unregisters it only after the files are settled, on success, failure and cancellation alike.
 * `OrphanTextArtifactSweep` takes a snapshot after it lists the directory and skips every document
 * in it, whatever its files' age: a write slower than the grace window may still commit a row that
 * names a file the sweep has just listed. A write that registers after the snapshot cannot own a
 * listed file, because it registers before its first file exists.
 *
 * In memory on purpose, like [LiveCommitIntents]: BeamDocs runs in one process and the sweep runs
 * in it, so a process death empties the registry together with every write it tracked, and their
 * files become the sweep's.
 *
 * The writer and the sweep must share one instance; neither has a default for it.
 */
@Singleton
class LiveOcrResultWrites @Inject constructor() {
    // A count, not a set: two OCR runs for one document may overlap.
    private val live = ConcurrentHashMap<Long, Int>()
    private val lock = Any()

    /** Waits for a sweep deletion running under [unlessLive], so no file is created during one. */
    fun register(documentId: Long) {
        synchronized(lock) { live.merge(documentId, 1, Int::plus) }
    }

    fun unregister(documentId: Long) {
        live.computeIfPresent(documentId) { _, count -> if (count > 1) count - 1 else null }
    }

    fun isLive(documentId: Long): Boolean = live.containsKey(documentId)

    /**
     * Runs [block] unless [documentId] is live, holding off any registration until it returns; null
     * when the document is live. The sweep deletes under it: a write that registers afterwards writes
     * its files after the deletion, and one that registered before is seen as live.
     */
    fun <T> unlessLive(documentId: Long, block: () -> T): T? = synchronized(lock) {
        if (live.containsKey(documentId)) null else block()
    }

    /** The documents live at this moment. A later registration is not in it. */
    fun snapshot(): Set<Long> = live.keys.toSet()
}
