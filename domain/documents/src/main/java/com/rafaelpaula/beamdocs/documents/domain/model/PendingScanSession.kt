package com.rafaelpaula.beamdocs.documents.domain.model

data class PendingScanSession(
    val sessionId: String,
    val sourceType: PendingScanSessionSourceType,
    /**
     * Opaque stored locator of the staged PDF. Only the data layer reads it; consumers above the
     * data layer take [stagedPdfPath].
     */
    val stagedPdfRef: String,
    /**
     * The staged PDF the data layer resolved [stagedPdfRef] to, or `null` when there is no readable
     * file. Never a fallback to the stored locator.
     */
    val stagedPdfPath: String? = null,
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
