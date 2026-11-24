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
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.AndroidKeystoreDocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.ArtifactReadResult
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.file.PdfA4Normalizer
import com.rafaelpaula.beamdocs.core.file.PdfPageFormatInspector
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.backup.domain.AutoBackupScheduler
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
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
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactCommitStore
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomArtifactRegistry
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentArtifactStore
import com.rafaelpaula.beamdocs.documents.data.repository.DocumentsRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.repository.PendingScanSessionRepositoryImpl
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.repository.A4CopyOutcome
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanDocumentResult
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.CountDownLatch
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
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
 * that a legacy staged path (D3 group 1) saves nothing and leaves its session as it was. Both run
 * here against a real Room database, the real envelope cipher and the real renderer, and are then
 * asked what survived.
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
    private lateinit var committer: DocumentArtifactCommitter
    private lateinit var artifactStore: RoomDocumentArtifactStore
    private lateinit var thumbnails: PendingScanThumbnailRenderer

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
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
        val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
        registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers, clock = SystemDefaultZoneClock)
        val locators = LegacyArtifactLocatorResolver()
        val storagePaths = ArtifactStoragePathResolver(registry, documentStore)
        val artifactPaths = DocumentArtifactPaths(locators, storagePaths)
        val artifactStore = RoomDocumentArtifactStore(
            registry = registry,
            paths = storagePaths,
            documentStore = documentStore,
            dispatchers = dispatchers
        )
        artifacts = RegistryPendingScanArtifactAccess(
            registry = registry,
            locators = locators,
            artifactPaths = artifactPaths,
            artifactRefs = DocumentArtifactRefs(locators = locators),
            artifactStore = artifactStore,
            documentStore = documentStore,
            dispatchers = dispatchers
        )
        val liveIntents = LiveCommitIntents()
        committer = DocumentArtifactCommitter(
                liveIntents = liveIntents,
                store = RoomArtifactCommitStore(
                    database = database,
                    registryDao = database.artifactRegistryDao(),
                    journalDao = database.artifactCommitJournalDao(),
                    idFactory = RandomArtifactIdFactory,
                    clock = System::currentTimeMillis
                ),
                recovery = ArtifactCommitJournalRecovery(
                    liveIntents = liveIntents,
                    journal = RoomArtifactCommitJournalStore(
                        database = database,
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
        this.artifactStore = artifactStore
        thumbnails = PendingScanThumbnailRenderer(
            artifactStore = artifactStore,
            artifactPaths = artifactPaths,
            documentStore = documentStore,
            dispatchers = dispatchers,
            privacyLogger = PrivacyLogger()
        )
        registrar = registrarWith(SystemDefaultZoneClock)
    }

    private fun registrarWith(clock: Clock) = PendingScanDocumentRegistrar(
        dao = database.documentsDao(),
        sessionDao = database.pendingScanSessionDao(),
        artifacts = artifacts,
        thumbnails = thumbnails,
        committer = committer,
        ownerReferences = database.artifactOwnerReferenceDao(),
        privacyLogger = PrivacyLogger(),
        clock = clock
    )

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

        val result = assertCreated(saved)
        val row = requireNotNull(database.documentsDao().getById(result.documentId))
        val thumbnail = requireNotNull(
            ArtifactRefCodec.decodeOrNull(row.thumbnailUri, ArtifactKind.DOCUMENT_THUMBNAIL)
                as? com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
        ) {
            "a readable staged pdf must produce a thumbnail on a real renderer"
        }
        assertEquals(ArtifactRefCodec.encode(thumbnail), row.thumbnailUri)
        assertTrue(
            "the promoted pdf reaches the row as a ref too",
            ArtifactRefCodec.looksLikeRef(row.fileUri)
        )
        assertCommittedBytesExist(thumbnail)
        val session = requireNotNull(database.pendingScanSessionDao().getById(SESSION_ID))
        assertEquals(PendingScanSessionStatus.FINALIZED, session.status)
        assertEquals(result.documentId, session.documentId)
        assertNull("SEC2a: the document is the thumbnail's only owner", session.thumbnailRef)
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

    /**
     * D3 group 1: a legacy staged path is not promoted any more. The save fails before it writes
     * anything, so there is no partial document, no registry row and no journal row, and the
     * session and its staged file are exactly as they were.
     */
    @Test
    fun aLegacyStagedPathSavesNothingAndLeavesTheSessionAsItWas() = runBlocking {
        val legacyStaged = File(pdfFileManager.documentsDir, "legacy-staged.pdf")
        writeOnePagePdf(legacyStaged)
        val bytesBefore = legacyStaged.readBytes()
        givenSession(stagedLocator = legacyStaged.absolutePath)

        val saved = registrar.savePendingDocument(SESSION_ID)

        assertEquals(PendingScanDocumentResult.PdfUnavailable, saved)
        assertNull(database.documentsDao().getPendingBySessionId(SESSION_ID))
        assertEquals(0, countRows("documents"))
        assertEquals(0, countRows("artifact_registry"))
        assertEquals(0, database.artifactCommitJournalDao().openCount())
        val session = requireNotNull(database.pendingScanSessionDao().getById(SESSION_ID))
        assertEquals(PendingScanSessionStatus.FINALIZING, session.status)
        assertEquals(legacyStaged.absolutePath, session.stagedPdfRef)
        assertTrue("the staged file is untouched", legacyStaged.readBytes().contentEquals(bytesBefore))
        legacyStaged.delete()
        Unit
    }

    /**
     * The save renders its thumbnail from the staged PDF and never reads the session's own
     * thumbnail column, so a legacy path there does not stop a valid PDF from being saved.
     */
    @Test
    fun aLegacySessionThumbnailDoesNotBlockSavingAValidStagedPdf() = runBlocking {
        val staged = registeredStagedPdf()
        givenSession(
            stagedLocator = ArtifactRefCodec.encode(staged),
            thumbnailLocator = File(pdfFileManager.thumbnailsDir, "legacy-session-thumb.jpg").absolutePath
        )

        val result = assertCreated(registrar.savePendingDocument(SESSION_ID))

        val row = requireNotNull(database.documentsDao().getById(result.documentId))
        assertNull(
            "the legacy session thumbnail is not carried over",
            database.pendingScanSessionDao().getById(SESSION_ID)?.thumbnailRef
        )
        assertTrue(ArtifactRefCodec.looksLikeRef(row.fileUri))
        assertTrue(ArtifactRefCodec.looksLikeRef(row.thumbnailUri))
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

    /**
     * D3 group 2: a legacy staged path names nothing. Discarding the session drops its row and leaves
     * the file it named where it is; reading the session mints nothing.
     */
    @Test
    fun aDiscardedLegacySessionGoesAndLeavesItsStagedFileAndMintsNoRow() = runBlocking {
        val legacyStaged = File(pdfFileManager.documentsDir, "legacy-discarded.pdf")
        writeOnePagePdf(legacyStaged)
        givenSession(stagedLocator = legacyStaged.absolutePath)
        val sessions = PendingScanSessionRepositoryImpl(
            dao = database.pendingScanSessionDao(),
            documentsDao = database.documentsDao(),
            artifacts = artifacts
        )
        assertNotNull(sessions.getSession(SESSION_ID))
        assertEquals("reading the session mints nothing", 0, countRows("artifact_registry"))

        sessions.deleteSession(SESSION_ID)

        assertNull("the session row goes", database.pendingScanSessionDao().getById(SESSION_ID))
        assertTrue("a legacy path names nothing, so its file stays", legacyStaged.exists())
        assertEquals(0, countRows("artifact_registry"))
        legacyStaged.delete()
        Unit
    }

    @Test
    fun a4CopyKeepsOriginalAndCommitsReadableA4PdfWithThumbnail() = runBlocking {
        val original = File(pdfFileManager.documentsDir, "a4-original.pdf")
        writeOnePagePdf(original)
        val secureOriginal = documentStore.encryptedDocumentFrom(original)
        val copy = A4CopyRegistrar(
            documentsRepository = documentsRepository(),
            documentStore = documentStore,
            pdfA4Normalizer = PdfA4Normalizer(PdfPageFormatInspector()),
            eligibilityInspector = A4CopyEligibilityInspector(documentStore, PdfPageFormatInspector()),
            committer = committer,
            dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
        )

        val result = copy.createA4Copy(
            DocumentItem(
                id = 1L,
                fileName = "source.pdf",
                fileUri = secureOriginal,
                pdfPath = secureOriginal,
                thumbnailUri = null,
                createdAt = NOW,
                pageCount = 1
            ),
            DocumentCreationLimit.Unlimited
        )

        assertTrue("expected a created A4 copy, was $result", result is A4CopyOutcome.Created)
        assertTrue("the encrypted original remains available", documentStore.exists(secureOriginal))
        val row = database.documentsDao().getAllSnapshot().single()
        assertTrue(ArtifactRefCodec.looksLikeRef(row.fileUri))
        assertTrue(ArtifactRefCodec.looksLikeRef(row.thumbnailUri))
        val pdfRef = ArtifactRefCodec.decodeOrNull(row.fileUri, ArtifactKind.DOCUMENT_PDF)
            ?: error("A4 row must own a document PDF ref")
        val pdfRecord = requireNotNull(registry.recordOf(pdfRef))
        val pdfPath = requireNotNull(documentStore.artifactPath(requireNotNull(pdfRecord.storageKey), ArtifactKind.DOCUMENT_PDF))
        assertTrue(documentStore.validatePdf(pdfPath) is PdfValidationResult.Valid)
        val inspection = requireNotNull(
            documentStore.withReadablePdf(
                pdfPath,
                com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose.VALIDATION
            ) { readable -> PdfPageFormatInspector().inspect(readable) }
        )
        assertTrue("the committed copy must be portrait A4", inspection.allPagesPortraitA4)
        val thumbnailRef = ArtifactRefCodec.decodeOrNull(row.thumbnailUri, ArtifactKind.DOCUMENT_THUMBNAIL)
            ?: error("A4 row must own a thumbnail ref")
        val thumbnailRecord = requireNotNull(registry.recordOf(thumbnailRef))
        assertTrue(File(requireNotNull(documentStore.artifactPath(requireNotNull(thumbnailRecord.storageKey), ArtifactKind.DOCUMENT_THUMBNAIL))).isFile)
        assertEquals(0, database.artifactCommitJournalDao().openCount())
        Unit
    }

    /**
     * SEC2h-0: a worker stop that lands while the row commits. Every clock read the registrar
     * makes happens inside the committing transaction, so cancelling the caller there delivers the
     * cancellation during a real Room commit. The cancellation still propagates, and the document
     * it committed keeps a PDF that opens. Path (a): with a thumbnail.
     */
    @Test
    fun aCancellationAfterTheRowCommittedKeepsTheDocumentPdfReadable() = runBlocking {
        givenSession(stagedLocator = ArtifactRefCodec.encode(registeredStagedPdf()))

        val row = cancelDuringTheCommit()

        val thumbnail = requireNotNull(
            ArtifactRefCodec.decodeOrNull(row.thumbnailUri, ArtifactKind.DOCUMENT_THUMBNAIL)
                as? com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
        ) { "path (a) adopts a thumbnail" }
        assertCommittedBytesExist(thumbnail)
        assertEquals(
            "the commit closed its journal row; nothing is left for recovery to take back",
            0,
            database.artifactCommitJournalDao().openCount()
        )
    }

    /**
     * Path (b): bytes no renderer can read give no thumbnail, so the committer takes its
     * empty-sources path. The transaction still runs to its end before the cancellation arrives.
     */
    @Test
    fun aCancellationAfterTheRowCommittedWithoutAThumbnailKeepsTheDocumentPdfReadable() = runBlocking {
        givenSession(
            stagedLocator = ArtifactRefCodec.encode(registeredStagedPdf { it.writeText("not a pdf") })
        )

        val row = cancelDuringTheCommit()

        assertNull("path (b) adopts nothing", row.thumbnailUri)
    }

    /** Runs the save with a clock that stops it during the commit; returns the committed row. */
    private suspend fun cancelDuringTheCommit(): DocumentEntity {
        lateinit var caller: Job
        val stopping = registrarWith(CancellingClock { caller.cancel() })
        coroutineScope {
            caller = launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
                stopping.savePendingDocument(SESSION_ID)
            }
            caller.start()
            caller.join()
        }

        assertTrue("the cancellation still reaches the caller", caller.isCancelled)
        val row = requireNotNull(database.documentsDao().getPendingBySessionId(SESSION_ID)) {
            "no row: either the commit lost its row, or a clock read moved out of the transaction"
        }
        val pdf = requireNotNull(ArtifactRefCodec.decodeOrNull(row.fileUri, ArtifactKind.DOCUMENT_PDF))
        val opened = artifactStore.withReadableArtifact(pdf, ReadablePdfPurpose.VIEW) { file ->
            file.length()
        }
        assertTrue(
            "the committed document's PDF must still open, was $opened",
            opened is ArtifactReadResult.Success && opened.value > 0L
        )
        assertEquals(
            PendingScanSessionStatus.FINALIZED,
            requireNotNull(database.pendingScanSessionDao().getById(SESSION_ID)).status
        )
        return row
    }

    @Test
    fun twoConcurrentFinalizersLeaveOneCanonicalDocumentAndNoLosingArtifacts() = runBlocking {
        givenSession(stagedLocator = ArtifactRefCodec.encode(registeredStagedPdf()))
        val start = CountDownLatch(1)
        val attempts = listOf(
            async(Dispatchers.Default) {
                start.await()
                registrar.savePendingDocument(SESSION_ID)
            },
            async(Dispatchers.Default) {
                start.await()
                registrar.savePendingDocument(SESSION_ID)
            }
        )

        start.countDown()
        val results = attempts.awaitAll()

        val row = requireNotNull(database.documentsDao().getPendingBySessionId(SESSION_ID))
        val session = requireNotNull(database.pendingScanSessionDao().getById(SESSION_ID))
        assertEquals(PendingScanSessionStatus.FINALIZED, session.status)
        assertEquals(row.id, session.documentId)
        assertEquals(0, database.artifactCommitJournalDao().openCount())
        assertTrue(
            "one invocation must create the canonical document",
            results.any { it is PendingScanDocumentResult.Created && it.documentId == row.id }
        )
        assertTrue(
            "the concurrent calls must never create a second canonical row",
            results.count { it is PendingScanDocumentResult.Created } == 1
        )
        val owners = database.artifactOwnerReferenceDao()
        assertTrue(owners.documentsReference(row.fileUri))
        row.thumbnailUri?.let { thumbnail -> assertTrue(owners.documentsReference(thumbnail)) }
        Unit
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

    private fun assertCreated(result: PendingScanDocumentResult): PendingScanDocumentResult.Created {
        assertNotNull(result)
        assertTrue("expected a created row, was $result", result is PendingScanDocumentResult.Created)
        return result as PendingScanDocumentResult.Created
    }

    private suspend fun registeredStagedPdf(write: (File) -> Unit = { writeOnePagePdf(it) }): StagedPdfRef {
        val plaintext = File(context.cacheDir, "staged-source.pdf")
        write(plaintext)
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

    private fun countRows(table: String): Int =
        database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM $table").use { cursor ->
            cursor.moveToFirst()
            cursor.getInt(0)
        }

    private suspend fun givenSession(stagedLocator: String, thumbnailLocator: String? = null) {
        database.pendingScanSessionDao().upsert(
            PendingScanSessionEntity(
                sessionId = SESSION_ID,
                sourceType = PendingScanSessionSourceType.SCAN,
                stagedPdfRef = stagedLocator,
                thumbnailRef = thumbnailLocator,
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

    /** The real repository rather than a stand-in, for the A4 copy that writes through it. */
    private fun documentsRepository(): DocumentsRepositoryImpl {
        val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)
        val locators = LegacyArtifactLocatorResolver()
        val storagePaths = ArtifactStoragePathResolver(registry, documentStore)
        return DocumentsRepositoryImpl(
            dao = database.documentsDao(),
            artifactDao = database.documentOcrArtifactDao(),
            documentStore = documentStore,
            artifactPaths = DocumentArtifactPaths(locators, storagePaths),
            pdfSelector = com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentPdfSelector(database.documentsDao(), DocumentArtifactRefs(locators), DocumentArtifactPaths(locators, storagePaths), documentStore, dispatchers),
            autoBackupScheduler = object : AutoBackupScheduler {
                override fun enqueueNewPdf(documentId: Long) = Unit
            },
            dispatchers = dispatchers,
            clock = SystemDefaultZoneClock
        )
    }

    /** Creates an encrypted document through the store's key-addressed API; the plaintext is removed. */
    private fun EncryptedSecureDocumentStore.encryptedDocumentFrom(plain: File): String {
        val key = java.util.UUID.randomUUID().toString()
        val result = copyArtifactToStorageKey(plain.absolutePath, key, ArtifactKind.DOCUMENT_PDF)
        check(result == SecureArtifactCopyResult.Created) { "the original was not secured: $result" }
        plain.delete()
        return requireNotNull(artifactPath(key, ArtifactKind.DOCUMENT_PDF))
    }

    private fun writeOnePagePdf(target: File) {
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        page.canvas.drawColor(Color.WHITE)
        document.finishPage(page)
        target.outputStream().use(document::writeTo)
        document.close()
    }

    /** The wall clock, running [onRead] on every read: the registrar reads it inside the commit. */
    private class CancellingClock(private val onRead: () -> Unit) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant = Instant.ofEpochMilli(millis())

        override fun millis(): Long {
            onRead()
            return System.currentTimeMillis()
        }
    }

    private companion object {
        const val SESSION_ID = "session-1"
        const val NOW = 1_000L
    }
}
