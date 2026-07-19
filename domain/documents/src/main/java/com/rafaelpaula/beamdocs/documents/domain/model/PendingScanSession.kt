package com.rafaelpaula.beamdocs.documents.domain.model

data class PendingScanSession(
    val sessionId: String,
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

enum class PendingScanSessionSourceType {
    SCAN,
    IMPORT
}

enum class PendingScanSessionStatus {
    CREATING,
    READY_FOR_REVIEW,
    FINALIZING,
    FINALIZED,
    FINALIZE_FAILED,
    DISCARDED
}
