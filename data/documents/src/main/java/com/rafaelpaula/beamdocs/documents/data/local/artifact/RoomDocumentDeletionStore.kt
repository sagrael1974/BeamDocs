package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.withTransaction
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.ArtifactTransitionRejection
import com.rafaelpaula.beamdocs.core.artifact.ArtifactTransitionResult
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeletionCommit
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeletionOutcome
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeletionStore
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Room transaction adapter for the deletion coordinator, the mirror image of
 * [RoomArtifactCommitStore]. It holds no policy, only the writes that must land together.
 *
 * A whole multi-select lands in one transaction. The per-document work is unchanged and simply
 * repeats; only the row removal is a single statement, and the atomicity now covers the batch —
 * either every named row is gone or none is.
 *
 * The order inside the transaction matters in one place: the registry moves to `DELETED` **before**
 * the document row disappears. That is what makes the existing journal recovery work unchanged —
 * `retire()` performs a compare-and-set from `REGISTERED`, so an artifact left `AVAILABLE` would
 * come back as `STILL_LIVE` and the journal row would be retried forever. Reaching `DELETED` inside
 * the transaction means recovery meets `ALREADY_RETIRED` instead, which it already treats as done.
 *
 * The state change goes through [RoomArtifactRegistry], not through a query of its own: the
 * transition table lives in `ArtifactStateMachine`, and a raw `UPDATE ... SET state = 'DELETED'`
 * here would be a second copy of that decision.
 */
@Singleton
class RoomDocumentDeletionStore internal constructor(
    private val database: AppDatabase,
    private val documentsDao: DocumentsDao,
    private val registry: RoomArtifactRegistry,
    private val journalDao: ArtifactCommitJournalDao,
    private val intentDao: LegacyArtifactDeleteIntentDao,
    private val clock: () -> Long
) : DocumentDeletionStore {

    @Inject
    constructor(
        database: AppDatabase,
        documentsDao: DocumentsDao,
        registry: RoomArtifactRegistry,
        journalDao: ArtifactCommitJournalDao,
        intentDao: LegacyArtifactDeleteIntentDao
    ) : this(
        database = database,
        documentsDao = documentsDao,
        registry = registry,
        journalDao = journalDao,
        intentDao = intentDao,
        clock = System::currentTimeMillis
    )

    override suspend fun commitDeletion(
        commits: List<DocumentDeletionCommit>
    ): DocumentDeletionOutcome = database.withTransaction {
        val deletedAt = clock()
        var unexpected = 0

        commits.forEach { commit ->
            commit.typedArtifacts.forEach { artifact ->
                journalDao.insert(
                    ArtifactCommitJournalEntity(
                        intentId = commit.journalIntentId,
                        artifactId = artifact.ref.id.value,
                        kind = artifact.ref.kind.token,
                        storageKey = artifact.storageKey,
                        createdAt = deletedAt
                    )
                )
                val transition = registry.updateStateWithinTransaction(
                    ref = artifact.ref,
                    to = ArtifactState.DELETED
                )
                if (transition.isUnexpected()) unexpected++
            }

            commit.legacyIntents.forEach { intent ->
                intentDao.insert(
                    LegacyArtifactDeleteIntentEntity(
                        intentId = intent.intentId,
                        kind = intent.kind.token,
                        artifactId = intent.artifactId,
                        createdAt = deletedAt
                    )
                )
            }
        }

        // One statement for the whole batch: the rows go together, and the CASCADE that takes the
        // OCR rows with them runs inside this same transaction.
        documentsDao.deleteByIds(commits.map { it.documentId })

        DocumentDeletionOutcome(
            typedArtifactsRetired = commits.sumOf { it.typedArtifacts.size },
            legacyIntentsOpened = commits.sumOf { it.legacyIntents.size },
            unexpectedTransitions = unexpected
        )
    }

    /**
     * `Applied` and `Unchanged` are the ordinary outcomes, and `TERMINAL` means the record was
     * already `DELETED` — someone got there first, which is the result we wanted. Only
     * `NOT_ALLOWED` says something is actually wrong: the registry record is gone, or its kind
     * disagrees with the ref we were handed.
     */
    private fun ArtifactTransitionResult.isUnexpected(): Boolean =
        this is ArtifactTransitionResult.Rejected &&
            reason == ArtifactTransitionRejection.NOT_ALLOWED
}
