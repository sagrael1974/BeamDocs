package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.common.suspendRunCatching
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OpenCommitIntent
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler

/**
 * Artifacts an owner stops referencing, prepared for the one transaction that drops the reference.
 *
 * Deletion and a revision save retire the same way: the typed refs are journalled under
 * [journalIntentId] and moved to `DELETED` inside the owner's transaction, and the files go
 * afterwards. A crash in between leaves journal rows the existing recovery pass finishes.
 *
 * A column that still holds a legacy path retires nothing (D3 group 2): the reference goes with
 * the owner's write and the file it names is left where it is.
 */
class ArtifactRetirementPlan(
    val journalIntentId: String,
    val typedArtifacts: List<TypedArtifactDeletion>
) {
    override fun toString(): String = "ArtifactRetirementPlan(redacted)"
}

/** For owners whose tests have no background pass to hand deferred files to. */
internal object NoArtifactMaterialization : ArtifactMaterializationScheduler {
    override fun enqueue() = Unit
}

/** The half of retirement that runs outside the transaction: removing the files once it has committed. */
internal class ArtifactRetirement(
    private val journalRecovery: ArtifactCommitJournalRecovery,
    private val readers: ArtifactReaderGate,
    private val materialization: ArtifactMaterializationScheduler,
    private val newIntentId: () -> String
) {

    /**
     * Writes nothing. Everything the plan names is journalled by the owner's own transaction, so a
     * transaction that does not commit leaves nothing to take back.
     */
    fun plan(typedArtifacts: List<TypedArtifactDeletion>): ArtifactRetirementPlan =
        ArtifactRetirementPlan(
            journalIntentId = newIntentId(),
            typedArtifacts = typedArtifacts.distinctBy { it.ref }
        )

    /**
     * Removes the files of a committed plan. The caller runs this `NonCancellable`; nothing here may
     * fail it, because the reference is already gone and the journal covers the rest if the process
     * dies mid-way. Running it now is what makes the retirement feel immediate instead of waiting
     * for a background pass.
     *
     * While a reader is inside [ArtifactReaderGate] the files stay: the journal rows are already
     * durable, so the recovery pass the background work runs removes them once the gate is idle.
     */
    suspend fun retireTyped(plan: ArtifactRetirementPlan) {
        if (plan.typedArtifacts.isEmpty()) return
        if (!readers.isIdle) return deferToRecovery()
        plan.typedArtifacts.forEach { artifact ->
            suspendRunCatching {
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

    private fun deferToRecovery() {
        runCatching { materialization.enqueue() }
    }
}
