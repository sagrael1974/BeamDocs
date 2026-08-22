package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "document_ocr_artifacts",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("documentId"),
        Index("status"),
        Index("layoutHash")
    ]
)
data class DocumentOcrArtifactEntity(
    @PrimaryKey val documentId: Long,
    val status: String,
    val errorCode: String? = null,
    val needsReprocess: Boolean = false,
    val lastProcessedAt: Long? = null,
    val sourceKind: String? = null,
    val engine: String? = null,
    val engineVersion: String? = null,
    val artifactVersion: Int,
    val layoutVersion: Int,
    val readingOrderVersion: Int,
    val derivedTextVersion: Int,
    val layoutHash: String? = null,
    val extractedTextHash: String? = null,
    val qualitySummaryJson: String? = null,
    val layoutJson: String? = null,
    val extractedTextSnapshot: String? = null,
    val createdAt: Long,
    val updatedAt: Long
)

object DocumentOcrArtifactStatus {
    const val PENDING = "PENDING"
    const val PROCESSING = "PROCESSING"
    const val READY = "READY"
    const val FAILED = "FAILED"
    const val STALE = "STALE"
}
