package com.rafaelpaula.beamdocs.documents.domain.repository

/**
 * Entitlement-derived capacity used only when a document becomes committed.
 * Pending review rows and restored documents intentionally do not use it.
 */
sealed interface DocumentCreationLimit {
    data class Free(val maximumCommittedDocuments: Int = FREE_DOCUMENT_CAPACITY) : DocumentCreationLimit {
        init {
            require(maximumCommittedDocuments >= 0)
        }
    }

    data object Unlimited : DocumentCreationLimit
}

const val FREE_DOCUMENT_CAPACITY = 60

object DocumentCreationPolicy {
    fun allowsCreation(
        committedDocumentCount: Int,
        limit: DocumentCreationLimit
    ): Boolean {
        require(committedDocumentCount >= 0)
        return when (limit) {
            is DocumentCreationLimit.Free -> committedDocumentCount < limit.maximumCommittedDocuments
            DocumentCreationLimit.Unlimited -> true
        }
    }
}

sealed interface DocumentCreationResult {
    data class Created(val documentId: Long) : DocumentCreationResult
    data class Committed(val documentId: Long) : DocumentCreationResult
    data object LimitReached : DocumentCreationResult
    data object NotFound : DocumentCreationResult
}

data class DocumentCreationRequest(
    val fileName: String,
    val fileUri: String,
    val thumbnailUri: String?,
    val pageCount: Int,
    val fileSizeBytes: Long? = null,
    val requiresSignature: Boolean = false,
    val sourceType: String = "scan"
)
