package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.file.LegacyDeletionIntentPrepareResult
import com.rafaelpaula.beamdocs.core.file.LegacyDeletionIntentStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactDeletionRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OpenCommitIntent

/**
 * Artifacts an owner stops referencing, prepared for the one transaction that drops the reference.
 *
 * Deletion and a revision save retire the same way: the typed refs are journalled under
 * [journalIntentId] and moved to `DELETED` inside the owner's transaction, each legacy locator has a
 * durable intent prepared before it, and the files go afterwards. A crash in between leaves work the
 * existing recovery passes finish.
 */
class ArtifactRetirementPlan(
    val journalIntentId: String,
    val typedArtifacts: List<TypedArtifactDeletion>,
    val legacyIntents: List<LegacyArtifactDeleteIntent>
) {
    val isEmpty: Boolean get() = typedArtifacts.isEmpty() && legacyIntents.isEmpty()

    override fun toString(): String = "ArtifactRetirementPlan(redacted)"
}

/**
 * The half of retirement that runs outside the transaction: preparing legacy intents before it,
 * taking them back when it fails, and removing the files once it has committed.
 */
internal class ArtifactRetirement(
    private val intentStore: LegacyDeletionIntentStore,
    private val journalRecovery: ArtifactCommitJournalRecovery,
    private val legacyRecovery: LegacyArtifactDeletionRecovery,
    private val newIntentId: () -> String
) {

    /**
     * A locator the target policy refuses is dropped here rather than journalled: an intent that can
     * never become `Readable` would sit in the table forever. The file is left untouched, which is
     * the safe half of a refusal — we do not delete what we cannot verify is ours.
     */
    fun plan(
        typedArtifacts: List<TypedArtifactDeletion>,
        legacyArtifacts: List<LegacyArtifactTarget>
    ): ArtifactRetirementPlan = ArtifactRetirementPlan(
        journalIntentId = newIntentId(),
        typedArtifacts = typedArtifacts.distinctBy { it.ref },
        legacyIntents = legacyArtifacts.mapNotNull { target ->
            val intentId = newIntentId()
            when (intentStore.prepare(intentId, target.locator)) {
                LegacyDeletionIntentPrepareResult.Prepared -> LegacyArtifactDeleteIntent(
                    intentId = intentId,
                    kind = target.kind,
                    artifactId = target.artifactId
                )
                LegacyDeletionIntentPrepareResult.Quarantined,
                LegacyDeletionIntentPrepareResult.Failed -> null
            }
        }
    )

    /**
     * The transaction did not commit, so nothing may claim these artifacts. Takes every payload back
     * before it can be mistaken for work left by a crash.
     */
    fun discard(plans: List<ArtifactRetirementPlan>) {
        plans.flatMap { it.legacyIntents }.forEach { intentStore.discard(it.intentId) }
    }

    /**
     * Removes the files of a committed plan. The caller runs this `NonCancellable`; nothing here may
     * fail it, because the reference is already gone and the journal and the intents cover the rest
     * if the process dies mid-way. Running it now is what makes the retirement feel immediate
     * instead of waiting for a background pass.
     */
    suspend fun retireTyped(plan: ArtifactRetirementPlan) {
        plan.typedArtifacts.forEach { artifact ->
            runCatching {
                journalRecovery.retireReserved(
                    OpenCommitIntent(
                        intentId = plan.journalIntentId,
                        artifactId = artifact.ref.id.value,
                        kind = artifact.ref.kind.token,
                        storageKey = artifact.storageKey,
                        createdAt = 0L
                    )
                )
            }
        }
    }

    /** `runPending()` sweeps every open intent, so a batch runs it once, not once per plan. */
    suspend fun runPendingLegacy(plans: List<ArtifactRetirementPlan>) {
        if (plans.any { it.legacyIntents.isNotEmpty() }) {
            runCatching { legacyRecovery.runPending() }
        }
    }
}
