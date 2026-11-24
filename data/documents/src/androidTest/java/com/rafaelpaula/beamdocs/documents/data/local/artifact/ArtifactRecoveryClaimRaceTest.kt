package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.RandomArtifactIdFactory
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.AndroidKeystoreDocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.documents.data.artifact.LiveCommitIntents
import com.rafaelpaula.beamdocs.documents.data.artifact.ReservedArtifact
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import java.io.File
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * C0.4 on real Room: recovery and a commit race for the same reserved ref, and exactly one wins.
 *
 * Each order is forced by a hook on the journal boundary, never by a delay. The commit runs
 * between two steps of the recovery pass — after it read the journal, or after its claim committed
 * — so the test controls which transaction comes first. The claim itself is one transaction, so
 * there is no point inside it at which a commit could interleave; that is what the fix is.
 */
@RunWith(AndroidJUnit4::class)
class ArtifactRecoveryClaimRaceTest {

    private lateinit var database: AppDatabase
    private lateinit var pdfFileManager: PdfFileManager
    private lateinit var documentStore: EncryptedSecureDocumentStore
    private lateinit var commitStore: RoomArtifactCommitStore
    private lateinit var journalStore: RoomArtifactCommitJournalStore
    private val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        pdfFileManager = PdfFileManager(context, clock = SystemDefaultZoneClock)
        documentStore = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = pdfFileManager,
            cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider()),
            monotonic = TimeSource.Monotonic,
            clock = SystemDefaultZoneClock
        )
        commitStore = RoomArtifactCommitStore(
            database = database,
            registryDao = database.artifactRegistryDao(),
            journalDao = database.artifactCommitJournalDao(),
            idFactory = RandomArtifactIdFactory,
            clock = System::currentTimeMillis
        )
        journalStore = RoomArtifactCommitJournalStore(
            database = database,
            journalDao = database.artifactCommitJournalDao(),
            registryDao = database.artifactRegistryDao(),
            ownerReferences = database.artifactOwnerReferenceDao()
        )
    }

    @After
    fun tearDown() {
        database.close()
        createdFiles.forEach(File::delete)
    }

    @Test
    fun aCommitThatLandsBeforeTheClaimKeepsItsFile() = runBlocking {
        val reserved = reserveWithFile()
        val hooked = HookedJournal(journalStore)
        hooked.afterDue = { commit(reserved) }

        val result = recovery(hooked).recover()

        assertEquals(1, result.recovered)
        assertTrue("the committed document's file must survive", fileOf(reserved).exists())
        assertEquals(ArtifactState.REGISTERED.name, stateOf(reserved))
        assertEquals(1, database.documentsDao().getCommittedCount())
        assertEquals(0, database.artifactCommitJournalDao().openCount())
    }

    @Test
    fun aClaimThatLandsBeforeTheCommitRefusesTheCommit() = runBlocking {
        val reserved = reserveWithFile()
        val hooked = HookedJournal(journalStore)
        var commitFailure: Throwable? = null
        hooked.afterClaim = { commitFailure = runCatching { commit(reserved) }.exceptionOrNull() }

        val result = recovery(hooked).recover()

        assertTrue("the commit must lose to the claim, was $commitFailure", commitFailure is IllegalStateException)
        assertEquals(0, database.documentsDao().getCommittedCount())
        assertEquals(1, result.recovered)
        assertFalse(fileOf(reserved).exists())
        assertEquals(ArtifactState.DELETED.name, stateOf(reserved))
        assertEquals(0, database.artifactCommitJournalDao().openCount())
    }

    @Test
    fun aRestartBetweenTheClaimAndTheFileDeletionIsFinishedByTheNextPass() = runBlocking {
        val reserved = reserveWithFile()
        assertEquals(ArtifactClaimOutcome.CLAIMED, journalStore.claim(reserved))

        // The process dies here: the claim committed, the file and the journal row are still there.
        assertTrue(fileOf(reserved).exists())
        assertEquals(1, database.artifactCommitJournalDao().openCount())
        assertTrue(runCatching { commit(reserved) }.exceptionOrNull() is IllegalStateException)

        val result = recovery(journalStore).recover()

        assertEquals(1, result.recovered)
        assertFalse(fileOf(reserved).exists())
        assertEquals(ArtifactState.DELETED.name, stateOf(reserved))
        assertEquals(0, database.artifactCommitJournalDao().openCount())
    }

    @Test
    fun anOwnerIsSeenBeforeAnAlreadyRetiredRef() = runBlocking {
        val reserved = reserveWithFile()
        database.documentsDao().insert(document(reserved))
        database.artifactRegistryDao().updateState(
            artifactId = reserved.ref.id.value,
            fromState = ArtifactState.REGISTERED.name,
            toState = ArtifactState.DELETED.name,
            updatedAt = System.currentTimeMillis()
        )

        assertEquals(ArtifactClaimOutcome.OWNED, journalStore.claim(reserved))
        assertTrue(fileOf(reserved).exists())
    }

    private val createdFiles = mutableListOf<File>()

    private suspend fun reserveWithFile(): ReservedArtifact {
        val reserved = commitStore.reserve(INTENT, listOf(ArtifactKind.DOCUMENT_PDF)).single()
        val file = fileOf(reserved)
        file.parentFile?.mkdirs()
        file.writeBytes(byteArrayOf(1, 2, 3))
        createdFiles += file
        return reserved
    }

    private suspend fun commit(reserved: ReservedArtifact): Long? =
        commitStore.commitRow(INTENT, 1) { database.documentsDao().insert(document(reserved)) }

    private suspend fun RoomArtifactCommitJournalStore.claim(reserved: ReservedArtifact) =
        claim(reserved.ref.id.value, ArtifactRefCodec.encode(reserved.ref), System.currentTimeMillis())

    private fun fileOf(reserved: ReservedArtifact): File =
        File(requireNotNull(documentStore.artifactPath(reserved.storageKey, reserved.ref.kind)))

    private suspend fun stateOf(reserved: ReservedArtifact): String? =
        database.artifactRegistryDao().getById(reserved.ref.id.value)?.state

    private fun recovery(journal: ArtifactCommitJournalStore) = ArtifactCommitJournalRecovery(
        liveIntents = LiveCommitIntents(),
        journal = journal,
        documentStore = documentStore,
        dispatchers = dispatchers,
        clock = System::currentTimeMillis,
        graceWindowMillis = 0L
    )

    private fun document(reserved: ReservedArtifact) = DocumentEntity(
        fileName = "Invoice - A4.pdf",
        fileUri = ArtifactRefCodec.encode(reserved.ref),
        thumbnailUri = null,
        createdAt = 1L,
        pageCount = 1,
        isPending = false
    )

    /** The real Room journal with a hook after the step the race needs to land behind. */
    private class HookedJournal(
        private val delegate: ArtifactCommitJournalStore
    ) : ArtifactCommitJournalStore by delegate {
        var afterDue: suspend () -> Unit = {}
        var afterClaim: suspend () -> Unit = {}

        override suspend fun due(dueBefore: Long, limit: Int, liveIntentIds: Set<String>): List<OpenCommitIntent> =
            delegate.due(dueBefore, limit, liveIntentIds).also { afterDue() }

        override suspend fun claim(
            artifactId: String,
            encodedRef: String,
            updatedAt: Long
        ): ArtifactClaimOutcome = delegate.claim(artifactId, encodedRef, updatedAt).also { afterClaim() }
    }

    private companion object {
        const val INTENT = "intent-race"
    }
}
