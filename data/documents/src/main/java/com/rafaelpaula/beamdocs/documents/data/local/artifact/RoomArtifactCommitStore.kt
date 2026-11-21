package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.withTransaction
import com.rafaelpaula.beamdocs.core.artifact.ArtifactIdFactory
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRecord
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.RandomArtifactIdFactory
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactCommitStore
import com.rafaelpaula.beamdocs.documents.data.artifact.ReservedArtifact
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Room transaction adapter for `DocumentArtifactCommitter`. It holds no policy, only the two
 * transactions the commit depends on being atomic.
 *
 * The reservation deliberately does not go through `ArtifactRegistry.mint`:
 * `mint` cannot journal what it is about to create, because the journal needs the artifact id and
 * the storage key that `mint` only produces at the end. Doing both here, in one transaction, is what
 * closes the window in which an interrupted commit owns artifacts nothing can name. The storage key
 * comes from [ArtifactStorageKeys], so a reserved ref resolves exactly like a minted one.
 */
@Singleton
class RoomArtifactCommitStore internal constructor(
    private val database: AppDatabase,
    private val registryDao: ArtifactRegistryDao,
    private val journalDao: ArtifactCommitJournalDao,
    private val idFactory: ArtifactIdFactory,
    private val clock: () -> Long
) : ArtifactCommitStore {

    @Inject
    constructor(
        database: AppDatabase,
        registryDao: ArtifactRegistryDao,
        journalDao: ArtifactCommitJournalDao,
        clock: Clock
    ) : this(
        database = database,
        registryDao = registryDao,
        journalDao = journalDao,
        idFactory = RandomArtifactIdFactory,
        clock = clock::millis
    )

    override suspend fun reserve(
        intentId: String,
        kinds: List<ArtifactKind>
    ): List<ReservedArtifact> = database.withTransaction {
        val reservedAt = clock()
        kinds.map { kind ->
            val id = idFactory.newId()
            val storageKey = ArtifactStorageKeys.of(kind, id)
            registryDao.insert(
                ArtifactRecord(
                    ref = kind.refOf(id),
                    state = ArtifactState.REGISTERED,
                    storageKey = storageKey,
                    updatedAtMillis = reservedAt
                ).toEntity()
            )
            journalDao.insert(
                ArtifactCommitJournalEntity(
                    intentId = intentId,
                    artifactId = id.value,
                    kind = kind.token,
                    storageKey = storageKey,
                    createdAt = reservedAt
                )
            )
            ReservedArtifact(ref = kind.refOf(id), storageKey = storageKey, createdAt = reservedAt)
        }
    }

    /**
     * The journal rows close in the same transaction as the owning row, so the two states a crash
     * can leave behind are the only two recovery knows how to read: the row exists and the journal
     * is empty, or neither happened.
     *
     * Both counts are checked rather than assumed. Fewer `REGISTERED` refs than this commit reserved
     * means recovery claimed one ([ArtifactCommitJournalStore.claim]) and is about to delete its
     * file; closing fewer journal rows means something already swept them. Either way the document
     * must not be written against artifacts that are going or gone. The claim takes the other side
     * of the same lock, so exactly one of the two wins.
     */
    override suspend fun <T : Any> commitRow(
        intentId: String,
        artifacts: Int,
        writeRow: suspend () -> T?
    ): T? = try {
        database.withTransaction {
            check(journalDao.registeredCount(intentId) == artifacts) {
                "A reserved artifact was claimed before the owning row was written."
            }
            val written = writeRow() ?: throw RowDeclined
            check(journalDao.deleteIntent(intentId) == artifacts) {
                "Commit journal was closed before the owning row was written."
            }
            written
        }
    } catch (_: RowDeclined) {
        null
    }

    /**
     * A caller returning `null` is not an error, but SQLite only rolls a transaction back when one
     * escapes — so "do not write this row" has to travel as a throw and be unwrapped here. It is
     * private and caught immediately, so it is never observable outside this class.
     */
    private object RowDeclined : RuntimeException("Owning row declined.") {
        private fun readResolve(): Any = RowDeclined
        override fun fillInStackTrace(): Throwable = this
    }
}
