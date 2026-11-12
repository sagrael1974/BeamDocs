package com.rafaelpaula.beamdocs.backup.data.usecase

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactCommitStore
import com.rafaelpaula.beamdocs.documents.data.artifact.ReservedArtifact
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactClaimOutcome
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactRetireOutcome
import com.rafaelpaula.beamdocs.documents.data.local.artifact.OpenCommitIntent
import java.util.UUID

/**
 * The two commit transactions without Room. `reserve` mints and journals together; `commitRow`
 * closes the journal only when the row was written, so a declined or thrown row leaves the intent
 * open exactly as the real transaction rollback would.
 */
internal class FakeArtifactCommitStore : ArtifactCommitStore, ArtifactCommitJournalStore {

    private val open = mutableMapOf<String, MutableList<OpenCommitIntent>>()
    val retired = mutableListOf<String>()

    /** How many intents reserved refs; a restore refused before the commit leaves it at zero. */
    var reserveCalls = 0
        private set

    /** How many refs those intents reserved, across all of them. */
    var reservedArtifacts = 0
        private set

    override suspend fun reserve(
        intentId: String,
        kinds: List<ArtifactKind>
    ): List<ReservedArtifact> {
        reserveCalls += 1
        reservedArtifacts += kinds.size
        val reserved = kinds.map { kind ->
            val id = ArtifactId(UUID.randomUUID().toString())
            ReservedArtifact(
                ref = kind.refOf(id),
                storageKey = "${kind.token}-${id.value}",
                createdAt = NOW
            )
        }
        open[intentId] = reserved.mapTo(mutableListOf()) { artifact ->
            OpenCommitIntent(
                intentId = intentId,
                artifactId = artifact.ref.id.value,
                kind = artifact.ref.kind.token,
                storageKey = artifact.storageKey,
                createdAt = NOW
            )
        }
        return reserved
    }

    override suspend fun <T : Any> commitRow(
        intentId: String,
        artifacts: Int,
        writeRow: suspend () -> T?
    ): T? {
        val written = writeRow() ?: return null
        open -= intentId
        return written
    }

    override suspend fun due(dueBefore: Long, limit: Int): List<OpenCommitIntent> = emptyList()

    override suspend fun deferredCount(dueBefore: Long): Int = 0

    override suspend fun openCount(): Int = open.values.sumOf { it.size }

    override suspend fun claim(
        artifactId: String,
        encodedRef: String,
        updatedAt: Long
    ): ArtifactClaimOutcome {
        retired += artifactId
        return ArtifactClaimOutcome.CLAIMED
    }

    override suspend fun retireUndecodable(artifactId: String, updatedAt: Long): ArtifactRetireOutcome =
        throw AssertionError("A restore journals only refs it minted itself.")

    override suspend fun close(intentId: String, artifactId: String) {
        val artifacts = open[intentId] ?: return
        artifacts.removeAll { it.artifactId == artifactId }
        if (artifacts.isEmpty()) open -= intentId
    }

    fun openIntents(): List<String> = open.keys.toList()

    private companion object {
        const val NOW = 1_000L
    }
}
