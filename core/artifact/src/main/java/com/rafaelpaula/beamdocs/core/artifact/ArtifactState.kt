package com.rafaelpaula.beamdocs.core.artifact

/**
 * Registry state of one artifact (ADR-2).
 *
 * [MISSING] never deletes the owning document; it only changes how the artifact is presented.
 */
enum class ArtifactState {
    /** Legacy record awaiting materialisation. Carries an [ArtifactOwner] back-reference. */
    MIGRATION_PENDING,

    /** Ref exists, availability not verified yet. Reads return this instead of blocking on `stat()`. */
    REGISTERED,

    /** Artifact verified present. */
    AVAILABLE,

    /** Document exists, artifact does not. Reversible: restore, thumbnail repair, regranted access. */
    MISSING,

    /** Staging lifetime elapsed. Staging artifacts only. */
    EXPIRED,

    /** Deliberately removed. Terminal; the ref is never reused. */
    DELETED;

    companion object {
        /**
         * The [name] of each entry is persisted by the registry and is part of the storage format.
         * An unknown value is a corrupt row, which the data adapter drops rather than guesses at.
         */
        fun fromNameOrNull(value: String?): ArtifactState? = entries.firstOrNull { it.name == value }
    }
}

/**
 * The transition table of ADR-2, plus two completions that the table's outbound-only listing left
 * implicit and that the registry cannot work without:
 *
 * - [ArtifactState.DELETED] is reachable from every non-terminal state. Deliberate deletion happens
 *   at any time, including before a fresh ref has ever been verified and before a legacy record has
 *   materialised.
 * - [ArtifactState.EXPIRED] is reachable from every non-terminal state, for [ArtifactKind.STAGED_PDF]
 *   only. The table lists the way out of `EXPIRED` but never the way in.
 *
 * Nothing transitions *into* [ArtifactState.MIGRATION_PENDING]: it is minted by the migration and
 * left behind by materialisation.
 */
object ArtifactStateMachine {

    fun isTerminal(state: ArtifactState): Boolean = state == ArtifactState.DELETED

    fun allowedTransitions(from: ArtifactState, kind: ArtifactKind): Set<ArtifactState> {
        if (isTerminal(from)) return emptySet()
        val declared = when (from) {
            ArtifactState.MIGRATION_PENDING -> setOf(ArtifactState.REGISTERED)
            ArtifactState.REGISTERED -> setOf(ArtifactState.AVAILABLE, ArtifactState.MISSING)
            ArtifactState.AVAILABLE -> setOf(ArtifactState.MISSING)
            ArtifactState.MISSING -> setOf(ArtifactState.AVAILABLE)
            ArtifactState.EXPIRED -> emptySet()
            ArtifactState.DELETED -> emptySet()
        }
        val expiry = if (kind == ArtifactKind.STAGED_PDF && from != ArtifactState.EXPIRED) {
            setOf(ArtifactState.EXPIRED)
        } else {
            emptySet()
        }
        return declared + expiry + ArtifactState.DELETED
    }

    fun transition(
        from: ArtifactState,
        to: ArtifactState,
        kind: ArtifactKind
    ): ArtifactTransitionResult = when {
        from == to -> ArtifactTransitionResult.Unchanged(from)
        isTerminal(from) -> ArtifactTransitionResult.Rejected(ArtifactTransitionRejection.TERMINAL)
        to == ArtifactState.MIGRATION_PENDING ->
            ArtifactTransitionResult.Rejected(ArtifactTransitionRejection.NOT_RE_ENTRANT)
        to == ArtifactState.EXPIRED && kind != ArtifactKind.STAGED_PDF ->
            ArtifactTransitionResult.Rejected(ArtifactTransitionRejection.EXPIRY_NOT_APPLICABLE)
        to in allowedTransitions(from, kind) -> ArtifactTransitionResult.Applied(to)
        else -> ArtifactTransitionResult.Rejected(ArtifactTransitionRejection.NOT_ALLOWED)
    }
}

sealed interface ArtifactTransitionResult {
    /** The state changed to [state]. */
    data class Applied(val state: ArtifactState) : ArtifactTransitionResult

    /** The artifact was already in [state]. Re-running a pass is not an error. */
    data class Unchanged(val state: ArtifactState) : ArtifactTransitionResult

    data class Rejected(val reason: ArtifactTransitionRejection) : ArtifactTransitionResult
}

enum class ArtifactTransitionRejection {
    /** Source state is [ArtifactState.DELETED]; a ref is never revived, a new one is minted. */
    TERMINAL,

    /** Only the database migration mints [ArtifactState.MIGRATION_PENDING]. */
    NOT_RE_ENTRANT,

    /** Expiry applies to staging artifacts only. */
    EXPIRY_NOT_APPLICABLE,

    NOT_ALLOWED
}
