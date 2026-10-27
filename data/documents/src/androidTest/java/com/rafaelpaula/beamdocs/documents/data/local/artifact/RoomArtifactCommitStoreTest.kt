package com.rafaelpaula.beamdocs.documents.data.local.artifact

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactIdFactory
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The half of the commit that only SQLite can prove: that the reservation is one transaction and
 * that the owning row and the journal rows close in another.
 *
 * `DocumentArtifactCommitterTest` pins the ordering and the rollback policy against a hand-built
 * database, but a fake cannot demonstrate that a declined row takes a real `INSERT` down with it.
 * Every case here therefore writes an actual document row inside `writeRow` and then asks the
 * database what survived.
 */
@RunWith(AndroidJUnit4::class)
class RoomArtifactCommitStoreTest {

    private lateinit var database: AppDatabase
    private lateinit var store: RoomArtifactCommitStore

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        store = commitStore(SequentialArtifactIds())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun reservationWritesRegistryRowsAndJournalRowsTogether() = runBlocking {
        val reserved = store.reserve(
            INTENT,
            listOf(ArtifactKind.DOCUMENT_PDF, ArtifactKind.DOCUMENT_THUMBNAIL)
        )

        assertEquals(2, reserved.size)
        reserved.forEach { artifact ->
            val row = database.artifactRegistryDao().getById(artifact.ref.id.value)
            assertNotNull(row)
            assertEquals(ArtifactState.REGISTERED.name, row?.state)
            assertEquals(artifact.storageKey, row?.storageKey)
        }
        assertEquals(2, database.artifactCommitJournalDao().openCount())
    }

    /**
     * A duplicate id makes the second registry insert abort. If the reservation were not one
     * transaction, the first artifact would survive as a ref nothing can ever finish committing.
     */
    @Test
    fun aReservationThatAbortsHalfwayLeavesNothingBehind() = runBlocking {
        val store = commitStore(ArtifactIdFactory { ArtifactId(FIXED_ID) })

        val failure = runCatching {
            store.reserve(INTENT, listOf(ArtifactKind.DOCUMENT_PDF, ArtifactKind.DOCUMENT_THUMBNAIL))
        }.exceptionOrNull()

        assertNotNull("a duplicate artifact id must abort the reservation", failure)
        assertNull(database.artifactRegistryDao().getById(FIXED_ID))
        assertEquals(0, database.artifactCommitJournalDao().openCount())
    }

    @Test
    fun aWrittenRowClosesTheJournalInTheSameTransaction() = runBlocking {
        val reserved = store.reserve(INTENT, listOf(ArtifactKind.DOCUMENT_PDF))

        val documentId = store.commitRow(INTENT, reserved.size) {
            database.documentsDao().insert(document(reserved.first().ref.id.value))
        }

        assertEquals(1L, documentId)
        assertEquals(0, database.artifactCommitJournalDao().openCount())
        assertEquals(1, database.documentsDao().getCommittedCount())
    }

    @Test
    fun aRowWithoutNewArtifactsIsWritten() = runBlocking {
        val documentId = store.commitRow(INTENT, 0) {
            database.documentsDao().insert(document(FIXED_ID))
        }

        assertEquals(1L, documentId)
        assertEquals(1, database.documentsDao().getCommittedCount())
    }

    /** The inner join must read a vanished registry row as missing, not as "no forbidden state". */
    @Test
    fun aReservedRefWhoseRegistryRowIsGoneRefusesTheRow() = runBlocking {
        val reserved = store.reserve(INTENT, listOf(ArtifactKind.DOCUMENT_PDF))
        database.openHelper.writableDatabase.execSQL(
            "DELETE FROM artifact_registry WHERE artifactId = ?",
            arrayOf(reserved.single().ref.id.value)
        )

        val failure = runCatching {
            store.commitRow(INTENT, reserved.size) {
                database.documentsDao().insert(document(reserved.single().ref.id.value))
            }
        }.exceptionOrNull()

        assertTrue(failure is IllegalStateException)
        assertEquals(0, database.documentsDao().getCommittedCount())
        assertEquals(1, database.artifactCommitJournalDao().openCount())
    }

