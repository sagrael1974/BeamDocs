package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeletionSnapshot
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeletionSnapshotReader
import com.rafaelpaula.beamdocs.documents.data.artifact.LegacyArtifactTarget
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
 * The five OCR and cache columns are not classified at all: they are always text values and always
 * go to `deleteTextArtifact`.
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
        val legacy = mutableListOf<LegacyArtifactTarget>()

        classify(entity.fileUri, ArtifactOwnerType.DOCUMENT_PDF, documentId, typed, legacy)
        classify(entity.thumbnailUri, ArtifactOwnerType.DOCUMENT_THUMBNAIL, documentId, typed, legacy)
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
            legacyArtifacts = legacy,
            ocrTextValues = ocrTextValuesOf(entity),
            fingerprint = entity.artifactFingerprint()
        )
    }

    /**
     * What the thumbnail column of [entity] owns, classified exactly as a deletion would: a typed
     * artifact or a legacy locator. A revision save retires it through the same route.
     */
    internal suspend fun thumbnailArtifactOf(
        entity: DocumentEntity
    ): Pair<TypedArtifactDeletion?, LegacyArtifactTarget?> {
        val typed = mutableListOf<TypedArtifactDeletion>()
        val legacy = mutableListOf<LegacyArtifactTarget>()
        classify(entity.thumbnailUri, ArtifactOwnerType.DOCUMENT_THUMBNAIL, entity.id, typed, legacy)
        return typed.firstOrNull() to legacy.firstOrNull()
    }

    /** The registry-backed form of a revision ref, or `null` when no bytes could be found for it. */
    internal suspend fun typedArtifactOrNull(ref: ArtifactRef?): TypedArtifactDeletion? =
        ref?.let { typedArtifactOf(it) }

    private suspend fun classify(
        stored: String?,
        ownerType: ArtifactOwnerType,
        documentId: Long,
        typed: MutableList<TypedArtifactDeletion>,
        legacy: MutableList<LegacyArtifactTarget>
    ) {
        when (val locator = locators.classify(stored, ownerType.kind)) {
            is ArtifactLocator.Ref -> typedArtifactOf(locator.ref)?.let(typed::add)
            is ArtifactLocator.Legacy -> legacy += LegacyArtifactTarget(
                kind = ownerType.kind,
                locator = locator.value,
                artifactId = pendingArtifactIdOf(ownerType, documentId)
            )
            ArtifactLocator.Absent -> Unit
        }
    }

    /**
     * A ref whose registry record is gone, or which never got a storage key, has no bytes anyone
     * could find: journalling it would only create a row recovery can do nothing with.
     */
    private suspend fun typedArtifactOf(ref: ArtifactRef): TypedArtifactDeletion? =
        registryDao.getById(ref.id.value)
            ?.takeIf { it.kind == ref.kind.token }
            ?.storageKey
            ?.let { TypedArtifactDeletion(ref, it) }

    /**
     * The `MIGRATION_PENDING` record a lazy read may already have minted for this column. Its
     * absence is the ordinary case: the record is created on first read, which a deletion need not
     * have gone through. The back-reference is `(ownerType, row id)`, never the locator value.
     */
    private suspend fun pendingArtifactIdOf(ownerType: ArtifactOwnerType, documentId: Long): String? =
        registryDao.getByOwner(ownerType.name, documentId.toString())
            ?.takeIf { it.state == ArtifactState.MIGRATION_PENDING.name }
            ?.artifactId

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
