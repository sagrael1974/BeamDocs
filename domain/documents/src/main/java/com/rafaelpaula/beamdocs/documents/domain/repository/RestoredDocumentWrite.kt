package com.rafaelpaula.beamdocs.documents.domain.repository

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource

/**
 * A restored document row. [fileRef] and [thumbnailRef] are encoded artifact refs the caller already
 * committed - never a path: the contract that names a restored artifact must not leak where it sits.
 *
 * [nameSource], [requiresSignature], [sourceType] and [manualType] are written as given (BK2a): the
 * archive reader decides them, from the archive for format v4 and as the fixed v1-v3 defaults for an
 * older archive. A null [manualType] is a row without a manual type (`typeSource = AUTO`).
 */
data class RestoredDocumentWrite(
    val archiveRef: String? = null,
    val fileName: String,
    val fileRef: String,
    val thumbnailRef: String?,
    val pageCount: Int,
    val fileSizeBytes: Long? = null,
    val nameSource: DocumentNameSource,
    val requiresSignature: Boolean,
    val sourceType: String,
    val manualType: RestoredManualType?,
    val folderRef: String? = null,
    val folderId: Long? = null,
    val isFavorite: Boolean = false,
    val isPending: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    /** Present for an edited document from a revision-aware archive; [fileRef] is then its source. */
    val revision: RestoredRevisionWrite? = null
)

/** A manual document type the archive carried: written with `typeSource = USER`. */
data class RestoredManualType(
    val analysisType: String,
    val category: String
)

/**
 * The editable revision a restored row owns, as encoded refs the caller committed with the row:
 * the current result, the elements payload bound to the row's source and the signature snapshot.
 */
data class RestoredRevisionWrite(
    val revision: Long,
    val currentRef: String,
    val elementsRef: String,
    val signatureRef: String?
) {
    override fun toString(): String = "RestoredRevisionWrite(redacted)"
}
