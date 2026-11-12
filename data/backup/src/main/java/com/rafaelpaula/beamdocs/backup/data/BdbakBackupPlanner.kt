package com.rafaelpaula.beamdocs.backup.data

import com.rafaelpaula.beamdocs.backup.domain.BackupWorkspaceSnapshot
import com.rafaelpaula.beamdocs.backup.domain.EncryptedBackupError
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.DocumentTextArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.artifact.RevisionAssetReader
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRevisionSnapshot
import javax.inject.Inject

/**
 * The pre-pass of an encrypted backup and the reads of its write pass.
 *
 * The pre-pass resolves every entry to an exact plaintext size so the manifest can be written
 * first. A document whose files vanished or became unreadable since the snapshot is skipped here
 * and never enters the manifest; one declared in the manifest but missing at write time would
 * produce an archive that fails its own size check on restore.
 *
 * An edited document contributes its current PDF, its source PDF, its elements payload and its
 * signature snapshot. Either all of them are archived or the document is skipped: an archive never
 * flattens away editability, and never carries a payload a restore would refuse. Every read runs
 * inside the backup's [com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate], so the
 * refs of the snapshot stay readable for the whole run.
 *
 * Injected as one collaborator (BK2c) so the backup use case stays at six dependencies.
 */
class BdbakBackupPlanner @Inject constructor(
    private val documentStore: SecureDocumentStore,
    private val revisionAssets: RevisionAssetReader
) {
    internal suspend fun plan(snapshot: BackupWorkspaceSnapshot, folderRefById: Map<Long, String>): BdbakBackupPlan {
        val entries = mutableListOf<BdbakEntryPlan>()
        val sources = mutableMapOf<String, BdbakEntrySource>()
        val documentRefById = mutableMapOf<Long, String>()
        val revisionByDocumentId = mutableMapOf<Long, BdbakWorkspaceRevision>()
        var skipped = 0

        snapshot.documents.forEach { document ->
            val currentPath = document.currentPdfPath
            val currentSize = currentPath?.let(::pdfSize)
            if (currentPath == null || currentSize == null) {
                skipped += 1
                return@forEach
            }
            if (currentSize > BdbakFormatLimits.MAX_ENTRY_BYTES) return failed(skipped, EncryptedBackupError.DOCUMENT_TOO_LARGE)
            val revision = snapshot.documentRevisions[document.id]?.takeIf { it.current != null }
            val planned = revision?.let {
                when (val result = planRevision(document, it, snapshot.sourcePdfPaths[document.id])) {
                    PlannedRevision.Unreadable -> {
                        skipped += 1
                        return@forEach
                    }
                    PlannedRevision.TooLarge -> return failed(skipped, EncryptedBackupError.DOCUMENT_TOO_LARGE)
                    is PlannedRevision.Ready -> result
                }
            }
            // New archives retain the persistent artifact ref when one exists. Pre-migration rows
            // have no such ref and deliberately keep their old archive-local spelling, so readers
            // on either side of the migration boundary accept the same archive format.
            val ref = snapshot.documentArtifactRefs[document.id] ?: "document_${document.id}_pdf"
            entries += BdbakEntryPlan(
                ref = ref,
                kind = BDBAK_DOCUMENT_PDF_KIND,
                byteSize = currentSize,
                createdAt = document.createdAt,
                // Archive-local ref, not the source folder id: the manifest is plaintext and the
                // target device numbers its folders itself.
                folderRef = document.folderId?.let(folderRefById::get)
            )
            sources[ref] = BdbakEntrySource.SecurePdf(currentPath)
            documentRefById[document.id] = ref
            planned?.let {
                entries += it.entries
                sources += it.sources
                revisionByDocumentId[document.id] = it.workspace
            }
        }

        // MAX_ENTRY_COUNT bounds every archive entry and the workspace payload reserves one slot.
        if (entries.size > BdbakFormatLimits.MAX_DOCUMENT_ENTRY_COUNT) {
            return failed(skipped, EncryptedBackupError.TOO_MANY_DOCUMENTS)
        }
        return BdbakBackupPlan(entries, sources, documentRefById, revisionByDocumentId, skipped, error = null)
    }

    /** The plaintext of one planned entry, or `null` when it is no longer readable. */
    internal suspend fun read(entry: BdbakEntryPlan, source: BdbakEntrySource?): ByteArray? = when (source) {
        is BdbakEntrySource.SecurePdf -> documentStore.withReadablePdf(source.path, ReadablePdfPurpose.BACKUP) { readable ->
            // A document whose readable size no longer matches the manifest is fatal, not skippable:
            // the manifest is already written.
            if (!readable.exists() || !readable.canRead() || readable.length() != entry.byteSize) {
                null
            } else {
                readable.readBytes()
            }
        }
        is BdbakEntrySource.Elements -> revisionAssets.elements(source.ref)
        is BdbakEntrySource.Signature -> revisionAssets.signature(source.ref)
        null -> null
    }

    private suspend fun planRevision(
        document: DocumentItem,
        revision: DocumentRevisionSnapshot,
        sourcePath: String?
    ): PlannedRevision {
        val elementsRef = revision.elements ?: return PlannedRevision.Unreadable
        val sourceSize = sourcePath?.let(::pdfSize) ?: return PlannedRevision.Unreadable
        if (sourceSize > BdbakFormatLimits.MAX_ENTRY_BYTES) return PlannedRevision.TooLarge
        val sourceRef = ArtifactRefCodec.encode(revision.source)
        val signatureRef = revision.signature?.let(ArtifactRefCodec::encode)
        val elementsSize = elementsSize(elementsRef, sourceRef, revision.revision, document.pageCount, signatureRef)
            ?: return PlannedRevision.Unreadable
        val signatureSize = revision.signature?.let { signature ->
            signatureSize(signature) ?: return PlannedRevision.Unreadable
        }
        val encodedElements = ArtifactRefCodec.encode(elementsRef)
        val entries = listOfNotNull(
            BdbakEntryPlan(sourceRef, BDBAK_SOURCE_PDF_KIND, sourceSize, document.createdAt),
            BdbakEntryPlan(encodedElements, BDBAK_ELEMENTS_KIND, elementsSize, document.createdAt),
            signatureSize?.let { BdbakEntryPlan(requireNotNull(signatureRef), BDBAK_SIGNATURE_KIND, it, document.createdAt) }
        )
        val sources = buildMap {
            put(sourceRef, BdbakEntrySource.SecurePdf(sourcePath))
            put(encodedElements, BdbakEntrySource.Elements(elementsRef))
            revision.signature?.let { put(requireNotNull(signatureRef), BdbakEntrySource.Signature(it)) }
        }
        return PlannedRevision.Ready(
            entries = entries,
            sources = sources,
            workspace = BdbakWorkspaceRevision(revision.revision, sourceRef, encodedElements, signatureRef)
        )
    }

    private suspend fun elementsSize(
        ref: DocumentTextArtifactRef,
        sourceRef: String,
        revision: Long,
        pageCount: Int,
        signatureRef: String?
    ): Long? {
        val bytes = revisionAssets.elements(ref) ?: return null
        return try {
            BdbakRevisionBinding.decode(bytes, sourceRef, revision, pageCount, signatureRef)
                ?.let { bytes.size.toLong() }
        } finally {
            bytes.fill(0)
        }
    }

    private suspend fun signatureSize(ref: DocumentThumbnailRef): Long? {
        val bytes = revisionAssets.signature(ref) ?: return null
        return try {
            bytes.size.toLong().takeIf { it > 0 }
        } finally {
            bytes.fill(0)
        }
    }

    private fun pdfSize(path: String): Long? =
        documentStore.takeIf { it.exists(path) }?.plaintextSizeOf(path)?.takeIf { it > 0L }

    private fun failed(skipped: Int, error: EncryptedBackupError) =
        BdbakBackupPlan(emptyList(), emptyMap(), emptyMap(), emptyMap(), skipped, error)

    private sealed interface PlannedRevision {
        data object Unreadable : PlannedRevision
        data object TooLarge : PlannedRevision
        class Ready(
            val entries: List<BdbakEntryPlan>,
            val sources: Map<String, BdbakEntrySource>,
            val workspace: BdbakWorkspaceRevision
        ) : PlannedRevision
    }
}

/** Every entry besides the workspace payload, in archive order, and how to read each one. */
internal class BdbakBackupPlan(
    val entries: List<BdbakEntryPlan>,
    val sources: Map<String, BdbakEntrySource>,
    val documentRefById: Map<Long, String>,
    val revisionByDocumentId: Map<Long, BdbakWorkspaceRevision>,
    val skipped: Int,
    val error: EncryptedBackupError?
) {
    override fun toString(): String = "BdbakBackupPlan(redacted)"
}

internal sealed interface BdbakEntrySource {
    class SecurePdf(val path: String) : BdbakEntrySource {
        override fun toString(): String = "SecurePdf(redacted)"
    }

    class Elements(val ref: DocumentTextArtifactRef) : BdbakEntrySource
    class Signature(val ref: DocumentThumbnailRef) : BdbakEntrySource
}
