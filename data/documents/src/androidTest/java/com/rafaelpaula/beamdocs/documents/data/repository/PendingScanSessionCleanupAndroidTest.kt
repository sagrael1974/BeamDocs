package com.rafaelpaula.beamdocs.documents.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactOwnerType
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.AndroidKeystoreDocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactRegistryEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactStoragePathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactRefs
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.PendingScanArtifactAccess
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RegistryPendingScanArtifactAccess
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactRegistry
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentArtifactStore
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import java.io.File
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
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
 * What only real storage can show about session retention: that the claim's SQL compares what it
 * should on a real Room table, that a claimed session cannot be reopened, that an orphan's
 * encrypted staged file is really gone with its ref retired, that a living document's PDF and
 * thumbnail survive the release of its session, and how a pending ref and a legacy path behave since
 * D3 groups 1 and 2.
 */
@RunWith(AndroidJUnit4::class)
class PendingScanSessionCleanupAndroidTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var documentStore: EncryptedSecureDocumentStore
    private lateinit var registry: RoomArtifactRegistry
    private lateinit var repository: PendingScanSessionRepositoryImpl

    /** Paths whose deletion leaves the file behind; the store answers `false` for them. */
    private val undeletable = mutableSetOf<String>()

    /** Runs between the claim and the first file deletion of a cleanup release. */
    private var beforeRelease: (suspend () -> Unit)? = null

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        documentStore = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = PdfFileManager(context, clock = SystemDefaultZoneClock),
            cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider()),
            monotonic = TimeSource.Monotonic,
            clock = SystemDefaultZoneClock
        )
        val store = object : SecureDocumentStore by documentStore {
            override fun deleteArtifact(path: String): Boolean =
                if (path in undeletable) false else documentStore.deleteArtifact(path)
        }
        val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
        registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers, clock = SystemDefaultZoneClock)
        val locators = LegacyArtifactLocatorResolver()
        val storagePaths = ArtifactStoragePathResolver(registry, store)
        val artifacts = RegistryPendingScanArtifactAccess(
            registry = registry,
            locators = locators,
            artifactPaths = DocumentArtifactPaths(locators, storagePaths),
            artifactRefs = DocumentArtifactRefs(locators = locators),
            artifactStore = RoomDocumentArtifactStore(
                registry = registry,
                paths = storagePaths,
                documentStore = store,
                dispatchers = dispatchers
            ),
            documentStore = store,
            dispatchers = dispatchers
        )
        repository = PendingScanSessionRepositoryImpl(
            dao = database.pendingScanSessionDao(),
            documentsDao = database.documentsDao(),
            artifacts = object : PendingScanArtifactAccess by artifacts {
                override suspend fun releaseStagedPdf(sessionId: String, stored: String?): Boolean {
                    beforeRelease?.invoke()
                    return artifacts.releaseStagedPdf(sessionId, stored)
                }
            }
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun theClaimIsLostWhenTheSessionChangedSinceItWasRead() = runBlocking {
        val dao = database.pendingScanSessionDao()
        dao.upsert(session(SESSION_ID, "spdf:unused", PendingScanSessionStatus.FINALIZED, documentId = 1L))

        assertEquals("another updatedAt", 0, claim(seenUpdatedAt = OLD - 1L))
        assertEquals("another status", 0, claim(seenStatus = PendingScanSessionStatus.FINALIZING))
        assertEquals("another lease", 0, claim(seenLeaseUntil = OLD))

        dao.markActive(SESSION_ID, lastOpenedAt = NOW, activeLeaseUntil = NOW + LEASE)
        assertEquals("opened since the read", 0, claim())
        assertEquals(
            "a lease that is still running",
            0,
            claim(seenUpdatedAt = NOW, seenLeaseUntil = NOW + LEASE)
        )
        assertEquals(PendingScanSessionStatus.FINALIZED, dao.getById(SESSION_ID)?.status)

        assertEquals(
            "an expired lease, matching what was read",
            1,
            claim(seenUpdatedAt = NOW, seenLeaseUntil = NOW + LEASE, claimedAt = NOW + LEASE)
        )
        val claimed = dao.getById(SESSION_ID)
        assertEquals(PendingScanSessionStatus.DISCARDED, claimed?.status)
        assertNull(claimed?.activeLeaseUntil)
        assertEquals(NOW + LEASE, claimed?.updatedAt)
    }

    /** PostScan enters the session after cleanup won the claim, and its recovery writes a status. */
    @Test
    fun aSessionOpenedAfterTheClaimCannotBeRevived() = runBlocking {
        val staged = storedArtifact(ArtifactKind.STAGED_PDF)
        val dao = database.pendingScanSessionDao()
        dao.upsert(session(SESSION_ID, staged.locator, PendingScanSessionStatus.FINALIZED, documentId = 404L))
        beforeRelease = {
            dao.markActive(SESSION_ID, lastOpenedAt = NOW, activeLeaseUntil = NOW + LEASE)
            dao.updateStatus(SESSION_ID, PendingScanSessionStatus.FINALIZE_FAILED, "recovery_document_missing", NOW)
            val reopened = requireNotNull(dao.getById(SESSION_ID))
            assertEquals(PendingScanSessionStatus.DISCARDED, reopened.status)
            assertNull("no lease on a claimed session", reopened.activeLeaseUntil)
        }

        assertEquals(1, repository.cleanupExpiredSessions(NOW).deletedSessionCount)
        assertFalse(staged.file().exists())
        assertNull(dao.getById(SESSION_ID))
    }

    /**
     * D3 group 1: a staged ref whose registry row is still MIGRATION_PENDING has no storage key, so
     * cleanup names no file for it: it retires the ref and drops the session, and a file at the
     * place the 26 -> 27 escrow used to name stays where it is. Since group 5 the escrow table is
     * gone, so nothing could name that file any more.
     */
    @Test
    fun aPendingStagedRefIsRetiredWithoutTouchingAnyFile() = runBlocking {
        val escrowed = File(context.filesDir, "cleanup-escrowed-staged.pdf")
        escrowed.writeBytes(ByteArray(64) { it.toByte() })
        val ref = StagedPdfRef(ArtifactId("6c2b9e1a-4f3d-4b8a-9e7c-1d2f3a4b5c6e"))
        database.artifactRegistryDao().insert(
            ArtifactRegistryEntity(
                artifactId = ref.id.value,
                kind = ArtifactKind.STAGED_PDF.token,
                state = ArtifactState.MIGRATION_PENDING.name,
                ownerType = ArtifactOwnerType.PENDING_SCAN_PDF.name,
                ownerId = SESSION_ID,
                updatedAt = NOW
            )
        )
        val dao = database.pendingScanSessionDao()
        dao.upsert(
            session(SESSION_ID, ArtifactRefCodec.encode(ref), PendingScanSessionStatus.FINALIZED, documentId = 404L)
        )

        assertEquals(1, repository.cleanupExpiredSessions(NOW).deletedSessionCount)

        assertTrue("a file no ref names is not deleted", escrowed.exists())
        assertEquals(
            ArtifactState.DELETED.name,
            database.artifactRegistryDao().getById(ref.id.value)?.state
        )
        assertNull(dao.getById(SESSION_ID))
        escrowed.delete()
        Unit
    }

    /** D3 group 2: a legacy path names nothing, so cleanup drops the session and leaves the file. */
    @Test
    fun aLegacyStagedPathIsLeftByCleanupWhileItsSessionGoes() = runBlocking {
        val legacy = File(context.filesDir, "cleanup-legacy-staged.pdf")
        legacy.writeBytes(ByteArray(64) { it.toByte() })
        val dao = database.pendingScanSessionDao()
        dao.upsert(session(SESSION_ID, legacy.absolutePath, PendingScanSessionStatus.FINALIZED, documentId = 404L))

        assertEquals(1, repository.cleanupExpiredSessions(NOW).deletedSessionCount)

        assertTrue("a legacy path names nothing, so its file stays", legacy.exists())
        assertNull(dao.getById(SESSION_ID))
        legacy.delete()
        Unit
    }

    @Test
    fun anOrphanedSessionLeavesNoStagedFileAndNoLiveRef() = runBlocking {
        val staged = storedArtifact(ArtifactKind.STAGED_PDF)
        database.pendingScanSessionDao().upsert(
            session(SESSION_ID, staged.locator, PendingScanSessionStatus.FINALIZED, documentId = 404L)
        )
        assertTrue("precondition: the staged file exists", staged.file().exists())

        val result = repository.cleanupExpiredSessions(NOW)

        assertEquals(1, result.deletedSessionCount)
        assertFalse("staged file deleted", staged.file().exists())
        assertEquals(ArtifactState.DELETED, registry.recordOf(staged.ref)?.state)
        assertNull(database.pendingScanSessionDao().getById(SESSION_ID))
    }

    @Test
    fun aLivingDocumentKeepsItsPdfAndThumbnailWhenItsSessionIsReleased() = runBlocking {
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
                PendingScanSessionStatus.FINALIZED,
                documentId = documentId,
                thumbnailRef = thumbnail.locator
            )
        )

        assertEquals(1, repository.cleanupExpiredSessions(NOW).deletedSessionCount)

        assertFalse("the session's staged file goes", staged.file().exists())
        assertEquals(ArtifactState.DELETED, registry.recordOf(staged.ref)?.state)
        assertTrue("the document's pdf stays", pdf.file().exists())
        assertTrue("the document's thumbnail stays", thumbnail.file().exists())
        assertEquals(ArtifactState.REGISTERED, registry.recordOf(pdf.ref)?.state)
        assertEquals(ArtifactState.REGISTERED, registry.recordOf(thumbnail.ref)?.state)
        assertEquals(thumbnail.locator, database.documentsDao().getById(documentId)?.thumbnailUri)
    }

    private suspend fun claim(
        seenStatus: PendingScanSessionStatus = PendingScanSessionStatus.FINALIZED,
        seenUpdatedAt: Long = OLD,
        seenLeaseUntil: Long? = null,
        claimedAt: Long = NOW
    ): Int = database.pendingScanSessionDao().claimForRelease(
        sessionId = SESSION_ID,
        seenStatus = seenStatus,
        seenUpdatedAt = seenUpdatedAt,
        seenLeaseUntil = seenLeaseUntil,
        claimedAt = claimedAt
    )

    private inner class StoredArtifact(val ref: ArtifactRef) {
        val locator: String = ArtifactRefCodec.encode(ref)

        suspend fun file(): File {
            val storageKey = requireNotNull(registry.recordOf(ref)?.storageKey)
            return File(requireNotNull(documentStore.artifactPath(storageKey, ref.kind)))
        }
    }

    private suspend fun storedArtifact(kind: ArtifactKind): StoredArtifact {
        val source = File(context.cacheDir, "cleanup-source-${kind.name}")
        source.writeBytes(ByteArray(64) { it.toByte() })
        val ref = registry.mint(kind)
        val storageKey = requireNotNull(registry.recordOf(ref)?.storageKey)
        val copied = documentStore.copyArtifactToStorageKey(source.absolutePath, storageKey, kind)
        assertEquals(SecureArtifactCopyResult.Created, copied)
        source.delete()
        return StoredArtifact(ref)
    }

    private fun session(
        sessionId: String,
        stagedLocator: String,
        status: PendingScanSessionStatus,
        documentId: Long?,
        thumbnailRef: String? = null
    ) = PendingScanSessionEntity(
        sessionId = sessionId,
        sourceType = PendingScanSessionSourceType.SCAN,
        stagedPdfRef = stagedLocator,
        displayName = "Scan.pdf",
        pageCount = 1,
        requiresSignature = false,
        status = status,
        documentId = documentId,
        thumbnailRef = thumbnailRef,
        createdAt = OLD,
        updatedAt = OLD
    )

    private companion object {
        const val SESSION_ID = "cleanup-session"
        const val DAY = 24L * 60L * 60L * 1000L
        const val LEASE = 10L * 60L * 1000L
        const val NOW = 2_000_000_000L
        const val OLD = NOW - DAY - 1L
    }
}
