package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentTypeSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus

@Entity(
    tableName = "documents",
    indices = [
        Index(value = ["pendingSessionId"], unique = true)
    ]
)
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val fileUri: String,
    val thumbnailUri: String?,
    val createdAt: Long,
    val pageCount: Int,
    val fileSizeBytes: Long? = null,
    val extractedText: String? = null,
    val ocrStatus: OcrStatus = OcrStatus.NONE,
    val folderId: Long? = null,
    val category: String? = null,
    val suggestedName: String? = null,
    val requiresSignature: Boolean = false,
    val signatureSourceDocumentId: Long? = null,
    val sourceType: String = "scan",
    val analysisType: String? = null,
    val analysisIssuer: String? = null,
    val analysisDate: String? = null,
    val analysisConfidence: Float? = null,
    val analysisSignalFingerprint: String? = null,
    val namingFinalPrivacyBand: String? = null,
    val namingSuppressedFieldCount: Int = 0,
    /**
     * Which source the stored [suggestedName] came from (`SuggestedNameBasis.name`), written only
     * by the OCR result write. Null for rows written before it existed, so they never qualify as a
     * stand-alone title suggestion.
     */
    val suggestedNameBasis: String? = null,
    val isFavorite: Boolean = false,
    val isPending: Boolean = false,
    val pendingSessionId: String? = null,
    val nameSource: DocumentNameSource = DocumentNameSource.USER,
    /** Who chose [analysisType] and [category]; see [DocumentTypeSource]. */
    @ColumnInfo(defaultValue = "'AUTO'")
    val typeSource: DocumentTypeSource = DocumentTypeSource.AUTO,
    /** Monotonic even when all elements are removed and current returns to source. */
    val revisionNumber: Long = 0,
    /** Null means the immutable [fileUri] is current; never an error fallback. */
    val currentPdfRef: String? = null,
    val editingPayloadRef: String? = null,
    val signatureSnapshotRef: String? = null,
    /**
     * Reserved and currently never written: a revision save regenerates [thumbnailUri] from the
     * source on reset instead of moving thumbnails between columns. Readers still validate it.
     */
    val sourceThumbnailRef: String? = null
)
