package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.ArtifactTransitionRejection
import com.rafaelpaula.beamdocs.core.artifact.ArtifactTransitionResult
import com.rafaelpaula.beamdocs.documents.data.artifact.LegacyArtifactDeleteIntent
import com.rafaelpaula.beamdocs.documents.data.artifact.TypedArtifactDeletion

/**
 * The in-transaction half of retiring artifacts an owner stops referencing, shared by document
 * deletion, revision publication and thumbnail repair.
 *
 * The registry moves to `DELETED` **before** the owner's reference disappears. That is what makes the
 * existing journal recovery work unchanged — its `claim()` performs a compare-and-set from
 * `REGISTERED`, so an artifact left `AVAILABLE` would come back as `STILL_LIVE`, keep its file and
 * be retried forever. Reaching `DELETED` inside the transaction means recovery meets
 * `ALREADY_RETIRED` instead, which it already treats as done.
 *
 * The state change goes through [RoomArtifactRegistry], not through a query of its own: the
 * transition table lives in `ArtifactStateMachine`, and a raw `UPDATE ... SET state = 'DELETED'`
 * here would be a second copy of that decision.
 */
internal class RoomArtifactRetirementJournal(
    private val registry: RoomArtifactRegistry,
    private val journalDao: ArtifactCommitJournalDao,
    private val intentDao: LegacyArtifactDeleteIntentDao
) {

    /** Must run inside the owner's Room transaction. Returns the unexpected transitions. */
    suspend fun writeWithinTransaction(
        journalIntentId: String,
        typedArtifacts: List<TypedArtifactDeletion>,
        legacyIntents: List<LegacyArtifactDeleteIntent>,
        at: Long
    ): Int {
        var unexpected = 0
        typedArtifacts.forEach { artifact ->
            journalDao.insert(
                ArtifactCommitJournalEntity(
                    intentId = journalIntentId,
                    artifactId = artifact.ref.id.value,
                    kind = artifact.ref.kind.token,
                    storageKey = artifact.storageKey,
                    createdAt = at
                )
            )
            val transition = registry.updateStateWithinTransaction(
                ref = artifact.ref,
                to = ArtifactState.DELETED
            )
            if (transition.isUnexpected()) unexpected++
        }
        legacyIntents.forEach { intent ->
            intentDao.insert(
                LegacyArtifactDeleteIntentEntity(
                    intentId = intent.intentId,
                    kind = intent.kind.token,
                    artifactId = intent.artifactId,
                    createdAt = at
                )
            )
        }
        return unexpected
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
