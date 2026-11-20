package com.rafaelpaula.beamdocs.documents.domain.repository

/** Startup maintenance: selecting expired drafts and removing expired caches. Deletes no document. */
interface DocumentMaintenance {
    /** Ids of drafts (`isPending`) created before [cutoffMillis]. A selection only; deletes nothing. */
    suspend fun getExpiredPendingDraftIds(cutoffMillis: Long): List<Long>
    /** Removes readable caches whose lifetime has ended. Touches no document. */
    suspend fun cleanupExpiredCaches()
}
