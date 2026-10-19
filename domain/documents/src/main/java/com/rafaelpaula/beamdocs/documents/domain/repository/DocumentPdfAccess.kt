package com.rafaelpaula.beamdocs.documents.domain.repository

import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentTextArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import java.io.File

/** The document owner chooses content once; callers never retry a failed current read on source. */
interface DocumentPdfAccess {
    suspend fun select(documentId: Long, purpose: DocumentPdfPurpose): SelectedDocumentPdf?
    suspend fun revisionSnapshot(documentId: Long): DocumentRevisionSnapshot?

    /**
     * The file [purpose] reads, for a consumer that hands a path on (the viewer's renderer, the
     * share sheet's `FileProvider`); `null` when there is none. The same choice as [withPdf].
     */
    suspend fun pdfPath(documentId: Long, purpose: DocumentPdfPurpose): String?
    suspend fun <T> withPdf(
        documentId: Long,
        purpose: DocumentPdfPurpose,
        block: suspend (File) -> T
    ): DocumentPdfReadResult<T>
}

sealed interface DocumentPdfReadResult<out T> {
    data class Read<T>(val value: T) : DocumentPdfReadResult<T>
    data object Unavailable : DocumentPdfReadResult<Nothing>
}

enum class DocumentPdfPurpose {
    VIEW, SHARE, OPEN_EXTERNAL, PRINT, EXPORT, THUMBNAIL, A4_COPY, PLAIN_BACKUP,
    OCR, SMART, EDITOR, ORIGINAL_PREVIEW, ORIGINAL_SHARE
}

data class SelectedDocumentPdf(val ref: DocumentPdfRef, val revision: Long)

/** Backup-specific asset set; unlike ordinary access this must preserve editability. */
data class DocumentRevisionSnapshot(
    val documentId: Long,
    val revision: Long,
    val source: DocumentPdfRef,
    val current: DocumentPdfRef?,
    val elements: DocumentTextArtifactRef?,
    val signature: DocumentThumbnailRef?,
    val sourceThumbnail: DocumentThumbnailRef?,
    val currentThumbnail: DocumentThumbnailRef?
)
