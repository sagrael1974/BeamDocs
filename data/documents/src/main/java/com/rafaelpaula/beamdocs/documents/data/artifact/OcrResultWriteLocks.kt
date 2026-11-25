package com.rafaelpaula.beamdocs.documents.data.artifact

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * One OCR result write per document at a time (SEC2k); since SEC2l a status write for the document
 * takes the same lock. The lock is not reentrant: nothing that holds it may call another writer
 * that takes it.
 *
 * `DocumentOcrStateImpl` holds a document's lock from reading the row's earlier result until its
 * files are settled. Two overlapping writes for one document otherwise race on the text file names:
 * `SecureTextArtifactFiles` takes the first free name, so a write could save into the path an
 * earlier write had just freed and then delete it as "the earlier result", or settle away a file a
 * newer committed row names. Writes for different documents never wait for each other.
 *
 * An entry lives only while a writer holds or waits on it: each user counts itself in before it
 * waits and out after it releases, and the last one out removes the entry, so the map does not grow
 * with the library. A cancellation while waiting acquires nothing and counts the waiter out.
 */
internal class OcrResultWriteLocks {
    private class Entry {
        val mutex = Mutex()
        var users = 0
    }

    private val entries = HashMap<Long, Entry>()

    suspend fun <T> withLock(documentId: Long, block: suspend () -> T): T {
        val entry = synchronized(entries) {
            entries.getOrPut(documentId, ::Entry).also { it.users++ }
        }
        try {
            return entry.mutex.withLock { block() }
        } finally {
            synchronized(entries) {
                if (--entry.users == 0) entries.remove(documentId)
            }
        }
    }

    /** The documents with a writer holding or waiting on their lock; for tests. */
    fun entryCount(): Int = synchronized(entries) { entries.size }
}
