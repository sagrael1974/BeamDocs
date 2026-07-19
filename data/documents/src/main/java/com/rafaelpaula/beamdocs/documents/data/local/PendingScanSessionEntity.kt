package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus

@Entity(
    tableName = "pending_scan_sessions",
    indices = [
        Index("status"),
        Index("documentId"),
        Index("activeLeaseUntil")
    ]
)
data class PendingScanSessionEntity(
    @PrimaryKey val sessionId: String,
    val sourceType: PendingScanSessionSourceType,
    val stagedPdfRef: String,
    val displayName: String,
    val pageCount: Int,
    val fileSizeBytes: Long? = null,
    val requiresSignature: Boolean,
    val status: PendingScanSessionStatus,
    val documentId: Long? = null,
    val thumbnailRef: String? = null,
    val errorCode: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val lastOpenedAt: Long? = null,
    val activeLeaseUntil: Long? = null
)
