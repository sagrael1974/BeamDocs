package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactRetirementPlan
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentThumbnailRows
import com.rafaelpaula.beamdocs.documents.data.artifact.LegacyArtifactTarget
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Room adapter for `DocumentThumbnailReplacer`.
 *
 * Classification is the deletion reader's, so what this retires is what a deletion would have
 * removed. The reference and the intent for its old file land in one transaction or not at all.
 */
@Singleton
class RoomDocumentThumbnailRows internal constructor(
    private val dao: DocumentsDao,
    private val artifacts: RoomDocumentDeletionSnapshotReader,
    private val retirementJournal: RoomArtifactRetirementJournal,
    private val clock: () -> Long
) : DocumentThumbnailRows {

    @Inject
    constructor(
        dao: DocumentsDao,
        artifacts: RoomDocumentDeletionSnapshotReader,
        registry: RoomArtifactRegistry,
        journalDao: ArtifactCommitJournalDao,
        intentDao: LegacyArtifactDeleteIntentDao
    ) : this(
        dao = dao,
        artifacts = artifacts,
        retirementJournal = RoomArtifactRetirementJournal(registry, journalDao, intentDao),
        clock = System::currentTimeMillis
    )

    override suspend fun legacyThumbnailOf(row: DocumentEntity): LegacyArtifactTarget? =
        artifacts.thumbnailArtifactOf(row).second

    override suspend fun replaceWithinTransaction(
        row: DocumentEntity,
        encodedRef: String,
        retirement: ArtifactRetirementPlan
    ): Boolean {
        if (dao.replaceThumbnail(row.id, expected = row.thumbnailUri, thumbnailUri = encodedRef) != 1) return false
        retirementJournal.writeWithinTransaction(
            journalIntentId = retirement.journalIntentId,
            typedArtifacts = retirement.typedArtifacts,
            legacyIntents = retirement.legacyIntents,
            at = clock()
        )
        return true
    }
}
