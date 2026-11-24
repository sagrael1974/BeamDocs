package com.rafaelpaula.beamdocs.documents.data.artifact

import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The commit intents this process is still working on (SEC2h-b0).
 *
 * `DocumentArtifactCommitter` registers an intent before it reserves anything and unregisters it
 * only after its commit or its rollback has finished. `ArtifactCommitJournalRecovery` never claims a
 * journal row whose intent is registered here, whatever its age: a copy slower than the grace window
 * may still publish its file after a claim, and a process death between that publish and the
 * rollback would leave a file under a `DELETED` ref that nothing finds again.
 *
 * The registry is in memory on purpose. BeamDocs runs in one process and recovery runs in it, so a
 * journal row whose intent is not registered belongs to a process that died, and no copy of it can
 * still be running. A process death empties the registry together with every commit it tracked.
 *
 * A commit that hangs while the process lives therefore stays deferred for as long as it hangs; the
 * pass reports it as deferred work, and nothing claims a copy that may still publish.
 *
 * The committer and the recovery pass must share one instance; neither has a default for it.
 */
@Singleton
class LiveCommitIntents @Inject constructor() {
    // A count, not a set: an injected intent-id source in tests may repeat ids across commits.
    private val live = ConcurrentHashMap<String, Int>()

    fun register(intentId: String) {
        live.merge(intentId, 1, Int::plus)
    }

    fun unregister(intentId: String) {
        live.computeIfPresent(intentId) { _, count -> if (count > 1) count - 1 else null }
    }

    fun isLive(intentId: String): Boolean = live.containsKey(intentId)

    /** The intents live at this moment. A later registration is not in it. */
    fun snapshot(): Set<String> = live.keys.toSet()
}
