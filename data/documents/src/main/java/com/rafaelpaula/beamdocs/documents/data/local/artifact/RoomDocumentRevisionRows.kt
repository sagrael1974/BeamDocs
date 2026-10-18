package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactRetirementPlan
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionRow
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentRevisionRows
import com.rafaelpaula.beamdocs.documents.data.artifact.RevisionPublication
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Room adapter for `DocumentRevisionCommitter`: the one writer of the revision columns.
 *
 * Validity is the selector's decision and classification is the deletion reader's, so a row this
 * accepts is one every reader accepts, and what it retires is what a deletion would have removed.
 * [publishWithinTransaction] runs inside the commit transaction and refuses a row whose columns
 * changed since [read]: a concurrent save, a rename of storage or a deletion all make it stale.
 */
@Singleton
class RoomDocumentRevisionRows internal constructor(
    private val dao: DocumentsDao,
    private val selector: DocumentPdfSelector,
    private val artifacts: RoomDocumentDeletionSnapshotReader,
    private val retirementJournal: RoomArtifactRetirementJournal,
    private val clock: () -> Long
) : DocumentRevisionRows {

    @Inject
    constructor(
        dao: DocumentsDao,
        selector: DocumentPdfSelector,
        artifacts: RoomDocumentDeletionSnapshotReader,
        registry: RoomArtifactRegistry,
        journalDao: ArtifactCommitJournalDao,
        intentDao: LegacyArtifactDeleteIntentDao
    ) : this(
        dao = dao,
        selector = selector,
        artifacts = artifacts,
        retirementJournal = RoomArtifactRetirementJournal(registry, journalDao, intentDao),
        clock = System::currentTimeMillis
    )

    override suspend fun read(documentId: Long): DocumentRevisionRow? {
        val entity = dao.getById(documentId)?.takeUnless { it.isPending } ?: return null
        val snapshot = selector.revisionSnapshot(entity)
        val (thumbnail, legacyThumbnail) = artifacts.thumbnailArtifactOf(entity)
        return DocumentRevisionRow(
            documentId = entity.id,
            revision = entity.revisionNumber,
            isValid = snapshot != null,
            signatureRef = snapshot?.signature,
            currentPdf = artifacts.typedArtifactOrNull(snapshot?.current),
            payload = artifacts.typedArtifactOrNull(snapshot?.elements),
            signature = artifacts.typedArtifactOrNull(snapshot?.signature),
            thumbnail = thumbnail,
            legacyThumbnail = legacyThumbnail,
            fingerprint = fingerprintOf(entity)
        )
    }

    override suspend fun publishWithinTransaction(
        expected: DocumentRevisionRow,
        publication: RevisionPublication,
        retirement: ArtifactRetirementPlan
    ): Boolean {
        val entity = dao.getById(expected.documentId) ?: return false
        if (fingerprintOf(entity) != expected.fingerprint) return false
        if (publication.revision != entity.revisionNumber + 1) return false
        retirementJournal.writeWithinTransaction(
            journalIntentId = retirement.journalIntentId,
            typedArtifacts = retirement.typedArtifacts,
            legacyIntents = retirement.legacyIntents,
            at = clock()
        )
        dao.update(
            entity.copy(
                revisionNumber = publication.revision,
                currentPdfRef = publication.currentPdf?.let(ArtifactRefCodec::encode),
                editingPayloadRef = publication.payload?.let(ArtifactRefCodec::encode),
                signatureSnapshotRef = publication.signature?.let(ArtifactRefCodec::encode),
                thumbnailUri = publication.thumbnail?.let(ArtifactRefCodec::encode),
                requiresSignature = entity.requiresSignature && !publication.clearsSignatureRequest
            )
        )
        return true
    }

    private fun fingerprintOf(entity: DocumentEntity): List<Any?> = listOf(
        entity.isPending,
        entity.revisionNumber,
        entity.fileUri,
        entity.thumbnailUri,
        entity.currentPdfRef,
        entity.editingPayloadRef,
        entity.signatureSnapshotRef,
        entity.sourceThumbnailRef
    )
}
