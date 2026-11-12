package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.DocumentPdfRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.file.EncryptedPayloadKind
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.artifact.CommitArtifactSource
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredDocumentWrite
import com.rafaelpaula.beamdocs.documents.domain.repository.RestoredRevisionWrite
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElements
import com.rafaelpaula.beamdocs.signatures.domain.model.EditableDocumentElementsCodec
import java.io.File
import kotlinx.coroutines.CancellationException

/**
 * Validates one planned document and produces its thumbnail. Nothing is copied here: the staged
 * files themselves are handed to the committer, so a failure at this step leaves only the thumbnail
 * this call may have generated.
 *
 * An edited document additionally needs a valid source PDF with the current's page count, a
 * non-empty signature snapshot when one is named, and an elements payload that decodes against the
 * archived binding — the source and signature entries it travels with. Any miss refuses the
 * document, and with it the restore, before a single ref is reserved.
 */
internal class BdbakRestorePreparer(
    private val documentStore: SecureDocumentStore
) {
    fun prepare(document: BdbakRestoreDocument, fileName: String, createdAt: Long): PreparedRestoreDocument? {
        val currentPath = document.current.plainFile.absolutePath
        var thumbnailPath: String? = null
        var prepared = false
        return try {
            val validation = documentStore.validatePdf(currentPath) as? PdfValidationResult.Valid ?: return null
            val revision = document.revision?.let { prepareRevision(it, validation.pageCount) ?: return null }
            thumbnailPath = documentStore.generateThumbnail(currentPath)
            prepared = true
            PreparedRestoreDocument(
                fileName = fileName,
                currentPath = currentPath,
                thumbnailPath = thumbnailPath,
                pageCount = validation.pageCount,
                fileSizeBytes = validation.sizeBytes,
                createdAt = createdAt,
                archiveRef = document.current.manifestEntry.ref,
                folderRef = document.workspace?.folderRef,
                isFavorite = document.workspace?.isFavorite ?: false,
                origin = document.origin,
                revision = revision
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            null
        } finally {
            if (!prepared) thumbnailPath?.let(documentStore::deleteArtifact)
        }
    }

    /**
     * The thumbnails this class generated. The staged files are not touched here: they are the
     * archive's own payload and the restore removes them on every path.
     */
    fun discardThumbnails(prepared: List<PreparedRestoreDocument>) {
        prepared.forEach { document -> document.thumbnailPath?.let(documentStore::deleteArtifact) }
    }

    private fun prepareRevision(revision: BdbakRestoreRevision, pageCount: Int): PreparedRestoreRevision? {
        val sourcePath = revision.source.plainFile.absolutePath
        val source = documentStore.validatePdf(sourcePath) as? PdfValidationResult.Valid ?: return null
        if (source.pageCount != pageCount) return null
        revision.signature?.let { if (it.plainFile.length() <= 0L) return null }
        val bytes = revision.elements.plainFile.readBytes()
        val elements = try {
            BdbakRevisionBinding.decode(
                elements = bytes,
                sourceRef = revision.source.manifestEntry.ref,
                revision = revision.revision,
                pageCount = pageCount,
                signatureRef = revision.signature?.manifestEntry?.ref
            )
        } finally {
            bytes.fill(0)
        } ?: return null
        return PreparedRestoreRevision(revision.revision, sourcePath, elements, revision.signature?.plainFile?.absolutePath)
    }
}

internal class PreparedRestoreDocument(
    val fileName: String,
    val currentPath: String,
    val thumbnailPath: String?,
    val pageCount: Int,
    val fileSizeBytes: Long?,
    val createdAt: Long,
    val archiveRef: String,
    val folderRef: String?,
    val isFavorite: Boolean,
    val origin: BdbakDocumentOrigin,
    val revision: PreparedRestoreRevision?
) {
    override fun toString(): String = "PreparedRestoreDocument(redacted)"
}

internal class PreparedRestoreRevision(
    val revision: Long,
    val sourcePath: String,
    val elements: EditableDocumentElements,
    val signaturePath: String?
) {
    override fun toString(): String = "PreparedRestoreRevision(redacted)"
}

/**
 * Lays every prepared document out as commit sources for one intent and maps the minted refs back
 * to rows. Per document: current PDF, thumbnail, then for an edited one its source PDF, signature
 * snapshot and elements payload. The payload is re-encoded inside the commit, once the new source
 * and snapshot refs exist, so the restored row owns a payload bound to what it owns.
 */
internal class BdbakRestoreArtifacts(
    prepared: List<PreparedRestoreDocument>,
    private val writePayload: (storageKey: String, kind: EncryptedPayloadKind, bytes: ByteArray) -> Boolean
) {
    val sources = mutableListOf<CommitArtifactSource>()
    private val slots = prepared.map(::slotOf)

    fun writes(refs: List<ArtifactRef>): List<RestoredDocumentWrite> = slots.map { slot ->
        val document = slot.document
        val revision = slot.revision
        RestoredDocumentWrite(
            archiveRef = document.archiveRef,
            fileName = document.fileName,
            fileRef = ArtifactRefCodec.encode(refs[revision?.source ?: slot.current]),
            thumbnailRef = slot.thumbnail?.let { ArtifactRefCodec.encode(refs[it]) },
            pageCount = document.pageCount,
            fileSizeBytes = document.fileSizeBytes,
            nameSource = document.origin.nameSource,
            requiresSignature = document.origin.requiresSignature,
            sourceType = document.origin.sourceType,
            manualType = document.origin.restoredManualType,
            folderRef = document.folderRef,
            isFavorite = document.isFavorite,
            isPending = false,
            createdAt = document.createdAt,
            revision = revision?.let {
                RestoredRevisionWrite(
                    revision = requireNotNull(document.revision).revision,
                    currentRef = ArtifactRefCodec.encode(refs[slot.current]),
                    elementsRef = ArtifactRefCodec.encode(refs[it.elements]),
                    signatureRef = it.signature?.let { index -> ArtifactRefCodec.encode(refs[index]) }
                )
            }
        )
    }

    private fun slotOf(document: PreparedRestoreDocument): Slot {
        val current = add(CommitArtifactSource.File(ArtifactKind.DOCUMENT_PDF, document.currentPath))
        val thumbnail = document.thumbnailPath?.let { add(CommitArtifactSource.File(ArtifactKind.DOCUMENT_THUMBNAIL, it)) }
        val revision = document.revision?.let { prepared ->
            val source = add(CommitArtifactSource.File(ArtifactKind.DOCUMENT_PDF, prepared.sourcePath))
            val signature = prepared.signaturePath?.let { path ->
                add(CommitArtifactSource.EncryptedBytes(ArtifactKind.DOCUMENT_THUMBNAIL) { key, _ ->
                    val png = File(path).readBytes()
                    try {
                        writePayload(key, EncryptedPayloadKind.SIGNATURE_SNAPSHOT, png)
                    } finally {
                        png.fill(0)
                    }
                })
            }
            val elements = add(CommitArtifactSource.EncryptedBytes(ArtifactKind.DOCUMENT_TEXT_ARTIFACT) { key, refs ->
                val rebound = prepared.elements.reboundTo(
                    source = refs[source] as DocumentPdfRef,
                    snapshot = signature?.let { refs[it] as DocumentThumbnailRef }
                )
                val bytes = EditableDocumentElementsCodec.encode(rebound)
                try {
                    writePayload(key, EncryptedPayloadKind.EDITING_ELEMENTS, bytes)
                } finally {
                    bytes.fill(0)
                }
            })
            RevisionSlot(source, signature, elements)
        }
        return Slot(document, current, thumbnail, revision)
    }

    private fun add(source: CommitArtifactSource): Int {
        sources += source
        return sources.lastIndex
    }

    private class Slot(
        val document: PreparedRestoreDocument,
        val current: Int,
        val thumbnail: Int?,
        val revision: RevisionSlot?
    )

    private class RevisionSlot(val source: Int, val signature: Int?, val elements: Int)
}
