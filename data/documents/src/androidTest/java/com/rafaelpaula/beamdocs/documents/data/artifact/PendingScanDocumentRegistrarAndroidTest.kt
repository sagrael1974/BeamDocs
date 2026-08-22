package com.rafaelpaula.beamdocs.documents.data.artifact

import android.content.Context
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.RandomArtifactIdFactory
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.AndroidKeystoreDocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.backup.domain.AutoBackupScheduler
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactReadPathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactStoragePathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactRefs
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RegistryPendingScanArtifactAccess
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitJournalStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactRegistry
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentArtifactStore
import com.rafaelpaula.beamdocs.documents.data.repository.DocumentsRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.repository.PendingScanSessionRepositoryImpl
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanDocumentResult
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The half of S0-c1b that only a device can prove: that a *real* staged PDF is promoted, rendered
 * through `PdfRenderer` and reaches the document row as a ref whose bytes exist under the storage
 * key.
 *
 * `PendingScanDocumentRegistrarTest` pins the policy against fakes. What it cannot show is that the
 * encrypted staged copy decrypts, renders, gets adopted and leaves nothing readable behind — nor
 * that the *legacy* session, whose promotion consumes its own staged plaintext, still ends up with a
 * preview. Both shapes therefore run here against a real Room database, the real envelope cipher and
 * the real renderer, and are then asked what survived.
 */
