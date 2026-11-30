package com.rafaelpaula.beamdocs.documents.data.staging

import android.content.Context
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.RandomArtifactIdFactory
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.core.billing.ProUpgradeResult
import com.rafaelpaula.beamdocs.core.billing.ProUpgradeSource
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.AndroidKeystoreDocumentEncryptionKeyProvider
import com.rafaelpaula.beamdocs.core.file.DocumentEnvelopeCipher
import com.rafaelpaula.beamdocs.core.file.EncryptedSecureDocumentStore
import com.rafaelpaula.beamdocs.core.file.PdfA4Normalizer
import com.rafaelpaula.beamdocs.core.file.PdfFileManager
import com.rafaelpaula.beamdocs.core.file.PdfPageFormatInspector
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanProcessingMode
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreationFailure
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreationRequest
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreationResult
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSourceType
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactCommitStore
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentArtifactCommitter
import com.rafaelpaula.beamdocs.documents.data.artifact.LiveCommitIntents
import com.rafaelpaula.beamdocs.documents.data.artifact.ReservedArtifact
import com.rafaelpaula.beamdocs.documents.data.local.AppDatabase
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactClaimOutcome
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalDao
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
import com.rafaelpaula.beamdocs.documents.data.repository.PendingScanSessionRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.scan.cleanup.PdfScanEnhancer
import com.rafaelpaula.beamdocs.documents.data.scan.cleanup.ScanCleanupResult
import com.rafaelpaula.beamdocs.documents.data.scan.optimization.ScanPdfOptimizationReason
import com.rafaelpaula.beamdocs.documents.data.scan.optimization.ScanPdfOptimizationResult
import com.rafaelpaula.beamdocs.documents.data.scan.optimization.ScanPdfOptimizer
import com.rafaelpaula.beamdocs.documents.domain.model.LatestScanSummary
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.usecase.CheckDocumentCreationCapacityUseCase
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlin.time.TimeSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * SEC2h-a on a real Room database, the real envelope cipher and the real pipeline: the scan session
 * adopts its staged PDF through the commit journal.
 *
 * `DataPendingScanSessionCreatorTest` pins the policy against fakes. What only Room can show is
 * that the session row and the journal close really share one transaction - a failing journal
 * close takes the session write with it - that recovery's owner check recognises the session's
 * ref, and that a commit killed before its transaction is recovered from the real tables.
 */