    @Test
    fun oneClaimedRefAmongSeveralRefusesTheRow() = runBlocking {
        val reserved = store.reserve(
            INTENT,
            listOf(ArtifactKind.DOCUMENT_PDF, ArtifactKind.DOCUMENT_THUMBNAIL)
        )
        assertEquals(
            1,
            database.artifactRegistryDao().updateState(
                artifactId = reserved.last().ref.id.value,
                fromState = ArtifactState.REGISTERED.name,
                toState = ArtifactState.DELETED.name,
                updatedAt = NOW
            )
        )

        val failure = runCatching {
            store.commitRow(INTENT, reserved.size) {
                database.documentsDao().insert(document(reserved.first().ref.id.value))
            }
        }.exceptionOrNull()

        assertTrue(failure is IllegalStateException)
        assertEquals(0, database.documentsDao().getCommittedCount())
        assertEquals(2, database.artifactCommitJournalDao().openCount())
    }

    @Test
    fun aDeclinedRowWithoutNewArtifactsStillRollsBackItsInsert() = runBlocking {
        val documentId = store.commitRow<Long>(INTENT, 0) {
            database.documentsDao().insert(document(FIXED_ID))
            null
        }
        assertNull(documentId)
        assertEquals(0, database.documentsDao().getCommittedCount())
        assertEquals(0, database.artifactCommitJournalDao().openCount())
    }

    @Test
    fun aDeclinedRowRollsBackItsInsertAndKeepsTheJournal() = runBlocking {
        val reserved = store.reserve(INTENT, listOf(ArtifactKind.DOCUMENT_PDF))

        val documentId = store.commitRow<Long>(INTENT, reserved.size) {
            database.documentsDao().insert(document(reserved.first().ref.id.value))
            null
        }

        assertNull(documentId)
        assertEquals(0, database.documentsDao().getCommittedCount())
        assertEquals(
            "the journal must outlive a row that was never written",
            1,
            database.artifactCommitJournalDao().openCount()
        )
    }

    @Test
    fun aThrowingRowRollsBackItsInsertAndKeepsTheJournal() = runBlocking {
        val reserved = store.reserve(INTENT, listOf(ArtifactKind.DOCUMENT_PDF))

        val failure = runCatching {
            store.commitRow<Long>(INTENT, reserved.size) {
                database.documentsDao().insert(document(reserved.first().ref.id.value))
                throw IllegalStateException("owner write failed")
            }
        }.exceptionOrNull()

        assertTrue(failure is IllegalStateException)
        assertEquals(0, database.documentsDao().getCommittedCount())
        assertEquals(1, database.artifactCommitJournalDao().openCount())
    }

    private fun commitStore(idFactory: ArtifactIdFactory) = RoomArtifactCommitStore(
        database = database,
        registryDao = database.artifactRegistryDao(),
        journalDao = database.artifactCommitJournalDao(),
        idFactory = idFactory,
        clock = { NOW }
    )

    private fun document(pdfArtifactId: String) = DocumentEntity(
        fileName = "Invoice - A4.pdf",
        fileUri = "${ArtifactKind.DOCUMENT_PDF.token}:$pdfArtifactId",
        thumbnailUri = null,
        createdAt = NOW,
        pageCount = 1,
        isPending = false
    )

    private class SequentialArtifactIds : ArtifactIdFactory {
        private var minted = 0
        override fun newId(): ArtifactId =
            ArtifactId("00000000-0000-4000-8000-%012d".format(++minted))
    }

    private companion object {
        const val INTENT = "intent-1"
        const val NOW = 1_000L
        const val FIXED_ID = "00000000-0000-4000-8000-000000000009"
    }
}
