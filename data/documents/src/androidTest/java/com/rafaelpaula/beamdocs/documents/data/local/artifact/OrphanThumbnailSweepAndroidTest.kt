package com.rafaelpaula.beamdocs.documents.data.local.artifact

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
import com.rafaelpaula.beamdocs.core.file.FileSystemOrphanThumbnailStore
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentNaming
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactReaderGate
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionEntity
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import java.io.File
import java.util.UUID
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
 * SEC2b on real Room and the real encrypted store: the sweep removes a thumbnail file only when its
 * registry row is `DELETED`, nothing owns its ref and no journal row holds it, and every other file
 * stays on disk and is counted under its reason. Synthetic bytes only, in this test app's own
 * `SecureThumbnails` directory, which each test empties first so the counts are exact.
 */
@RunWith(AndroidJUnit4::class)
class OrphanThumbnailSweepAndroidTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var documentStore: EncryptedSecureDocumentStore
    private lateinit var registry: RoomArtifactRegistry
    private lateinit var sweep: OrphanThumbnailSweep
    private lateinit var thumbnails: File
    private val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        thumbnails = File(context.filesDir, SecureDocumentNaming.THUMBNAILS_DIRECTORY)
        thumbnails.deleteRecursively()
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
        registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers, clock = SystemDefaultZoneClock)
        sweep = OrphanThumbnailSweep(
            store = FileSystemOrphanThumbnailStore(context, documentStore),
            evidence = RoomOrphanThumbnailEvidence(
                registryDao = database.artifactRegistryDao(),
                journalDao = database.artifactCommitJournalDao(),
                ownerReferences = database.artifactOwnerReferenceDao()
            ),
            dispatchers = dispatchers,
            readers = ArtifactReaderGate(),
            clock = SystemDefaultZoneClock,
            privacyLogger = PrivacyLogger()
        )
    }

    @After
    fun tearDown() {
        database.close()
        thumbnails.deleteRecursively()
    }

    @Test
    fun anOrphanIsRemovedAndEveryOtherCaseStaysUnderItsReason() = runBlocking {
        val orphan = thumbnail(ArtifactState.DELETED)

        val ownedByDocument = thumbnail(ArtifactState.DELETED)
        database.documentsDao().insert(
            DocumentEntity(
                fileName = "Synthetic.pdf",
                fileUri = "dpdf:${UUID.randomUUID()}",
                thumbnailUri = ownedByDocument.locator,
                createdAt = OLD_AT,
                pageCount = 1
            )
        )
        val ownedBySession = thumbnail(ArtifactState.DELETED)
        database.pendingScanSessionDao().upsert(session(thumbnailRef = ownedBySession.locator))
        val registered = thumbnail(ArtifactState.REGISTERED)
        val journalled = thumbnail(ArtifactState.DELETED)
        database.artifactCommitJournalDao().insert(
            ArtifactCommitJournalEntity(
                intentId = UUID.randomUUID().toString(),
                artifactId = journalled.ref.id.value,
                kind = ArtifactKind.DOCUMENT_THUMBNAIL.token,
                storageKey = journalled.storageKey,
                createdAt = OLD_AT
            )
        )
        val young = thumbnail(ArtifactState.DELETED, aged = false)
        val unregistered = rawFile("dthumb-${UUID.randomUUID()}.bdthumb")
        val nameShaped = rawFile("Synthetic scan.bdthumb")
        val temporary = rawFile("dthumb-${UUID.randomUUID()}.bdthumb.${UUID.randomUUID()}.tmp")

        val result = sweep.run()

        assertEquals(1, result.removed)
        assertFalse("the orphan is physically gone", orphan.file.exists())
        assertEquals(
            mapOf(
                OrphanThumbnailKeptReason.OWNED to 2,
                OrphanThumbnailKeptReason.LIVE_STATE to 1,
                OrphanThumbnailKeptReason.OPEN_JOURNAL to 1,
                OrphanThumbnailKeptReason.YOUNG to 1,
                OrphanThumbnailKeptReason.NO_REGISTRY_ROW to 1,
                OrphanThumbnailKeptReason.NOT_KEY_SHAPED to 1,
                OrphanThumbnailKeptReason.TEMPORARY to 1
            ),
            result.kept
        )
        listOf(
            ownedByDocument.file,
            ownedBySession.file,
            registered.file,
            journalled.file,
            young.file,
            unregistered,
            nameShaped,
            temporary
        ).forEach { file -> assertTrue("a kept file stays on disk", file.exists()) }
        assertFalse(result.needsRetry)
    }

    /** The limit bounds deletions, not the listing: live thumbnails must not hide an orphan. */
    @Test
    fun liveThumbnailsBeyondTheBatchLimitDoNotStarveAnOrphan() = runBlocking {
        val live = (1..OrphanThumbnailSweep.DEFAULT_BATCH_SIZE * 2).map { thumbnail(ArtifactState.REGISTERED) }
        val orphan = thumbnail(ArtifactState.DELETED)

        val result = sweep.run()

        assertEquals(1, result.removed)
        assertFalse(orphan.file.exists())
        assertEquals(live.size, result.keptFor(OrphanThumbnailKeptReason.LIVE_STATE))
        live.forEach { assertTrue(it.file.exists()) }
    }

    private inner class Thumbnail(val ref: ArtifactRef, val storageKey: String, val file: File) {
        val locator: String = ArtifactRefCodec.encode(ref)
    }

    /** A synthetic encrypted thumbnail at its key, with a registry row moved to [state]. */
    private suspend fun thumbnail(state: ArtifactState, aged: Boolean = true): Thumbnail {
        val ref = registry.mint(ArtifactKind.DOCUMENT_THUMBNAIL)
        val storageKey = requireNotNull(registry.recordOf(ref)?.storageKey)
        val source = File(context.cacheDir, "sec2b-source")
        source.writeBytes(ByteArray(64) { it.toByte() })
        assertEquals(
            SecureArtifactCopyResult.Created,
            documentStore.copyArtifactToStorageKey(source.absolutePath, storageKey, ArtifactKind.DOCUMENT_THUMBNAIL)
        )
        source.delete()
        if (state != ArtifactState.REGISTERED) {
            assertEquals(
                1,
                database.artifactRegistryDao().updateState(
                    artifactId = ref.id.value,
                    fromState = ArtifactState.REGISTERED.name,
                    toState = state.name,
                    updatedAt = OLD_AT
                )
            )
        }
        val file = File(requireNotNull(documentStore.artifactPath(storageKey, ArtifactKind.DOCUMENT_THUMBNAIL)))
        if (aged) age(file)
        return Thumbnail(ref, storageKey, file)
    }

    private fun rawFile(name: String): File =
        File(thumbnails.also { it.mkdirs() }, name).also {
            it.writeBytes(ByteArray(16))
            age(it)
        }

    private fun age(file: File) {
        assertTrue(file.setLastModified(System.currentTimeMillis() - AGE_MILLIS))
    }

    private fun session(thumbnailRef: String) = PendingScanSessionEntity(
        sessionId = "sec2b-session",
        sourceType = PendingScanSessionSourceType.SCAN,
        stagedPdfRef = "spdf:${UUID.randomUUID()}",
        displayName = "Synthetic.pdf",
        pageCount = 1,
        requiresSignature = false,
        status = PendingScanSessionStatus.READY_FOR_REVIEW,
        documentId = null,
        thumbnailRef = thumbnailRef,
        createdAt = OLD_AT,
        updatedAt = OLD_AT
    )

    private companion object {
        const val OLD_AT = 1_000L

        /** Twice the sweep's five-minute grace window. */
        const val AGE_MILLIS = 10L * 60L * 1_000L
    }
}
