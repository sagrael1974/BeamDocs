package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "document_ocr_derived_caches",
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
        Index("sourceLayoutHash")
    ]
)
data class DocumentOcrDerivedCacheEntity(
    @PrimaryKey val documentId: Long,
    val sourceLayoutHash: String,
    val entityExtractorVersion: Int,
    val segmenterVersion: Int,
    val intelligenceVersion: Int,
    val entitiesJson: String?,
    val segmentsJson: String?,
    val smartSummaryJson: String?,
    val createdAt: Long,
    val updatedAt: Long
)