@RunWith(AndroidJUnit4::class)
class PendingScanDocumentRegistrarAndroidTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var pdfFileManager: PdfFileManager
    private lateinit var documentStore: EncryptedSecureDocumentStore
    private lateinit var registry: RoomArtifactRegistry
    private lateinit var artifacts: RegistryPendingScanArtifactAccess
    private lateinit var registrar: PendingScanDocumentRegistrar

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        pdfFileManager = PdfFileManager(context)
        documentStore = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = pdfFileManager,
            cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider())
        )
        val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
        registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers)
        val locators = LegacyArtifactLocatorResolver(
            registry = registry,
            locatorDao = database.legacyArtifactLocatorDao(),
            dispatchers = dispatchers
        )
        val storagePaths = ArtifactStoragePathResolver(registry, documentStore)
        val readPaths = ArtifactReadPathResolver(
            locators = locators,
            materializedPaths = storagePaths,
            materialization = object : ArtifactMaterializationScheduler {
                override fun enqueue() = Unit
            }
        )
        val artifactPaths = DocumentArtifactPaths(locators, readPaths)
        val artifactStore = RoomDocumentArtifactStore(
            registry = registry,
            paths = storagePaths,
            readPaths = readPaths,
            documentStore = documentStore,
            dispatchers = dispatchers
        )
        artifacts = RegistryPendingScanArtifactAccess(
            registry = registry,
            locators = locators,
            artifactPaths = artifactPaths,
            artifactRefs = DocumentArtifactRefs(locators = locators, registry = registry),
            artifactStore = artifactStore,
            documentStore = documentStore,
            dispatchers = dispatchers
        )
        registrar = PendingScanDocumentRegistrar(
            dao = database.documentsDao(),
            sessionDao = database.pendingScanSessionDao(),
            artifacts = artifacts,
            thumbnails = PendingScanThumbnailRenderer(
                artifactStore = artifactStore,
                artifactPaths = artifactPaths,
                documentStore = documentStore,
                dispatchers = dispatchers,
                privacyLogger = PrivacyLogger()
            ),
            committer = DocumentArtifactCommitter(
                store = RoomArtifactCommitStore(
                    database = database,
                    registryDao = database.artifactRegistryDao(),
                    journalDao = database.artifactCommitJournalDao(),
                    idFactory = RandomArtifactIdFactory,
                    clock = System::currentTimeMillis
                ),
                recovery = ArtifactCommitJournalRecovery(
                    journal = RoomArtifactCommitJournalStore(
                        journalDao = database.artifactCommitJournalDao(),
                        registryDao = database.artifactRegistryDao(),
                        ownerReferences = database.artifactOwnerReferenceDao()
                    ),
                    documentStore = documentStore,
                    dispatchers = dispatchers,
                    clock = System::currentTimeMillis,
                    graceWindowMillis = 0L
                ),
                documentStore = documentStore,
                dispatchers = dispatchers
            )
        )
    }

    @After
    fun tearDown() {
        database.close()
        pdfFileManager.thumbnailsDir.listFiles()?.forEach { it.delete() }
        pdfFileManager.documentsDir.listFiles()?.forEach { it.delete() }
    }

    @Test
    fun aRegisteredStagedScanIsRenderedAndCommittedAsARef() = runBlocking {
        givenSession(stagedLocator = ArtifactRefCodec.encode(registeredStagedPdf()))

        val saved = registrar.savePendingDocument(SESSION_ID)

        val result = assertSaved(saved)
        val thumbnail = requireNotNull(result.thumbnail) {
            "a readable staged pdf must produce a thumbnail on a real renderer"
        }
        val row = requireNotNull(database.documentsDao().getById(result.documentId))
        assertEquals(ArtifactRefCodec.encode(thumbnail), row.thumbnailUri)
        assertTrue(
            "the promoted pdf reaches the row as a ref too",
            ArtifactRefCodec.looksLikeRef(row.fileUri)
        )
        assertCommittedBytesExist(thumbnail)
        assertEquals(
            "a committed thumbnail closes its journal row in the same transaction",
            0,
            database.artifactCommitJournalDao().openCount()
        )
        assertTrue(
            "the rendered original is a duplicate once the row owns the copy",
            pdfFileManager.thumbnailsDir.listFiles().orEmpty().isEmpty()
        )
    }

    @Test
    fun aLegacyStagedScanKeepsItsPreviewAlthoughPromotionConsumedTheSource() = runBlocking {
        // The pre-registry shape: the column holds a plaintext path, and promoting it encrypts that
        // file in place and deletes the original. The preview has to come from the promoted copy.
        val legacyStaged = File(pdfFileManager.documentsDir, "legacy-staged.pdf")
        writeOnePagePdf(legacyStaged)
        givenSession(stagedLocator = legacyStaged.absolutePath)

        val saved = registrar.savePendingDocument(SESSION_ID)

        val result = assertSaved(saved)
        val thumbnail = requireNotNull(result.thumbnail) {
            "a legacy session must not lose its preview to its own promotion"
        }
        assertFalse("promotion consumes the staged plaintext", legacyStaged.exists())
        val row = requireNotNull(database.documentsDao().getById(result.documentId))
        assertEquals(ArtifactRefCodec.encode(thumbnail), row.thumbnailUri)
        assertCommittedBytesExist(thumbnail)
        assertEquals(0, database.artifactCommitJournalDao().openCount())
        assertEquals(
            "the ref minted for the consumed staged path must not outlive it",
            0,
            database.artifactRegistryDao().stagingPendingCount()
        )
    }

    @Test
    fun aStagedPdfWithNoBytesSavesNothing() = runBlocking {
        // A ref the registry knows and the filesystem does not: there is nothing to promote, so
        // there is no row and nothing was left behind to recover.
        val ref = registry.mint(ArtifactKind.STAGED_PDF) as StagedPdfRef
        givenSession(stagedLocator = ArtifactRefCodec.encode(ref))

        val saved = registrar.savePendingDocument(SESSION_ID)

        assertEquals(PendingScanDocumentResult.PdfUnavailable, saved)
        assertNull(database.documentsDao().getPendingBySessionId(SESSION_ID))
        assertEquals(0, database.artifactCommitJournalDao().openCount())
    }

    @Test
    fun aDiscardedLegacySessionLeavesNoPendingRowBehind() = runBlocking {
        // The other way a legacy staged file is consumed: the session is thrown away instead
        // of finalized. Reading the session first is what mints the pending row, exactly as
        // PostScan does before the user discards.
        val legacyStaged = File(pdfFileManager.documentsDir, "legacy-discarded.pdf")
        writeOnePagePdf(legacyStaged)
        givenSession(stagedLocator = legacyStaged.absolutePath)
        val sessions = PendingScanSessionRepositoryImpl(
            dao = database.pendingScanSessionDao(),
            documentsRepository = documentsRepository(),
            artifacts = artifacts
        )
        assertNotNull(sessions.getSession(SESSION_ID))
        assertEquals(
            "reading the session is what mints the row this test is about",
            1,
            database.artifactRegistryDao().stagingPendingCount()
        )

        sessions.deleteSession(SESSION_ID)

        assertFalse("the staged file goes with the session", legacyStaged.exists())
        assertEquals(
            "and so does the row that named it",
            0,
            database.artifactRegistryDao().stagingPendingCount()
        )
    }

    private suspend fun assertCommittedBytesExist(
        thumbnail: com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
    ) {
        val record = requireNotNull(registry.recordOf(thumbnail))
        assertEquals(ArtifactState.REGISTERED.name, record.state.name)
        val storageKey = requireNotNull(record.storageKey)
        val committed =
            requireNotNull(documentStore.artifactPath(storageKey, ArtifactKind.DOCUMENT_THUMBNAIL))
        assertTrue(
            "the bytes the row now owns have to exist under the storage key",
            File(committed).isFile
        )
    }

    private fun assertSaved(result: PendingScanDocumentResult): PendingScanDocumentResult.Saved {
        assertNotNull(result)
        assertTrue("expected a saved row, was $result", result is PendingScanDocumentResult.Saved)
        return result as PendingScanDocumentResult.Saved
    }

    private suspend fun registeredStagedPdf(): StagedPdfRef {
        val plaintext = File(context.cacheDir, "staged-source.pdf")
        writeOnePagePdf(plaintext)
        val ref = registry.mint(ArtifactKind.STAGED_PDF) as StagedPdfRef
        val storageKey = requireNotNull(registry.recordOf(ref)?.storageKey)
        val copied = documentStore.copyArtifactToStorageKey(
            sourcePath = plaintext.absolutePath,
            storageKey = storageKey,
            kind = ArtifactKind.STAGED_PDF
        )
        assertTrue(
            "the staged artifact has to exist before the commit",
            copied == SecureArtifactCopyResult.Created || copied == SecureArtifactCopyResult.AlreadyPresent
        )
        plaintext.delete()
        return ref
    }

    private suspend fun givenSession(stagedLocator: String) {
        database.pendingScanSessionDao().upsert(
            PendingScanSessionEntity(
                sessionId = SESSION_ID,
                sourceType = PendingScanSessionSourceType.SCAN,
                stagedPdfRef = stagedLocator,
                displayName = "Scan.pdf",
                pageCount = 1,
                fileSizeBytes = 1_024L,
                requiresSignature = false,
                status = PendingScanSessionStatus.FINALIZING,
                createdAt = NOW,
                updatedAt = NOW
            )
        )
    }

    /**
     * The real repository rather than a stand-in: `deleteSession` is the behaviour under test,
     * and its only use for this collaborator is the finalized-session check of
     * `cleanupExpiredSessions`, which shares the same artifact release.
     */
    private fun documentsRepository(): DocumentsRepositoryImpl {
        val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
        val locators = LegacyArtifactLocatorResolver(
            registry = registry,
            locatorDao = database.legacyArtifactLocatorDao(),
            dispatchers = dispatchers
        )
        val readPaths = ArtifactReadPathResolver(
            locators = locators,
            materializedPaths = ArtifactStoragePathResolver(registry, documentStore),
            materialization = object : ArtifactMaterializationScheduler {
                override fun enqueue() = Unit
            }
        )
        return DocumentsRepositoryImpl(
            dao = database.documentsDao(),
            artifactDao = database.documentOcrArtifactDao(),
            documentStore = documentStore,
            artifactPaths = DocumentArtifactPaths(locators, readPaths),
            artifactRefs = DocumentArtifactRefs(locators = locators, registry = registry),
            autoBackupScheduler = object : AutoBackupScheduler {
                override fun enqueueNewPdf(documentId: Long) = Unit
            },
            dispatchers = dispatchers
        )
    }

    private fun writeOnePagePdf(target: File) {
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        page.canvas.drawColor(Color.WHITE)
        document.finishPage(page)
        target.outputStream().use(document::writeTo)
        document.close()
    }

    private companion object {
        const val SESSION_ID = "session-1"
        const val NOW = 1_000L
    }
}
