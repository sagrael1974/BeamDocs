package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactClaimOutcome
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactRetireOutcome
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OpenCommitIntent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/**
 * Registry, commit journal and owner columns as one hand-built database.
 *
 * They live together because the commit's whole point is that they move together: a test that could
 * assert on the registry without the journal would pass on exactly the states recovery cannot read.
 * It plays both roles for the same reason the production code has two boundaries over one database —
 * `DocumentArtifactCommitter` writes through [ArtifactCommitStore], and the rollback it delegates to
 * reads through [ArtifactCommitJournalStore].
 *
 * [commitRow] emulates the transaction it stands for: a declined or throwing row leaves the owner
 * columns and the journal exactly as it found them, and a caller cancelled during the commit still
 * sees the cancellation after the row is written, as it does through Room — even from inside
 * `NonCancellable`, because Room's transaction coroutine is a child of the caller's.
 */
internal class FakeArtifactCommitDatabase(private val clock: () -> Long = { NOW }) :
    ArtifactCommitStore, ArtifactCommitJournalStore {

    /** The live commits of the process this database stands for: its committer and recovery share them. */
    val liveIntents = LiveCommitIntents()

    val ownerColumns = mutableSetOf<String>()
    private val registry = linkedMapOf<String, ArtifactState>()
    private val journal = mutableListOf<OpenCommitIntent>()
    private var minted = 0
    var reserveFailure: Exception? = null

    /** How many times anything tried to take an artifact back, owned or not. */
    var claims = 0
        private set

    /** Runs after a reservation was minted and journalled, before the committer sees it. */
    var afterReserve: (suspend () -> Unit)? = null

    /** Runs at the start of every claim: a test can suspend there, or fail a claim. */
    var beforeClaim: (suspend (artifactId: String) -> Unit)? = null

    fun states(): List<ArtifactState> = registry.values.toList()

    fun openIntents(): List<String> = journal.map { it.artifactId }

    /** The open journal rows themselves, readable from a synchronous hook. */
    fun openJournal(): List<OpenCommitIntent> = journal.toList()

    fun stateOf(artifactId: String): ArtifactState? = registry[artifactId]

    fun writeOwningRow(pdfRef: String, thumbnailRef: String?) {
        ownerColumns += pdfRef
        thumbnailRef?.let { ownerColumns += it }
    }

    override suspend fun reserve(
        intentId: String,
        kinds: List<ArtifactKind>
    ): List<ReservedArtifact> {
        reserveFailure?.let { throw it }
        val reservedAt = clock()
        val reserved = kinds.map { kind ->
            val id = nextId()
            val storageKey = "${kind.token}-${id.value}"
            registry[id.value] = ArtifactState.REGISTERED
            journal += OpenCommitIntent(
                intentId = intentId,
                artifactId = id.value,
                kind = kind.token,
                storageKey = storageKey,
                createdAt = reservedAt
            )
            ReservedArtifact(kind.refOf(id), storageKey, reservedAt)
        }
        afterReserve?.invoke()
        return reserved
    }

    /**
     * What `RoomArtifactRetirementJournal` writes inside an owner's transaction: one journal row per
     * typed artifact and the registry moved to `DELETED`, so a later recovery pass can finish it.
     */
    fun journalRetirement(intentId: String, artifacts: List<TypedArtifactDeletion>) {
        artifacts.forEach { artifact ->
            journal += OpenCommitIntent(
                intentId = intentId,
                artifactId = artifact.ref.id.value,
                kind = artifact.ref.kind.token,
                storageKey = artifact.storageKey,
                createdAt = clock()
            )
            registry[artifact.ref.id.value] = ArtifactState.DELETED
        }
    }

    override suspend fun <T : Any> commitRow(
        intentId: String,
        artifacts: Int,
        writeRow: suspend () -> T?
    ): T? {
        // Room 2.6 runs the transaction in a `runBlocking` that is a child of the calling coroutine
        // and finishes just after it handed the result over. When the caller gets there first,
        // `withContext` waits for that child and then resumes the caller cancellably, so a cancelled
        // caller receives the exception instead of the result, `NonCancellable` or not. This child
        // reproduces that order every time; on A065 it was about one run in eight.
        CoroutineScope(currentCoroutineContext()).launch { }
        val ownIntent = journal.filter { it.intentId == intentId }
        check(ownIntent.count { registry[it.artifactId] == ArtifactState.REGISTERED } == artifacts) {
            "A reserved artifact was claimed before the owning row was written."
        }
        val ownersBefore = ownerColumns.toSet()
        val written = try {
            writeRow()
        } catch (failure: Throwable) {
            rollBackTo(ownersBefore)
            throw failure
        }
        if (written == null) {
            rollBackTo(ownersBefore)
            return null
        }
        check(journal.count { it.intentId == intentId } == artifacts) {
            "Commit journal was closed before the owning row was written."
        }
        journal.removeAll { it.intentId == intentId }
        // Room's `withTransaction` returns through `withContext`: a caller cancelled while the
        // transaction committed gets a `CancellationException` for a row that is already written.
        currentCoroutineContext().ensureActive()
        return written
    }

    override suspend fun due(dueBefore: Long, limit: Int, liveIntentIds: Set<String>): List<OpenCommitIntent> =
        journal.filter { it.createdAt <= dueBefore && it.intentId !in liveIntentIds }
            .sortedBy { it.createdAt }
            .take(limit)

    override suspend fun deferredCount(dueBefore: Long, liveIntentIds: Set<String>): Int =
        journal.count { it.createdAt > dueBefore || it.intentId in liveIntentIds }

    override suspend fun openCount(): Int = journal.size

    override suspend fun claim(
        artifactId: String,
        encodedRef: String,
        updatedAt: Long
    ): ArtifactClaimOutcome {
        claims++
        beforeClaim?.invoke(artifactId)
        if (encodedRef in ownerColumns) return ArtifactClaimOutcome.OWNED
        return when (registry[artifactId]) {
            ArtifactState.REGISTERED -> {
                registry[artifactId] = ArtifactState.DELETED
                ArtifactClaimOutcome.CLAIMED
            }
            null, ArtifactState.DELETED -> ArtifactClaimOutcome.ALREADY_RETIRED
            else -> ArtifactClaimOutcome.STILL_LIVE
        }
    }

    override suspend fun retireUndecodable(artifactId: String, updatedAt: Long): ArtifactRetireOutcome =
        throw AssertionError("A commit journals only refs it minted itself.")

    override suspend fun close(intentId: String, artifactId: String) {
        journal.removeAll { it.intentId == intentId && it.artifactId == artifactId }
    }

    private fun rollBackTo(owners: Set<String>) {
        ownerColumns.clear()
        ownerColumns += owners
    }

    private fun nextId(): ArtifactId =
        ArtifactId("00000000-0000-4000-8000-%012d".format(++minted))

    companion object {
        const val NOW = 1_000L
    }
}
