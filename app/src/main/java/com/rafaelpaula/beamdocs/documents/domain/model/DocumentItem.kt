package com.rafaelpaula.beamdocs.documents.domain.model

/**
 * Domain model for a scanned document.
 * Decoupled from the Room entity.
 */
data class DocumentItem(
    val id: Long,
    val fileName: String,
    val fileUri: String,
    val thumbnailUri: String?,
    val createdAt: Long,
    val pageCount: Int,
    val extractedText: String? = null,
    val ocrStatus: OcrStatus = OcrStatus.NONE,
    val folderId: Long? = null,
    val category: String? = null,
    val suggestedName: String? = null
)