@RunWith(AndroidJUnit4::class)
class PendingScanSessionCommitAndroidTest {

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var pdfFileManager: PdfFileManager
    private lateinit var documentStore: EncryptedSecureDocumentStore
    private lateinit var artifacts: RegistryPendingScanArtifactAccess
    private lateinit var journalStore: RoomArtifactCommitJournalStore
    private lateinit var source: File
    private lateinit var secureFilesBefore: Set<File>
    /** The live commits of this test process, shared by the creator's committer and recovery. */
    private val liveIntents = LiveCommitIntents()
    private val dispatchers = CoroutineDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO)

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
        val registry = RoomArtifactRegistry(database.artifactRegistryDao(), dispatchers, clock = SystemDefaultZoneClock)
        val locators = LegacyArtifactLocatorResolver()
        val storagePaths = ArtifactStoragePathResolver(registry, documentStore)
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
        journalStore = RoomArtifactCommitJournalStore(
            database = database,
            journalDao = database.artifactCommitJournalDao(),
            registryDao = database.artifactRegistryDao(),
            ownerReferences = database.artifactOwnerReferenceDao()
        )
        // The user's original, outside the app's document directory.
        source = File(context.cacheDir, "sec2h-a-source.pdf")
        writeOnePagePdf(source)
        secureFilesBefore = stagedKeyFiles()
    }

    @After
    fun tearDown() {
        database.close()
        source.delete()
        secureStagedFiles().forEach { it.delete() }
        pdfFileManager.documentsDir.listFiles()?.forEach { it.delete() }
        pdfFileManager.thumbnailsDir.listFiles()?.forEach { it.delete() }
    }

    @Test
    fun aScanBecomesASessionThatOwnsAReadableStagedPdf() = runBlocking {
        val result = creator(roomCommitStore()).invoke(scanRequest())

        assertTrue("expected a session, was $result", result is PendingScanSessionCreationResult.Success)
        val session = sessions().single()
        assertEquals((result as PendingScanSessionCreationResult.Success).sessionId, session.sessionId)
        val ref = ArtifactRefCodec.decodeOrNull(session.stagedPdfRef, ArtifactKind.STAGED_PDF) as StagedPdfRef
        assertEquals("the session holds the codec's form of its ref", ArtifactRefCodec.encode(ref), session.stagedPdfRef)
        val stagedPath = requireNotNull(artifacts.stagedPdfPath(session.stagedPdfRef))
        assertTrue(
            "the adopted staged copy has to decrypt back into a valid pdf",
            documentStore.validatePdf(stagedPath) is PdfValidationResult.Valid
        )
        assertEquals(ArtifactState.REGISTERED.name, database.artifactRegistryDao().getById(ref.id.value)?.state)
        assertEquals(0, database.artifactCommitJournalDao().openCount())
        assertEquals(
            "recovery's owner check sees the session as the owner",
            ArtifactClaimOutcome.OWNED,
            journalStore.claim(ref.id.value, ArtifactRefCodec.encode(ref), System.currentTimeMillis())
        )
        assertTrue("the encrypted copy survives the owner check", File(stagedPath).isFile)
        assertTrue("the pipeline's plaintext copies are gone", plaintextLeft().isEmpty())
        assertTrue("the user's original is never touched", source.isFile)
    }

    /**
     * The session write and the journal close are one transaction: when the close fails after
     * `upsertSession`, the session goes too, and the reserved copy is taken back.
     */
    @Test
    fun aFailingJournalCloseRollsTheSessionWriteBack() = runBlocking {
        val realJournal = database.artifactCommitJournalDao()
        val failingClose = object : ArtifactCommitJournalDao by realJournal {
            override suspend fun deleteIntent(intentId: String): Int =
                throw IllegalStateException("journal close failed")
        }

        val result = creator(roomCommitStore(journalDao = failingClose)).invoke(scanRequest())

        assertEquals(
            PendingScanSessionCreationResult.Failure(PendingScanSessionCreationFailure.SESSION_SAVE_FAILED),
            result
        )
        assertTrue("the session write rolled back with the journal close", sessions().isEmpty())
        assertFalse(database.artifactRegistryDao().existsInState(ArtifactState.REGISTERED.name))
        assertEquals(0, realJournal.openCount())
        assertTrue("the reserved copy is taken back", secureStagedFiles().isEmpty())
        assertTrue(plaintextLeft().isEmpty())
        assertTrue(source.isFile)
    }

    /**
     * A kill after the copy and before the owning write, reproduced as the state a restart finds:
     * the commit never reaches its transaction. Recovery leaves the unowned copy alone inside the
     * grace window and takes it back, journal row included, on the first pass after it.
     */
    @Test
    fun aCommitKilledBeforeTheSessionWriteIsRecoveredAfterTheGraceWindow() = runBlocking {
        val reservedAt = 1_000_000L
        val gate = GatedCommitStore(roomCommitStore(clock = { reservedAt }))
        val process = CoroutineScope(Dispatchers.IO)
        val creation = process.async { creator(gate).invoke(scanRequest()) }
        withTimeout(30_000) { gate.reached.await() }

        assertTrue(sessions().isEmpty())
        assertEquals(1, database.artifactCommitJournalDao().openCount())
        assertEquals(1, secureStagedFiles().size)

        var now = reservedAt + ArtifactCommitJournalRecovery.DEFAULT_GRACE_WINDOW_MILLIS - 1
        val recovery = ArtifactCommitJournalRecovery(
            liveIntents = LiveCommitIntents(),
            journal = journalStore,
            documentStore = documentStore,
            dispatchers = dispatchers,
            clock = { now },
            graceWindowMillis = ArtifactCommitJournalRecovery.DEFAULT_GRACE_WINDOW_MILLIS
        )
        val early = recovery.recover()
        assertEquals(0, early.recovered)
        assertEquals(1, early.deferred)
        assertEquals("inside the grace window the copy stays", 1, secureStagedFiles().size)
        assertTrue(database.artifactRegistryDao().existsInState(ArtifactState.REGISTERED.name))

        now = reservedAt + ArtifactCommitJournalRecovery.DEFAULT_GRACE_WINDOW_MILLIS
        val due = recovery.recover()
        assertEquals(1, due.recovered)
        assertEquals(0, due.remaining)
        assertTrue("the unowned copy is deleted", secureStagedFiles().isEmpty())
        assertFalse(database.artifactRegistryDao().existsInState(ArtifactState.REGISTERED.name))
        assertEquals(0, database.artifactCommitJournalDao().openCount())
        assertTrue(sessions().isEmpty())

        // Let the stuck commit finish so nothing outlives the database; it must not write a session
        // against a ref recovery already took back.
        gate.release.completeExceptionally(IllegalStateException("process gone"))
        creation.await()
        assertTrue(sessions().isEmpty())
    }

    private fun roomCommitStore(
        journalDao: ArtifactCommitJournalDao = database.artifactCommitJournalDao(),
        clock: () -> Long = System::currentTimeMillis
    ) = RoomArtifactCommitStore(
        database = database,
        registryDao = database.artifactRegistryDao(),
        journalDao = journalDao,
        idFactory = RandomArtifactIdFactory,
        clock = clock
    )

    private fun creator(commitStore: ArtifactCommitStore): DataPendingScanSessionCreator {
        val inspector = PdfPageFormatInspector()
        return DataPendingScanSessionCreator(
            pipeline = PendingScanArtifactPipeline(
                contentResolver = context.contentResolver,
                documentStore = documentStore,
                pdfScanEnhancer = UnusedEnhancer,
                scanPdfOptimizer = SkippingOptimizer,
                pdfA4Normalizer = PdfA4Normalizer(inspector),
                pdfPageFormatInspector = inspector,
                privacyLogger = PrivacyLogger(),
                dispatchers = dispatchers
            ),
            checkDocumentCreationCapacity = CheckDocumentCreationCapacityUseCase(
                documentsRepository = NoDocuments,
                proAccessManager = FreeTier
            ),
            pendingScanSessionRepository = PendingScanSessionRepositoryImpl(
                dao = database.pendingScanSessionDao(),
                documentsDao = database.documentsDao(),
                artifacts = artifacts
            ),
            committer = DocumentArtifactCommitter(
                liveIntents = liveIntents,
                store = commitStore,
                recovery = ArtifactCommitJournalRecovery(
                    liveIntents = liveIntents,
                    journal = journalStore,
                    documentStore = documentStore,
                    dispatchers = dispatchers,
                    clock = System::currentTimeMillis,
                    graceWindowMillis = 0L
                ),
                documentStore = documentStore,
                dispatchers = dispatchers
            ),
            privacyLogger = PrivacyLogger(),
            dispatchers = dispatchers,
            clock = Clock.fixed(Instant.ofEpochMilli(1L), ZoneId.of("UTC"))
        )
    }

    private suspend fun sessions(): List<PendingScanSessionEntity> =
        database.pendingScanSessionDao().getByStatuses(PendingScanSessionStatus.entries)

    /** Plaintext the pipeline wrote into the app's document directory (not the encrypted store). */
    private fun plaintextLeft(): List<File> =
        pdfFileManager.documentsDir.listFiles().orEmpty().filter { it.isFile && it.extension == "pdf" }

    /** Staged copies under a storage key that this test created; earlier runs' files are ignored. */
    private fun secureStagedFiles(): List<File> = (stagedKeyFiles() - secureFilesBefore).toList()

    private fun stagedKeyFiles(): Set<File> {
        val probe = requireNotNull(
            documentStore.artifactPath("spdf-00000000-0000-4000-8000-000000000000", ArtifactKind.STAGED_PDF)
        )
        val directory = File(probe).parentFile ?: return emptySet()
        return directory.listFiles().orEmpty().filter { it.isFile && it.name.startsWith("spdf-") }.toSet()
    }

    private fun scanRequest() = PendingScanSessionCreationRequest(
        requestedName = "Scan",
        fallbackFileName = "Scan.pdf",
        sourceUri = OperationalUri.from(Uri.fromFile(source)),
        reportedPageCount = 1,
        sourceType = PendingScanSourceType.SCAN,
        requiresSignature = false,
        processingMode = PendingScanProcessingMode.FAST
    )

    private fun writeOnePagePdf(target: File) {
        val document = PdfDocument()
        val page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        page.canvas.drawColor(Color.WHITE)
        document.finishPage(page)
        target.outputStream().use(document::writeTo)
        document.close()
    }
}

