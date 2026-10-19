package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentTextArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfAccess
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfPurpose
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRevisionSnapshot
import com.rafaelpaula.beamdocs.documents.domain.repository.SelectedDocumentPdf
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentPdfReadResult
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import java.io.File
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Sole source/current policy. Legacy source identity stays with DocumentArtifactRefs. */
@Singleton
class DocumentPdfSelector @Inject constructor(
    private val documents: DocumentsDao,
    private val refs: DocumentArtifactRefs,
    private val paths: DocumentArtifactPaths,
    private val store: SecureDocumentStore,
    private val dispatchers: CoroutineDispatchers,
    private val readers: ArtifactReaderGate = ArtifactReaderGate()
) : DocumentPdfAccess {
    override suspend fun <T> withPdf(
        documentId: Long,
        purpose: DocumentPdfPurpose,
        block: suspend (File) -> T
    ): DocumentPdfReadResult<T> = withContext(dispatchers.io) {
        // Entered before the row is read, so a save or deletion that commits meanwhile cannot
        // remove the file this read is about to decrypt.
        readers.reading {
            val row = documents.getById(documentId) ?: return@reading DocumentPdfReadResult.Unavailable
            val path = paths.pdfPath(storedPdf(row, purpose)) ?: return@reading DocumentPdfReadResult.Unavailable
            store.withReadablePdfSuspending(path, readablePurpose(purpose)) {
                DocumentPdfReadResult.Read(block(it))
            } ?: DocumentPdfReadResult.Unavailable
        }
    }
    override suspend fun pdfPath(documentId: Long, purpose: DocumentPdfPurpose): String? =
        documents.getById(documentId)?.let { paths.pdfPath(storedPdf(it, purpose)) }

    override suspend fun select(documentId: Long, purpose: DocumentPdfPurpose): SelectedDocumentPdf? =
        documents.getById(documentId)?.let { select(it, purpose) }

    internal suspend fun select(row: DocumentEntity, purpose: DocumentPdfPurpose): SelectedDocumentPdf? {
        val stored = storedPdf(row, purpose) ?: return null
        val ref = if (usesSource(purpose) || row.currentPdfRef == null) {
            refs.pdfRef(row.id, stored)
        } else {
            ArtifactRefCodec.decodeOrNull(stored, ArtifactKind.DOCUMENT_PDF) as? DocumentPdfRef
        }
        return ref?.let { SelectedDocumentPdf(it, row.revisionNumber) }
    }

    /** Resolved-path adapters use this same decision, never raw columns or a failure fallback. */
    internal fun storedPdf(row: DocumentEntity, purpose: DocumentPdfPurpose): String? {
        if (usesSource(purpose)) return row.fileUri
        if (!validRevision(row)) return null
        return row.currentPdfRef ?: row.fileUri
    }

    override suspend fun revisionSnapshot(documentId: Long): DocumentRevisionSnapshot? =
        documents.getById(documentId)?.let { revisionSnapshot(it) }

    internal suspend fun revisionSnapshot(row: DocumentEntity): DocumentRevisionSnapshot? {
        if (!validRevision(row)) return null
        val source = select(row, DocumentPdfPurpose.EDITOR)?.ref ?: return null
        return DocumentRevisionSnapshot(
            row.id, row.revisionNumber, source,
            decode(row.currentPdfRef, ArtifactKind.DOCUMENT_PDF) as? DocumentPdfRef,
            decode(row.editingPayloadRef, ArtifactKind.DOCUMENT_TEXT_ARTIFACT) as? DocumentTextArtifactRef,
            decode(row.signatureSnapshotRef, ArtifactKind.DOCUMENT_THUMBNAIL) as? DocumentThumbnailRef,
            decode(row.sourceThumbnailRef, ArtifactKind.DOCUMENT_THUMBNAIL) as? DocumentThumbnailRef,
            decode(row.thumbnailUri, ArtifactKind.DOCUMENT_THUMBNAIL) as? DocumentThumbnailRef
        )
    }

    private fun validRevision(row: DocumentEntity): Boolean {
        if (row.revisionNumber < 0) return false
        if (row.sourceThumbnailRef != null && decode(row.sourceThumbnailRef, ArtifactKind.DOCUMENT_THUMBNAIL) == null) return false
        if (row.currentPdfRef == null) return row.editingPayloadRef == null && row.signatureSnapshotRef == null
        return row.revisionNumber > 0 &&
            decode(row.currentPdfRef, ArtifactKind.DOCUMENT_PDF) != null &&
            decode(row.editingPayloadRef, ArtifactKind.DOCUMENT_TEXT_ARTIFACT) != null &&
            (row.signatureSnapshotRef == null || decode(row.signatureSnapshotRef, ArtifactKind.DOCUMENT_THUMBNAIL) != null) &&
            (row.sourceThumbnailRef == null || decode(row.sourceThumbnailRef, ArtifactKind.DOCUMENT_THUMBNAIL) != null)
    }

    private fun decode(value: String?, kind: ArtifactKind): ArtifactRef? = ArtifactRefCodec.decodeOrNull(value, kind)

    private fun usesSource(purpose: DocumentPdfPurpose): Boolean = when (purpose) {
        DocumentPdfPurpose.OCR, DocumentPdfPurpose.SMART, DocumentPdfPurpose.EDITOR,
        DocumentPdfPurpose.ORIGINAL_PREVIEW, DocumentPdfPurpose.ORIGINAL_SHARE -> true
        DocumentPdfPurpose.VIEW, DocumentPdfPurpose.SHARE, DocumentPdfPurpose.OPEN_EXTERNAL,
        DocumentPdfPurpose.PRINT, DocumentPdfPurpose.EXPORT, DocumentPdfPurpose.THUMBNAIL,
        DocumentPdfPurpose.A4_COPY, DocumentPdfPurpose.PLAIN_BACKUP -> false
    }

    private fun readablePurpose(purpose: DocumentPdfPurpose): ReadablePdfPurpose = when (purpose) {
        DocumentPdfPurpose.OCR, DocumentPdfPurpose.SMART -> ReadablePdfPurpose.OCR
        DocumentPdfPurpose.EDITOR -> ReadablePdfPurpose.SIGNING
        DocumentPdfPurpose.THUMBNAIL -> ReadablePdfPurpose.THUMBNAIL
        DocumentPdfPurpose.SHARE, DocumentPdfPurpose.ORIGINAL_SHARE -> ReadablePdfPurpose.SHARE
        DocumentPdfPurpose.PRINT -> ReadablePdfPurpose.PRINT
        DocumentPdfPurpose.EXPORT, DocumentPdfPurpose.A4_COPY -> ReadablePdfPurpose.EXPORT
        DocumentPdfPurpose.PLAIN_BACKUP -> ReadablePdfPurpose.BACKUP
        DocumentPdfPurpose.VIEW, DocumentPdfPurpose.OPEN_EXTERNAL, DocumentPdfPurpose.ORIGINAL_PREVIEW -> ReadablePdfPurpose.VIEW
    }
}
