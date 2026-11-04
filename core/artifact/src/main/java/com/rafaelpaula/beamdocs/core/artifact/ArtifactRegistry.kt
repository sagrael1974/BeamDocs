package com.rafaelpaula.beamdocs.core.artifact

/**
 * Maps an [ArtifactRef] to its lifecycle state. It does not resolve storage locations; that is
 * `DocumentArtifactStore` in :core:storage. No method returns, accepts or logs a path, a file name or a SAF URI.
 *
 * **Dispatcher.** Every member is `suspend` and every implementation switches to the
 * repository-owned IO dispatcher itself. Callers never pick one, and no member may be called in a
 * way that blocks a Compose scope.
 *
 * **Contract for implementations.**
 * - A ref is never reused, including after [ArtifactState.DELETED]. Restore mints a new ref rather
 *   than reviving a deleted one.
 * - [stateOf] never verifies availability inline. A [ArtifactState.REGISTERED] ref is returned as
 *   registered and verification is scheduled; the read does not block on `stat()`.
 * - Transitions go through [ArtifactStateMachine]; a rejected transition leaves the row unchanged.
 */
interface ArtifactRegistry {

    /**
     * Mints a ref for a newly created artifact in state [ArtifactState.REGISTERED].
     */
    suspend fun mint(kind: ArtifactKind): ArtifactRef

    suspend fun recordOf(ref: ArtifactRef): ArtifactRecord?

    suspend fun stateOf(ref: ArtifactRef): ArtifactState?

    /**
     * Requests a state change. Verification results, expiry and deletion all arrive here.
     */
    suspend fun updateState(ref: ArtifactRef, to: ArtifactState): ArtifactTransitionResult

    suspend fun refsIn(state: ArtifactState, kind: ArtifactKind? = null, limit: Int): List<ArtifactRef>

    /**
     * Prunes [ArtifactState.DELETED] and [ArtifactState.EXPIRED] rows older than the retention
     * window, so the registry does not grow without bound. Returns the number of rows removed.
     */
    suspend fun pruneRetired(olderThanMillis: Long): Int
}
