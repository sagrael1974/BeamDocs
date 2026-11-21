package com.rafaelpaula.beamdocs.documents.data.local.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactIdFactory
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRecord
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.ArtifactStateMachine
import com.rafaelpaula.beamdocs.core.artifact.ArtifactTransitionRejection
import com.rafaelpaula.beamdocs.core.artifact.ArtifactTransitionResult
import com.rafaelpaula.beamdocs.core.artifact.RandomArtifactIdFactory
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import java.time.Clock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Room-backed [ArtifactRegistry]. It owns the IO dispatcher, as the contract requires: no caller
 * picks one and no member blocks a Compose scope.
 *
 * Nothing writes artifacts through this yet — slice 4B only has to make the registry exist and
 * resolve. Call sites move in 4C.
 */
@Singleton
class RoomArtifactRegistry internal constructor(
    private val dao: ArtifactRegistryDao,
    private val dispatchers: CoroutineDispatchers,
    private val idFactory: ArtifactIdFactory,
    private val clock: () -> Long
) : ArtifactRegistry {

    @Inject
    constructor(dao: ArtifactRegistryDao, dispatchers: CoroutineDispatchers, clock: Clock) : this(
        dao = dao,
        dispatchers = dispatchers,
        idFactory = RandomArtifactIdFactory,
        clock = clock::millis
    )

    override suspend fun mint(kind: ArtifactKind): ArtifactRef = withContext(dispatchers.io) {
        val id = idFactory.newId()
        val record = ArtifactRecord(
            ref = kind.refOf(id),
            state = ArtifactState.REGISTERED,
            storageKey = storageKeyOf(kind, id),
            updatedAtMillis = clock()
        )
        dao.insert(record.toEntity())
        record.ref
    }

    override suspend fun recordOf(ref: ArtifactRef): ArtifactRecord? = withContext(dispatchers.io) {
        dao.getById(ref.id.value)?.toRecordOrNull()?.takeIf { it.ref.kind == ref.kind }
    }

    override suspend fun stateOf(ref: ArtifactRef): ArtifactState? = recordOf(ref)?.state

    override suspend fun updateState(
        ref: ArtifactRef,
        to: ArtifactState
    ): ArtifactTransitionResult = withContext(dispatchers.io) {
        applyStateUpdate(ref, to)
    }

    /**
     * [updateState] without the dispatcher hop, for a caller already inside a Room transaction.
     *
     * Everywhere else this class owns the IO dispatcher, as the registry contract requires. Inside
     * `withTransaction` that same hop is the bug: it leaves the transaction's own dispatcher and the
     * write loses its binding to the transaction. So the hop is dropped here and only here, and the
     * caller is responsible for already being on the transaction. The decision is unchanged —
     * `ArtifactStateMachine` still makes it, and the compare-and-set still guards the source state.
     */
    internal suspend fun updateStateWithinTransaction(
        ref: ArtifactRef,
        to: ArtifactState
    ): ArtifactTransitionResult = applyStateUpdate(ref, to)

    private suspend fun applyStateUpdate(
        ref: ArtifactRef,
        to: ArtifactState
    ): ArtifactTransitionResult = applyTransition(ref, to) { record, target, now ->
        dao.updateState(
            artifactId = ref.id.value,
            fromState = record.state.name,
            toState = target.name,
            updatedAt = now
        )
    }

    override suspend fun refsIn(
        state: ArtifactState,
        kind: ArtifactKind?,
        limit: Int
    ): List<ArtifactRef> = withContext(dispatchers.io) {
        if (limit <= 0) return@withContext emptyList()
        dao.inState(state = state.name, kind = kind?.token, limit = limit)
            .mapNotNull { it.toRecordOrNull()?.ref }
    }

    override suspend fun pruneRetired(olderThanMillis: Long): Int = withContext(dispatchers.io) {
        dao.pruneRetired(RETIRED_STATES, olderThanMillis)
    }

    /**
     * The state machine decides, the compare-and-set applies. A row someone else moved in between
     * fails the `WHERE state = :fromState` guard and is reported as rejected rather than overwritten.
     */
    private suspend fun applyTransition(
        ref: ArtifactRef,
        to: ArtifactState,
        write: suspend (ArtifactRecord, ArtifactState, Long) -> Int
    ): ArtifactTransitionResult {
        val record = dao.getById(ref.id.value)?.toRecordOrNull()
            ?: return ArtifactTransitionResult.Rejected(ArtifactTransitionRejection.NOT_ALLOWED)
        if (record.ref.kind != ref.kind) {
            return ArtifactTransitionResult.Rejected(ArtifactTransitionRejection.NOT_ALLOWED)
        }

        return when (val decision = ArtifactStateMachine.transition(record.state, to, ref.kind)) {
            is ArtifactTransitionResult.Applied ->
                if (write(record, decision.state, clock()) > 0) {
                    decision
                } else {
                    ArtifactTransitionResult.Rejected(ArtifactTransitionRejection.NOT_ALLOWED)
                }
            else -> decision
        }
    }

    private companion object {
        fun storageKeyOf(
            kind: ArtifactKind,
            id: com.rafaelpaula.beamdocs.core.artifact.ArtifactId
        ): String = ArtifactStorageKeys.of(kind, id)

        val RETIRED_STATES = listOf(ArtifactState.DELETED.name, ArtifactState.EXPIRED.name)
    }
}
