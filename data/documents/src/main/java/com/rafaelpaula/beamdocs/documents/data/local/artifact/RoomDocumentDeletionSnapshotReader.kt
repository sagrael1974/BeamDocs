package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeletionSnapshot
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeletionSnapshotReader
import com.rafaelpaula.beamdocs.documents.data.artifact.TypedArtifactDeletion
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentOcrArtifactDao
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads the seven values a document's deletion depends on, from the three tables that hold them.
 *
 * The PDF and thumbnail columns are classified through [LegacyArtifactLocatorResolver], the same
 * adapter every other reader uses, so a ref and a legacy path are told apart in exactly one place.
 * A legacy path owns nothing a deletion removes (D3 group 2): its file is left where it is. The
 * five OCR and cache columns are not classified at all: they are always text values and always go
 * to `deleteTextArtifact`.
 */
@Singleton
class RoomDocumentDeletionSnapshotReader @Inject constructor(
    private val dao: DocumentsDao,
    private val artifactDao: DocumentOcrArtifactDao,
    private val locators: LegacyArtifactLocatorResolver,
    private val registryDao: ArtifactRegistryDao
) : DocumentDeletionSnapshotReader {

    override suspend fun snapshot(documentId: Long): DocumentDeletionSnapshot? {
        val entity = dao.getById(documentId) ?: return null
        val typed = mutableListOf<TypedArtifactDeletion>()

        typedArtifactOf(entity.fileUri, ArtifactOwnerType.DOCUMENT_PDF)?.let(typed::add)
        typedArtifactOf(entity.thumbnailUri, ArtifactOwnerType.DOCUMENT_THUMBNAIL)?.let(typed::add)
        // Revision assets are ref-only. They share the existing journal/recovery deletion path.
        listOf(
            entity.currentPdfRef to ArtifactKind.DOCUMENT_PDF,
            entity.editingPayloadRef to ArtifactKind.DOCUMENT_TEXT_ARTIFACT,
            entity.signatureSnapshotRef to ArtifactKind.DOCUMENT_THUMBNAIL,
            entity.sourceThumbnailRef to ArtifactKind.DOCUMENT_THUMBNAIL
        ).forEach { (stored, kind) ->
            ArtifactRefCodec.decodeOrNull(stored, kind)?.let { typedArtifactOf(it) }?.let(typed::add)
        }

        return DocumentDeletionSnapshot(
            documentId = documentId,
            typedArtifacts = typed.distinctBy { it.ref },
            ocrTextValues = ocrTextValuesOf(entity),
            fingerprint = entity.artifactFingerprint()
        )
    }

    /**
     * What the thumbnail column of [entity] owns, classified exactly as a deletion would. A revision
     * save retires it through the same route.
     */
    internal suspend fun thumbnailArtifactOf(entity: DocumentEntity): TypedArtifactDeletion? =
        typedArtifactOf(entity.thumbnailUri, ArtifactOwnerType.DOCUMENT_THUMBNAIL)

    /** The registry-backed form of a revision ref, or `null` when no bytes could be found for it. */
    internal suspend fun typedArtifactOrNull(ref: ArtifactRef?): TypedArtifactDeletion? =
        ref?.let { typedArtifactOf(it) }

    /** A ref column's registry-backed artifact; a legacy path and an empty column own none. */
    private suspend fun typedArtifactOf(stored: String?, ownerType: ArtifactOwnerType): TypedArtifactDeletion? =
        (locators.classify(stored, ownerType.kind) as? ArtifactLocator.Ref)?.let { typedArtifactOf(it.ref) }

    /**
     * A ref whose registry record is gone, or which never got a storage key, has no bytes anyone
     * could find: journalling it would only create a row recovery can do nothing with.
     */
    private suspend fun typedArtifactOf(ref: ArtifactRef): TypedArtifactDeletion? =
        registryDao.getById(ref.id.value)
            ?.takeIf { it.kind == ref.kind.token }
            ?.storageKey
            ?.let { TypedArtifactDeletion(ref, it) }

    private suspend fun ocrTextValuesOf(entity: DocumentEntity): List<String> {
        val ocr = artifactDao.getByDocumentId(entity.id)
        val cache = dao.getOcrDerivedCacheByDocumentId(entity.id)
        return listOfNotNull(
            ocr?.layoutJson,
            ocr?.extractedTextSnapshot,
            ocr?.qualitySummaryJson,
            cache?.entitiesJson,
            cache?.segmentsJson
        ).filter { it.isNotBlank() }
    }
}