/** The real transactions, with a commit that waits at its transaction until [release] completes. */
private class GatedCommitStore(private val delegate: ArtifactCommitStore) : ArtifactCommitStore {
    val reached = CompletableDeferred<Unit>()
    val release = CompletableDeferred<Unit>()

    override suspend fun reserve(intentId: String, kinds: List<ArtifactKind>): List<ReservedArtifact> =
        delegate.reserve(intentId, kinds)

    override suspend fun <T : Any> commitRow(intentId: String, artifacts: Int, writeRow: suspend () -> T?): T? {
        reached.complete(Unit)
        release.await()
        return delegate.commitRow(intentId, artifacts, writeRow)
    }
}

private object UnusedEnhancer : PdfScanEnhancer {
    override suspend fun enhanceScannedPdf(inputPath: String): ScanCleanupResult =
        throw UnsupportedOperationException("a FAST scan is not enhanced")
}

private object SkippingOptimizer : ScanPdfOptimizer {
    override suspend fun optimizeScannedPdf(inputPath: String): ScanPdfOptimizationResult =
        ScanPdfOptimizationResult.Skipped(ScanPdfOptimizationReason.Disabled)
}

private object FreeTier : ProAccessManager {
    override val isProUnlockedFlow: Flow<Boolean> = flowOf(false)
    override suspend fun requestUpgrade(source: ProUpgradeSource): ProUpgradeResult =
        throw UnsupportedOperationException("no upgrade in this test")
}

private object NoDocuments : DocumentQueries {
    override fun getDocumentCount(): Flow<Int> = flowOf(0)
    override fun observeUnfiledCount(): Flow<Int> = unsupported()
    override fun observeLatestScan(): Flow<LatestScanSummary?> = unsupported()
    override fun getDocuments(): Flow<List<DocumentItem>> = unsupported()
    override fun getRecentDocuments(limit: Int): Flow<List<DocumentItem>> = unsupported()
    override suspend fun getDocument(id: Long): DocumentItem? = unsupported()
    override suspend fun getDocumentSnapshot(id: Long, resolveReadableThumbnail: Boolean): DocumentItem? =
        unsupported()
    override fun getDocumentFlow(id: Long, resolveReadableThumbnail: Boolean): Flow<DocumentItem?> = unsupported()
    override suspend fun resolveReadableThumbnail(thumbnailRef: String?): String? = unsupported()
    override suspend fun getDocumentCountByFolder(folderId: Long): Int = unsupported()

    private fun unsupported(): Nothing = throw UnsupportedOperationException("only the count is read")
}
