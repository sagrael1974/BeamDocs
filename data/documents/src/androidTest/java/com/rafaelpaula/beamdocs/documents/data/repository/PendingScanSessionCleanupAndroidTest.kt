package com.rafaelpaula.beamdocs.documents.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.AndroidKeystoreDocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactReadPathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactStoragePathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactRefs
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RegistryPendingScanArtifactAccess
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactRegistry
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentArtifactStore
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import java.io.File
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
 * should on a real Room table, that an orphan's encrypted staged file is really gone with its ref
 * retired, and that a living document's PDF and thumbnail survive the release of its session.
 */
@RunWith(AndroidJUnit4::class)
class PendingScanSessionCleanupAndroidTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var documentStore: EncryptedSecureDocumentStore
    private lateinit var registry: RoomArtifactRegistry
    private lateinit var artifactPaths: DocumentArtifactPaths
    private lateinit var repository: PendingScanSessionRepositoryImpl

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        documentStore = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = PdfFileManager(context),
            cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider())
        )
        val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
        registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers)
        val locators = LegacyArtifactLocatorResolver(registry = registry)
        val storagePaths = ArtifactStoragePathResolver(registry, documentStore)
        val readPaths = ArtifactReadPathResolver(
            locators = locators,
            materializedPaths = storagePaths,
            materialization = object : ArtifactMaterializationScheduler {
                override fun enqueue() = Unit
            }
        )
        artifactPaths = DocumentArtifactPaths(locators, readPaths)
        val artifacts = RegistryPendingScanArtifactAccess(
            registry = registry,
            locators = locators,
            artifactPaths = artifactPaths,
            artifactRefs = DocumentArtifactRefs(locators = locators, registry = registry),
            artifactStore = RoomDocumentArtifactStore(
                registry = registry,
                paths = storagePaths,
                readPaths = readPaths,
                documentStore = documentStore,
                dispatchers = dispatchers
            ),
            documentStore = documentStore,
            dispatchers = dispatchers
        )
        repository = PendingScanSessionRepositoryImpl(
            dao = database.pendingScanSessionDao(),
            documentsDao = database.documentsDao(),
            artifacts = artifacts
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
