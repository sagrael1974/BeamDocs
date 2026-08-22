package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Durable private journal for deleting a retired derived-cache smart-summary artifact. */
@Entity(tableName = "pending_smart_summary_cleanup")
data class PendingSmartSummaryCleanupEntity(
    @PrimaryKey val documentId: Long,
    val locator: String
) {
    override fun toString(): String = "PendingSmartSummaryCleanupEntity(redacted)"
}
