package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Dao
import androidx.room.Query

@Dao
interface ArtifactEscrowDao {
    @Query("SELECT locator FROM pending_artifact_locators WHERE artifactId = :artifactId")
    suspend fun pendingLocator(artifactId: String): String?

    @Query("DELETE FROM pending_artifact_locators WHERE artifactId = :artifactId AND locator = :locator")
    suspend fun deletePendingLocatorIfUnchanged(artifactId: String, locator: String): Int

    /**
     * Unconditional counterpart, for the one caller that no longer has a value to compare against:
     * legacy deletion recovery has already removed the file this escrow pointed at, so keeping the
     * row would only offer a locator to something that can never materialize it.
     */
    @Query("DELETE FROM pending_artifact_locators WHERE artifactId = :artifactId")
    suspend fun deletePendingLocator(artifactId: String): Int

    @Query("SELECT * FROM pending_smart_summary_cleanup ORDER BY documentId ASC LIMIT :limit")
    suspend fun pendingSmartSummaryCleanup(limit: Int): List<PendingSmartSummaryCleanupEntity>

    @Query("DELETE FROM pending_smart_summary_cleanup WHERE documentId = :documentId AND locator = :locator")
    suspend fun deleteSmartSummaryCleanupIfUnchanged(documentId: Long, locator: String): Int
}
