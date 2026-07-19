package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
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
    val isFavorite: Boolean = false,
    val isPending: Boolean = false,
    val pendingSessionId: String? = null,
    val nameSource: DocumentNameSource = DocumentNameSource.USER
)
