package com.rafaelpaula.beamdocs.documents.data.artifact

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.AndroidKeystoreDocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactStoragePathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactRefs
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RegistryPendingScanArtifactAccess
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitJournalStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactRegistry
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentArtifactStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentDeletionSnapshotReader
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentDeletionStore
import com.rafaelpaula.beamdocs.documents.data.repository.PendingScanSessionRepositoryImpl
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy
import java.util.UUID
import java.util.concurrent.Executor
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * SEC2a: a pending scan session owns its thumbnail only while it names no document.
 *
 * Builds before SEC2a copied the adopted thumbnail ref into `pending_scan_sessions.thumbnailRef`
 * as well as `documents.thumbnailUri`. The owner check counted the session column, so deleting the
 * document while its session was still kept closed the journal row and left the encrypted file
 * behind, with nothing naming it. These tests write that old-shape pair by hand and ask the disk,
 * not the registry, what is left. Everything runs on real Room and the real encrypted store with
 * synthetic bytes; nothing touches the app's own storage.
 */
@RunWith(AndroidJUnit4::class)
class FinalizedSessionThumbnailOwnershipAndroidTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var documentStore: EncryptedSecureDocumentStore
    private lateinit var registry: RoomArtifactRegistry
    private lateinit var sessions: PendingScanSessionRepositoryImpl
    private lateinit var coordinator: DocumentDeletionCoordinator
    private val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
    private val written = mutableListOf<File>()

    /** The caller to cancel when the deletion transaction ends, after every write. */
    @Volatile private var cancelAtEnd: Job? = null
    @Volatile private var insideDeletion = false

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryCallback(
                { sql, _ ->
                    if (insideDeletion && sql.startsWith("END TRANSACTION")) {
                        insideDeletion = false
                        cancelAtEnd?.cancel()
                    }
                },
                Executor { it.run() }
            )
            .build()
        documentStore = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = PdfFileManager(context, clock = SystemDefaultZoneClock),
            cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider()),
            monotonic = TimeSource.Monotonic,
            clock = SystemDefaultZoneClock
        )
        registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers, clock = SystemDefaultZoneClock)
        val locators = LegacyArtifactLocatorResolver()
        val storagePaths = ArtifactStoragePathResolver(registry, documentStore)
        sessions = PendingScanSessionRepositoryImpl(
            dao = database.pendingScanSessionDao(),
            documentsDao = database.documentsDao(),
            artifacts = RegistryPendingScanArtifactAccess(
                registry = registry,
                locators = locators,
                artifactPaths = DocumentArtifactPaths(locators, storagePaths),
                artifactRefs = DocumentArtifactRefs(locators = locators),
                artifactStore = RoomDocumentArtifactStore(
                    registry = registry,
                    paths = storagePaths,
                    documentStore = documentStore,
                    dispatchers = dispatchers
                ),
                documentStore = documentStore,
                dispatchers = dispatchers
            )
        )
        coordinator = coordinatorOn(documentStore)
    }

    @After
    fun tearDown() {
        database.close()
        written.forEach { it.delete() }
    }

    private fun recoveryOn(store: SecureDocumentStore) = ArtifactCommitJournalRecovery(
        liveIntents = LiveCommitIntents(),
        journal = RoomArtifactCommitJournalStore(
            database = database,
            journalDao = database.artifactCommitJournalDao(),
            registryDao = database.artifactRegistryDao(),
            ownerReferences = database.artifactOwnerReferenceDao()
        ),
        documentStore = store,
        dispatchers = dispatchers,
        clock = SystemDefaultZoneClock
    )

    /** The deletion store's clock runs inside the transaction, so it marks where the deletion is. */
    private fun coordinatorOn(store: SecureDocumentStore) = DocumentDeletionCoordinator(
        snapshots = RoomDocumentDeletionSnapshotReader(
            dao = database.documentsDao(),
            artifactDao = database.documentOcrArtifactDao(),
            locators = LegacyArtifactLocatorResolver(),
            registryDao = database.artifactRegistryDao()
        ),
        deletionStore = RoomDocumentDeletionStore(
            database = database,
            documentsDao = database.documentsDao(),
            registry = registry,
            journalDao = database.artifactCommitJournalDao(),
            clock = {
                insideDeletion = true
                NOW
            }
        ),
        journalRecovery = recoveryOn(store),
        documentStore = store,
        newIntentId = { UUID.randomUUID().toString() }
    )

    /**
     * The real store, except that a delete does nothing: the deletion tail stops before the file
     * goes, as if the process died there, and its journal row stays open for the recovery pass.
     */
    private fun storeWhoseTailDies(): SecureDocumentStore =
        Proxy.newProxyInstance(
            SecureDocumentStore::class.java.classLoader,
            arrayOf(SecureDocumentStore::class.java)
        ) { _, method, args ->
            if (method.name == "deleteArtifact") {
                false // the file stays, and the store answers by end state
            } else {
                try {
                    method.invoke(documentStore, *(args ?: emptyArray()))
                } catch (failure: InvocationTargetException) {
                    throw failure.targetException
                }
            }
        } as SecureDocumentStore

    /** S3: before SEC2a the recovery's claim answered OWNED, closed the row and kept the file. */
    @Test
    fun recoveryAfterAKilledDeletionTailRemovesTheOldShapeThumbnailFile() = runBlocking {
        val pair = givenOldShapePair()
        val thumbnailFile = pair.thumbnail.file()
        coordinatorOn(storeWhoseTailDies()).delete(pair.documentId)
        assertTrue("precondition: the killed tail left the file", thumbnailFile.exists())
        assertTrue(
            "precondition: the killed tail left its journal row open",
            database.artifactCommitJournalDao().openCount() >= 1
        )

        recoveryOn(documentStore).recover()

        assertFalse("recovery removed the thumbnail file", thumbnailFile.exists())
        assertEquals("recovery closed the journal", 0, database.artifactCommitJournalDao().openCount())
        assertEquals(ArtifactState.DELETED, registry.recordOf(pair.thumbnail.ref)?.state)
        assertTrue(
            "the kept session is not recovery's to remove",
            database.pendingScanSessionDao().getById(SESSION_ID) != null
        )
    }

    /** S4: the caller is cancelled as the deletion transaction ends; the tail still runs. */
    @Test
    fun aCancellationAsTheDeletionEndsStillRemovesTheOldShapeThumbnailFile() = runBlocking {
        val pair = givenOldShapePair()
        val thumbnailFile = pair.thumbnail.file()
        val caller = launch(Dispatchers.Default, start = CoroutineStart.LAZY) { coordinator.delete(pair.documentId) }
        cancelAtEnd = caller
        caller.start()
        caller.join()

        assertTrue("the cancellation still reaches the caller", caller.isCancelled)
        assertNull("the row is gone", database.documentsDao().getById(pair.documentId))
        assertFalse("the tail removed the thumbnail file", thumbnailFile.exists())
        assertEquals("the tail closed the journal", 0, database.artifactCommitJournalDao().openCount())
    }

    /** The PostScan discard order: DISCARDED, then the document, then the session. */
    @Test
    fun aDiscardedOldShapeSessionLeavesNoThumbnailFileBehind() = runBlocking {
        val pair = givenOldShapePair()
        val thumbnailFile = pair.thumbnail.file()
        assertTrue("precondition: the encrypted thumbnail is on disk", thumbnailFile.exists())

        database.pendingScanSessionDao().updateStatus(SESSION_ID, PendingScanSessionStatus.DISCARDED, null, NOW)
        coordinator.delete(pair.documentId)
        sessions.deleteSession(SESSION_ID)

        assertFalse("no file is left at the thumbnail's path", thumbnailFile.exists())
        assertFalse("the session's staged file goes too", pair.staged.file().exists())
        assertEquals(ArtifactState.DELETED, registry.recordOf(pair.staged.ref)?.state)
        assertEquals(ArtifactState.DELETED, registry.recordOf(pair.thumbnail.ref)?.state)
        assertEquals("no journal row waits", 0, database.artifactCommitJournalDao().openCount())
        assertNull(database.pendingScanSessionDao().getById(SESSION_ID))
    }

    /** Deleting the document within the session's retention day, before cleanup releases it. */
    @Test
    fun deletingTheDocumentWhileItsFinalizedSessionIsKeptRemovesTheThumbnailFile() = runBlocking {
        val pair = givenOldShapePair()
        val thumbnailFile = pair.thumbnail.file()
        assertTrue("precondition: the encrypted thumbnail is on disk", thumbnailFile.exists())

        coordinator.delete(pair.documentId)

        assertFalse("the deletion tail removed the thumbnail file", thumbnailFile.exists())
        assertEquals(0, database.artifactCommitJournalDao().openCount())

        assertEquals(1, sessions.cleanupExpiredSessions(LATER).deletedSessionCount)
        assertFalse(thumbnailFile.exists())
        assertFalse("the session's staged file goes with it", pair.staged.file().exists())
        assertNull(database.pendingScanSessionDao().getById(SESSION_ID))
    }

    /*
     * A2, regression guards: releasing a finalized session never takes its living document's
     * thumbnail, whichever shape the session row has. They were green before SEC2a too; the owner
     * rule itself is proved by the two deletion tests above and the DAO test below.
     */
    @Test
    fun deletingAnOldShapeFinalizedSessionKeepsItsLivingDocumentsThumbnail() =
        assertReleaseKeepsThumbnail(sessionNamesThumbnail = true) { sessions.deleteSession(SESSION_ID) }

    @Test
    fun deletingANewShapeFinalizedSessionKeepsItsLivingDocumentsThumbnail() =
        assertReleaseKeepsThumbnail(sessionNamesThumbnail = false) { sessions.deleteSession(SESSION_ID) }

    @Test
    fun expiryOfAnOldShapeFinalizedSessionKeepsItsLivingDocumentsThumbnail() =
        assertReleaseKeepsThumbnail(sessionNamesThumbnail = true) {
            assertEquals(1, sessions.cleanupExpiredSessions(LATER).deletedSessionCount)
        }

    @Test
    fun expiryOfANewShapeFinalizedSessionKeepsItsLivingDocumentsThumbnail() =
        assertReleaseKeepsThumbnail(sessionNamesThumbnail = false) {
            assertEquals(1, sessions.cleanupExpiredSessions(LATER).deletedSessionCount)
        }

    /** A4: the owner check still protects what a session does own. */
    @Test
    fun theOwnerCheckCountsAStagedPdfAndTheThumbnailOfAnUnclaimedSessionOnly() = runBlocking {
        val owners = database.artifactOwnerReferenceDao()
        val dao = database.pendingScanSessionDao()
        dao.upsert(session("unclaimed", STAGED_A, documentId = null, thumbnailRef = THUMB_A))
        dao.upsert(session("claimed", STAGED_B, documentId = 7L, thumbnailRef = THUMB_B))

        assertTrue("an unclaimed session's staged pdf", owners.pendingScanSessionsReference(STAGED_A))
        assertTrue("a claimed session's staged pdf", owners.pendingScanSessionsReference(STAGED_B))
        assertTrue("an unclaimed session's thumbnail", owners.pendingScanSessionsReference(THUMB_A))
        assertFalse(
            "a session that names a document does not own its thumbnail",
            owners.pendingScanSessionsReference(THUMB_B)
        )
        assertFalse(owners.pendingScanSessionsReference("tmb:unknown"))
    }

    private fun assertReleaseKeepsThumbnail(sessionNamesThumbnail: Boolean, release: suspend () -> Unit) =
        runBlocking {
            val pair = givenPair(sessionNamesThumbnail)
            val thumbnailFile = pair.thumbnail.file()

            release()

            assertTrue("the document's thumbnail file stays", thumbnailFile.exists())
            assertEquals(ArtifactState.REGISTERED, registry.recordOf(pair.thumbnail.ref)?.state)
            assertEquals(pair.thumbnail.locator, database.documentsDao().getById(pair.documentId)?.thumbnailUri)
            assertFalse("the session's staged file goes", pair.staged.file().exists())
            assertNull(database.pendingScanSessionDao().getById(SESSION_ID))
        }

    private suspend fun givenOldShapePair(): SavedScan = givenPair(sessionNamesThumbnail = true)

    /** An old-shape pair has the document's thumbnail ref in the session's column too. */
    private suspend fun givenPair(sessionNamesThumbnail: Boolean): SavedScan {
        val staged = storedArtifact(ArtifactKind.STAGED_PDF)
        val pdf = storedArtifact(ArtifactKind.DOCUMENT_PDF)
        val thumbnail = storedArtifact(ArtifactKind.DOCUMENT_THUMBNAIL)
        val documentId = database.documentsDao().insert(
            DocumentEntity(
                fileName = "Scan.pdf",
                fileUri = pdf.locator,
                thumbnailUri = thumbnail.locator,
                createdAt = OLD,
                pageCount = 1
            )
        )
        database.pendingScanSessionDao().upsert(
            session(
                SESSION_ID,
                staged.locator,
                documentId = documentId,
                thumbnailRef = thumbnail.locator.takeIf { sessionNamesThumbnail }
            )
        )
        return SavedScan(documentId, staged, thumbnail)
    }

    private class SavedScan(val documentId: Long, val staged: StoredArtifact, val thumbnail: StoredArtifact)

    private inner class StoredArtifact(val ref: ArtifactRef) {
        val locator: String = ArtifactRefCodec.encode(ref)

        suspend fun file(): File {
            val storageKey = requireNotNull(registry.recordOf(ref)?.storageKey)
            return File(requireNotNull(documentStore.artifactPath(storageKey, ref.kind)))
        }
    }

    private suspend fun storedArtifact(kind: ArtifactKind): StoredArtifact {
        val source = File(context.cacheDir, "sec2a-source-${kind.name}")
        source.writeBytes(ByteArray(64) { it.toByte() })
        val ref = registry.mint(kind)
        val storageKey = requireNotNull(registry.recordOf(ref)?.storageKey)
        assertEquals(
            SecureArtifactCopyResult.Created,
            documentStore.copyArtifactToStorageKey(source.absolutePath, storageKey, kind)
        )
        source.delete()
        return StoredArtifact(ref).also { written += it.file() }
    }

    private fun session(
        sessionId: String,
        stagedLocator: String,
        documentId: Long?,
        thumbnailRef: String?
    ) = PendingScanSessionEntity(
        sessionId = sessionId,
        sourceType = PendingScanSessionSourceType.SCAN,
        stagedPdfRef = stagedLocator,
        displayName = "Scan.pdf",
        pageCount = 1,
        requiresSignature = false,
        status = if (documentId == null) PendingScanSessionStatus.READY_FOR_REVIEW else PendingScanSessionStatus.FINALIZED,
        documentId = documentId,
        thumbnailRef = thumbnailRef,
        createdAt = OLD,
        updatedAt = OLD
    )

    private companion object {
        const val SESSION_ID = "sec2a-session"
        const val DAY = 24L * 60L * 60L * 1000L
        const val NOW = 2_000_000_000L
        const val OLD = NOW - DAY - 1L
        const val LATER = NOW + 2L * DAY
        const val STAGED_A = "spdf:00000000-0000-4000-8000-00000000000a"
        const val STAGED_B = "spdf:00000000-0000-4000-8000-00000000000b"
        const val THUMB_A = "tmb:00000000-0000-4000-8000-00000000000a"
        const val THUMB_B = "tmb:00000000-0000-4000-8000-00000000000b"
    }
}
