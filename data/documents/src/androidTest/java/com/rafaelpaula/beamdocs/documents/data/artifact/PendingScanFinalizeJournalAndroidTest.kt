package com.rafaelpaula.beamdocs.documents.data.artifact

import android.content.Context
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.RandomArtifactIdFactory
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.AndroidKeystoreDocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.ArtifactReadResult
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.file.SecureArtifactCopyResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalEntity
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
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanDocumentResult
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * SEC2h-b on a real Room database, the real envelope cipher and the real renderer: finalize commits
 * the staged PDF and its render in one journalled commit, and every way out of it - a cancellation
 * during a real synchronous copy, a declined row, a lost race, a process death - leaves the staged
 * scan intact and nothing a recovery pass cannot find.
 *
 * The copy is gated by [GatedStore], a pass-through over the real store that can hold a copy on a
 * latch, observe the journal before it, or die in it.
 */
@RunWith(AndroidJUnit4::class)
class PendingScanFinalizeJournalAndroidTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var pdfFileManager: PdfFileManager
    private lateinit var realStore: EncryptedSecureDocumentStore
    private lateinit var gated: GatedStore
    private lateinit var registry: RoomArtifactRegistry
    private lateinit var artifactStore: RoomDocumentArtifactStore
    private lateinit var registrar: PendingScanDocumentRegistrar
    private val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        pdfFileManager = PdfFileManager(context, clock = SystemDefaultZoneClock)
        realStore = EncryptedSecureDocumentStore(
            context = context,
            pdfFileManager = pdfFileManager,
            cipher = DocumentEnvelopeCipher(AndroidKeystoreDocumentEncryptionKeyProvider()),
            monotonic = TimeSource.Monotonic,
            clock = SystemDefaultZoneClock
        )
        gated = GatedStore(realStore)
        registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers, clock = SystemDefaultZoneClock)
        val locators = LegacyArtifactLocatorResolver()
        val storagePaths = ArtifactStoragePathResolver(registry, gated)
        artifactStore = RoomDocumentArtifactStore(
            registry = registry,
            paths = storagePaths,
            documentStore = gated,
            dispatchers = dispatchers
        )
        val liveIntents = LiveCommitIntents()
        val committer = DocumentArtifactCommitter(
            liveIntents = liveIntents,
            store = RoomArtifactCommitStore(
                database = database,
                registryDao = database.artifactRegistryDao(),
                journalDao = database.artifactCommitJournalDao(),
                idFactory = RandomArtifactIdFactory,
                clock = System::currentTimeMillis
            ),
            recovery = recoveryWith(liveIntents, clock = System::currentTimeMillis, graceWindowMillis = 0L),
            documentStore = gated,
            dispatchers = dispatchers
        )
        registrar = PendingScanDocumentRegistrar(
            dao = database.documentsDao(),
            sessionDao = database.pendingScanSessionDao(),
            artifacts = RegistryPendingScanArtifactAccess(
                registry = registry,
                locators = locators,
                artifactPaths = DocumentArtifactPaths(locators, storagePaths),
                artifactRefs = DocumentArtifactRefs(locators = locators),
                artifactStore = artifactStore,
                documentStore = gated,
                dispatchers = dispatchers
            ),
            thumbnails = PendingScanThumbnailRenderer(
                artifactStore = artifactStore,
                documentStore = gated,
                dispatchers = dispatchers,
                privacyLogger = PrivacyLogger()
            ),
            committer = committer,
            clock = SystemDefaultZoneClock
        )
    }

    @After
    fun tearDown() {
        database.close()
        pdfFileManager.thumbnailsDir.listFiles()?.forEach { it.delete() }
        pdfFileManager.documentsDir.listFiles()?.forEach { it.delete() }
    }

    @Test
    fun aFinalizedScanOwnsItsCopiesAndLeavesTheStagedScanUnchanged() = runBlocking {
        val staged = givenStagedSession()
        val stagedBefore = stagedFile(staged).readBytes()

        val saved = registrar.savePendingDocument(SESSION_ID)

        assertTrue("expected a created row, was $saved", saved is PendingScanDocumentResult.Created)
        val row = requireNotNull(database.documentsDao().getPendingBySessionId(SESSION_ID))
        assertEquals((saved as PendingScanDocumentResult.Created).documentId, row.id)
        assertEquals(row.id, requireNotNull(database.pendingScanSessionDao().getById(SESSION_ID)).documentId)
        assertPdfOpens(row.fileUri)
        val owners = database.artifactOwnerReferenceDao()
        assertTrue(owners.documentsReference(row.fileUri))
        assertTrue(owners.documentsReference(requireNotNull(row.thumbnailUri)))
        assertEquals(listOf("REGISTERED"), registryStates(ArtifactKind.DOCUMENT_PDF))
        assertEquals(listOf("REGISTERED"), registryStates(ArtifactKind.DOCUMENT_THUMBNAIL))
        assertEquals(0, database.artifactCommitJournalDao().openCount())
        assertTrue("the staged scan is unchanged", stagedFile(staged).readBytes().contentEquals(stagedBefore))
        assertTrue("the plaintext render is deleted", pdfFileManager.thumbnailsDir.listFiles().orEmpty().isEmpty())
    }

    /**
     * The staged file is already encrypted and is copied as a `KeptFile`: the committed PDF must read
     * back as the staged scan's own plaintext, never as a second envelope around it.
     */
    @Test
    fun aFinalizedScanPdfReadsBackAsTheStagedPlaintext() = runBlocking {
        val staged = givenStagedSession()

        val saved = registrar.savePendingDocument(SESSION_ID)

        assertTrue("expected a created row, was $saved", saved is PendingScanDocumentResult.Created)
        val row = requireNotNull(database.documentsDao().getPendingBySessionId(SESSION_ID))
        val pdf = requireNotNull(ArtifactRefCodec.decodeOrNull(row.fileUri, ArtifactKind.DOCUMENT_PDF))
        val committed = artifactStore.withReadableArtifact(pdf, ReadablePdfPurpose.VIEW) { it.readBytes() }
        val source = artifactStore.withReadableArtifact(staged, ReadablePdfPurpose.VIEW) { it.readBytes() }
        assertTrue("committed read was $committed", committed is ArtifactReadResult.Success)
        assertTrue("staged read was $source", source is ArtifactReadResult.Success)
        val committedBytes = (committed as ArtifactReadResult.Success).value
        val stagedBytes = (source as ArtifactReadResult.Success).value
        assertEquals("%PDF", String(committedBytes, 0, 4, Charsets.US_ASCII))
        assertTrue("the committed plaintext equals the staged plaintext", committedBytes.contentEquals(stagedBytes))
    }

    /**
     * Variant A: a `Job` cancelled while a real synchronous copy is held cannot stop it. Released,
     * the copy succeeds, the commit completes, and the cancellation reaches the caller after it.
     */
    @Test
    fun aCancellationDuringAHeldRealCopyCommitsTheDocumentAndStillPropagates() = runBlocking {
        val staged = givenStagedSession()
        val stagedBefore = stagedFile(staged).readBytes()
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        gated.holdNextPdfCopy(entered, release)

        val caller = launch(Dispatchers.IO) { registrar.savePendingDocument(SESSION_ID) }
        assertTrue("the copy was never reached", entered.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
        caller.cancel()
        release.countDown()
        caller.join()

        assertTrue("the cancellation reaches the caller", caller.isCancelled)
        assertEquals("the held copy returned success", SecureArtifactCopyResult.Created, gated.heldResult)
        val row = requireNotNull(database.documentsDao().getPendingBySessionId(SESSION_ID)) {
            "the commit did not complete after the copy succeeded"
        }
        assertPdfOpens(row.fileUri)
        assertEquals(PendingScanSessionStatus.FINALIZED, database.pendingScanSessionDao().getById(SESSION_ID)?.status)
        assertEquals(0, database.artifactCommitJournalDao().openCount())
        assertTrue(stagedFile(staged).readBytes().contentEquals(stagedBefore))
    }

    /** A declined row (the session was claimed as failed meanwhile) takes back every copy. */
    @Test
    fun aDeclinedRowRetiresTheCopiedPdfAndKeepsTheStagedScan() = runBlocking {
        val staged = givenStagedSession(status = PendingScanSessionStatus.FINALIZE_FAILED)
        val stagedBefore = stagedFile(staged).readBytes()

        val saved = registrar.savePendingDocument(SESSION_ID)

        assertEquals(PendingScanDocumentResult.NotWritten, saved)
        assertEquals(0, countRows("documents"))
        val pdfRows = registryRows(ArtifactKind.DOCUMENT_PDF)
        assertEquals("one dpdf ref was reserved", 1, pdfRows.size)
        assertEquals("DELETED", pdfRows.single().state)
        assertFalse(
            "the dpdf copy is gone",
            File(requireNotNull(realStore.artifactPath(pdfRows.single().storageKey, ArtifactKind.DOCUMENT_PDF))).exists()
        )
        assertEquals(listOf("DELETED"), registryStates(ArtifactKind.DOCUMENT_THUMBNAIL))
        assertEquals(0, database.artifactCommitJournalDao().openCount())
        assertTrue(stagedFile(staged).readBytes().contentEquals(stagedBefore))
        assertTrue(pdfFileManager.thumbnailsDir.listFiles().orEmpty().isEmpty())
    }

    /**
     * A lost race, forced: the loser is held in its PDF copy while the winner finalizes. Released,
     * its row is declined, it answers with the winner's row, and only its own artifacts go.
     */
    @Test
    fun aLostRaceRetiresOnlyTheLosersArtifactsAndTheWinnersPdfStillOpens() = runBlocking {
        val staged = givenStagedSession()
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        gated.holdNextPdfCopy(entered, release)

        val loser = async(Dispatchers.IO) { registrar.savePendingDocument(SESSION_ID) }
        assertTrue(entered.await(TIMEOUT_SECONDS, TimeUnit.SECONDS))
        val winner = registrar.savePendingDocument(SESSION_ID)
        release.countDown()
        val lost = loser.await()

        assertTrue("the winner created the row, was $winner", winner is PendingScanDocumentResult.Created)
        val winnerId = (winner as PendingScanDocumentResult.Created).documentId
        assertEquals(PendingScanDocumentResult.Existing(winnerId), lost)
        val row = requireNotNull(database.documentsDao().getPendingBySessionId(SESSION_ID))
        assertPdfOpens(row.fileUri)
        val winnerPdfId = requireNotNull(ArtifactRefCodec.decodeOrNull(row.fileUri, ArtifactKind.DOCUMENT_PDF)).id.value
        val pdfRows = registryRows(ArtifactKind.DOCUMENT_PDF)
        assertEquals(2, pdfRows.size)
        pdfRows.forEach { pdf ->
            val file = File(requireNotNull(realStore.artifactPath(pdf.storageKey, ArtifactKind.DOCUMENT_PDF)))
            if (pdf.artifactId == winnerPdfId) {
                assertEquals("REGISTERED", pdf.state)
                assertTrue(file.exists())
            } else {
                assertEquals("DELETED", pdf.state)
                assertFalse("the loser's copy is gone", file.exists())
            }
        }
        assertEquals(listOf("DELETED", "REGISTERED"), registryStates(ArtifactKind.DOCUMENT_THUMBNAIL).sorted())
        assertEquals(0, database.artifactCommitJournalDao().openCount())
        assertTrue(stagedFile(staged).exists())
    }

    /**
     * The process dies in the thumbnail copy, after the PDF copy was published. Both refs were
     * journalled under one intent before the first copy; a restarted process (empty live registry)
     * keeps the copy inside the grace window and takes it back after, leaving the staged scan.
     */
    @Test
    fun aProcessDeathMidFinalizeIsRecoveredAfterTheGraceWindow() = runBlocking {
        val staged = givenStagedSession()
        val stagedBefore = stagedFile(staged).readBytes()
        gated.dieInThumbnailCopy { runBlocking { journalRows() } }

        val thrown = runCatching { registrar.savePendingDocument(SESSION_ID) }.exceptionOrNull()

        assertTrue("the process died, was $thrown", thrown is ProcessDeath)
        val journalled = requireNotNull(gated.journalBeforeFirstCopy)
        assertEquals(
            "the PDF and the thumbnail are journalled before the first byte is copied",
            setOf(ArtifactKind.DOCUMENT_PDF.token, ArtifactKind.DOCUMENT_THUMBNAIL.token),
            journalled.map { it.kind }.toSet()
        )
        assertEquals(2, journalled.size)
        assertEquals("one intent", 1, journalled.map { it.intentId }.distinct().size)
        val pdfRow = journalled.single { it.kind == ArtifactKind.DOCUMENT_PDF.token }
        val pdfCopy = File(requireNotNull(realStore.artifactPath(pdfRow.storageKey, ArtifactKind.DOCUMENT_PDF)))
        assertTrue("the PDF copy was published before the death", pdfCopy.exists())
        val reservedAt = journalled.maxOf { it.createdAt }

        var now = reservedAt + WINDOW - 1_000L
        val restarted = recoveryWith(LiveCommitIntents(), clock = { now }, graceWindowMillis = WINDOW)
        val early = restarted.recover()

        assertEquals(0, early.recovered)
        assertEquals(2, early.deferred)
        assertTrue("inside the grace window the copy stays", pdfCopy.exists())

        now = reservedAt + WINDOW + 1_000L
        val late = restarted.recover()

        assertEquals(2, late.recovered)
        assertFalse("the orphaned PDF copy is taken back", pdfCopy.exists())
        assertEquals(listOf("DELETED"), registryStates(ArtifactKind.DOCUMENT_PDF))
        assertEquals(listOf("DELETED"), registryStates(ArtifactKind.DOCUMENT_THUMBNAIL))
        assertEquals(0, database.artifactCommitJournalDao().openCount())
        assertEquals(0, countRows("documents"))
        assertTrue("recovery never touches the staged scan", stagedFile(staged).readBytes().contentEquals(stagedBefore))
    }

    private fun recoveryWith(liveIntents: LiveCommitIntents, clock: () -> Long, graceWindowMillis: Long) =
        ArtifactCommitJournalRecovery(
            liveIntents = liveIntents,
            journal = RoomArtifactCommitJournalStore(
                database = database,
                journalDao = database.artifactCommitJournalDao(),
                registryDao = database.artifactRegistryDao(),
                ownerReferences = database.artifactOwnerReferenceDao()
            ),
            documentStore = realStore,
            dispatchers = dispatchers,
            clock = clock,
            graceWindowMillis = graceWindowMillis
        )

    private suspend fun journalRows(): List<ArtifactCommitJournalEntity> =
        database.artifactCommitJournalDao().due(Long.MAX_VALUE, 100, emptySet())

    private suspend fun assertPdfOpens(encodedRef: String) {
        val pdf = requireNotNull(ArtifactRefCodec.decodeOrNull(encodedRef, ArtifactKind.DOCUMENT_PDF))
        val opened = artifactStore.withReadableArtifact(pdf, ReadablePdfPurpose.VIEW) { it.length() }
        assertTrue("the document's PDF must open, was $opened", opened is ArtifactReadResult.Success && opened.value > 0L)
    }

    private suspend fun givenStagedSession(
        status: PendingScanSessionStatus = PendingScanSessionStatus.FINALIZING
    ): StagedPdfRef {
        val plaintext = File(context.cacheDir, "staged-source.pdf")
        writeOnePagePdf(plaintext)
        val ref = registry.mint(ArtifactKind.STAGED_PDF) as StagedPdfRef
        val storageKey = requireNotNull(registry.recordOf(ref)?.storageKey)
        val copied = realStore.copyArtifactToStorageKey(plaintext.absolutePath, storageKey, ArtifactKind.STAGED_PDF)
        check(copied == SecureArtifactCopyResult.Created) { "the staged artifact was not written: $copied" }
        plaintext.delete()
        database.pendingScanSessionDao().upsert(
            PendingScanSessionEntity(
                sessionId = SESSION_ID,
                sourceType = PendingScanSessionSourceType.SCAN,
                stagedPdfRef = ArtifactRefCodec.encode(ref),
                displayName = "Scan.pdf",
                pageCount = 1,
                fileSizeBytes = 1_024L,
                requiresSignature = false,
                status = status,
                createdAt = NOW,
                updatedAt = NOW
            )
        )
        return ref
    }

    private suspend fun stagedFile(ref: StagedPdfRef): File {
        val storageKey = requireNotNull(registry.recordOf(ref)?.storageKey)
        return File(requireNotNull(realStore.artifactPath(storageKey, ArtifactKind.STAGED_PDF)))
    }

    private class RegistryRow(val artifactId: String, val state: String, val storageKey: String)

    private fun registryRows(kind: ArtifactKind): List<RegistryRow> =
        database.openHelper.readableDatabase.query(
            "SELECT artifactId, state, storageKey FROM artifact_registry WHERE kind = ?",
            arrayOf<Any?>(kind.token)
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(RegistryRow(cursor.getString(0), cursor.getString(1), cursor.getString(2)))
            }
        }

    private fun registryStates(kind: ArtifactKind): List<String> = registryRows(kind).map { it.state }

    private fun countRows(table: String): Int =
        database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM $table").use { cursor ->
            cursor.moveToFirst()
            cursor.getInt(0)
        }

    private fun writeOnePagePdf(target: File) {
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        page.canvas.drawColor(Color.WHITE)
        document.finishPage(page)
        target.outputStream().use(document::writeTo)
        document.close()
    }

    /** Stands in for a kill: not an `Exception`, so no catch of the commit path rolls it back. */
    private class ProcessDeath : Error("process died")

    /** The real store, with one copy that can be held on a latch, observed, or died in. */
    private class GatedStore(private val real: SecureDocumentStore) : SecureDocumentStore by real {
        @Volatile private var hold: Pair<CountDownLatch, CountDownLatch>? = null
        @Volatile var heldResult: SecureArtifactCopyResult? = null
        @Volatile private var observe: (() -> List<ArtifactCommitJournalEntity>)? = null
        @Volatile var journalBeforeFirstCopy: List<ArtifactCommitJournalEntity>? = null

        fun holdNextPdfCopy(entered: CountDownLatch, release: CountDownLatch) {
            hold = entered to release
        }

        fun dieInThumbnailCopy(journal: () -> List<ArtifactCommitJournalEntity>) {
            observe = journal
        }

        override fun copyArtifactToStorageKey(
            sourcePath: String,
            storageKey: String,
            kind: ArtifactKind
        ): SecureArtifactCopyResult {
            observe?.let { read ->
                if (journalBeforeFirstCopy == null) journalBeforeFirstCopy = read()
                if (kind == ArtifactKind.DOCUMENT_THUMBNAIL) throw ProcessDeath()
            }
            val held = if (kind == ArtifactKind.DOCUMENT_PDF) synchronized(this) { hold.also { hold = null } } else null
            held ?: return real.copyArtifactToStorageKey(sourcePath, storageKey, kind)
            held.first.countDown()
            check(held.second.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)) { "the held copy was never released" }
            return real.copyArtifactToStorageKey(sourcePath, storageKey, kind).also { heldResult = it }
        }
    }

    private companion object {
        const val SESSION_ID = "session-1"
        const val NOW = 1_000L
        const val WINDOW = 5 * 60 * 1000L
        const val TIMEOUT_SECONDS = 20L
    }
}
