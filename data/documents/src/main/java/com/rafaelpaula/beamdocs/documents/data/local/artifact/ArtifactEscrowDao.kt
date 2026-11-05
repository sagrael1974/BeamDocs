package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Dao
import androidx.room.Query

@Dao
interface ArtifactEscrowDao {
    @Query("SELECT * FROM pending_smart_summary_cleanup ORDER BY documentId ASC LIMIT :limit")
    suspend fun pendingSmartSummaryCleanup(limit: Int): List<PendingSmartSummaryCleanupEntity>

    @Query("DELETE FROM pending_smart_summary_cleanup WHERE documentId = :documentId AND locator = :locator")
    suspend fun deleteSmartSummaryCleanupIfUnchanged(documentId: Long, locator: String): Int
}
