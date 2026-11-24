package com.rafaelpaula.beamdocs.documents.data.staging

import android.content.ContentResolver
import android.net.Uri
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.file.PdfA4NormalizationFailureReason
import com.rafaelpaula.beamdocs.core.file.PdfA4NormalizationResult
import com.rafaelpaula.beamdocs.core.file.PdfA4Normalizer
import com.rafaelpaula.beamdocs.core.file.PdfFileSizeLimitExceededException
import com.rafaelpaula.beamdocs.core.file.PdfLayoutPolicy
import com.rafaelpaula.beamdocs.core.file.PdfPageFormatInspection
import com.rafaelpaula.beamdocs.core.file.PdfPageFormatInspector
import com.rafaelpaula.beamdocs.core.file.PdfValidationError
import com.rafaelpaula.beamdocs.core.file.PdfValidationResult
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanProcessingMode
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreationFailure
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreationRequest
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionCreationResult
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSourceType
import com.rafaelpaula.beamdocs.core.privacy.OperationalUri
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.data.artifact.ArtifactCommitStore
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentArtifactCommitter
import com.rafaelpaula.beamdocs.documents.data.artifact.FakeArtifactCommitDatabase
import com.rafaelpaula.beamdocs.documents.data.artifact.FakeSecureDocumentStore
import com.rafaelpaula.beamdocs.documents.data.artifact.LiveCommitIntents
import com.rafaelpaula.beamdocs.documents.data.artifact.ReservedArtifact
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.scan.cleanup.PdfScanEnhancer
import com.rafaelpaula.beamdocs.documents.data.scan.cleanup.ScanCleanupResult
import com.rafaelpaula.beamdocs.documents.data.scan.optimization.ScanPdfOptimizationReason
import com.rafaelpaula.beamdocs.documents.data.scan.optimization.ScanPdfOptimizationResult
import com.rafaelpaula.beamdocs.documents.data.scan.optimization.ScanPdfOptimizer
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionCleanupResult
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.CheckDocumentCreationCapacityUseCase
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.mockingDetails
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * The scan/import session adopts its staged PDF through the commit journal (SEC2h-a): reserved and
 * journalled before the copy, the session row and the journal close in one transaction.
 *
 * The pipeline works on a mocked plaintext store ([store]); the committer copies into
 * [secureFiles], so every case can say separately what happened to the pipeline's plaintext and to
 * the encrypted copy the session owns.
 */
class DataPendingScanSessionCreatorTest {
    private val dispatcher = StandardTestDispatcher()
    private var now = T0
    private lateinit var store: SecureDocumentStore
    private lateinit var resolver: ContentResolver
    private lateinit var enhancer: PdfScanEnhancer
    private lateinit var optimizer: RecordingOptimizer
    private lateinit var normalizer: PdfA4Normalizer
    private lateinit var inspector: PdfPageFormatInspector
    private lateinit var sessions: RecordingSessions
    private lateinit var database: FakeArtifactCommitDatabase
    private lateinit var commitStore: GatedCommitStore
    private lateinit var secureFiles: FakeSecureDocumentStore
    private lateinit var recovery: ArtifactCommitJournalRecovery
    private lateinit var creator: DataPendingScanSessionCreator

    @Before
    fun setUp() {
        store = mock()
        resolver = mock()
        enhancer = mock()
        optimizer = RecordingOptimizer()
        normalizer = mock()
        inspector = mock()
        database = FakeArtifactCommitDatabase(clock = { now })
        commitStore = GatedCommitStore(database)
        sessions = RecordingSessions(database)
        secureFiles = FakeSecureDocumentStore()
        listOf("saved.pdf", "cleaned.pdf", "optimized.pdf").forEach(secureFiles::produce)
        whenever(store.createDocumentFile(any())).thenReturn(File("build/test-pending-session/a4-normalized.pdf"))
        whenever(normalizer.normalize(any(), any(), any())).thenReturn(
            PdfA4NormalizationResult.Failure(PdfA4NormalizationFailureReason.PAGE_RENDER_FAILED)
        )
        val dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
        val pipeline = PendingScanArtifactPipeline(
            contentResolver = resolver,
            documentStore = store,
            pdfScanEnhancer = enhancer,
            scanPdfOptimizer = optimizer,
            pdfA4Normalizer = normalizer,
            pdfPageFormatInspector = inspector,
            privacyLogger = PrivacyLogger(),
            dispatchers = dispatchers
        )
        recovery = ArtifactCommitJournalRecovery(
            liveIntents = database.liveIntents,
            journal = database,
            documentStore = secureFiles,
            dispatchers = dispatchers,
            clock = { now },
            graceWindowMillis = ArtifactCommitJournalRecovery.DEFAULT_GRACE_WINDOW_MILLIS
        )
        creator = DataPendingScanSessionCreator(
            pipeline = pipeline,
            checkDocumentCreationCapacity = CheckDocumentCreationCapacityUseCase(
                documentsRepository = mock<DocumentQueries> {
                    on { getDocumentCount() }.thenReturn(MutableStateFlow(0))
                },
                proAccessManager = mock<ProAccessManager> {
                    on { isProUnlockedFlow }.thenReturn(MutableStateFlow(false))
                }
            ),
            pendingScanSessionRepository = sessions,
            committer = DocumentArtifactCommitter(
                liveIntents = database.liveIntents,
                store = commitStore,
                recovery = recovery,
                documentStore = secureFiles,
                dispatchers = dispatchers,
                intentIds = { INTENT_ID }
            ),
            privacyLogger = PrivacyLogger(),
            dispatchers = dispatchers,
            clock = Clock.fixed(Instant.ofEpochMilli(T0), ZoneId.of("UTC"))
        )
    }

    @Test
    fun `scan creates a ready review session that owns its committed staged pdf`() = runTest(dispatcher) {
        givenFastScan()

        val result = creator(scanRequest(reportedPageCount = 1))

        assertTrue(result is PendingScanSessionCreationResult.Success)
        assertEquals(2, (result as PendingScanSessionCreationResult.Success).pageCount)
        val session = sessions.sessions.single()
        assertEquals(result.sessionId, session.sessionId)
        assertEquals(PendingScanSessionStatus.READY_FOR_REVIEW, session.status)
        assertEquals(listOf(ArtifactState.REGISTERED), database.states())
        assertEquals("the journal closes with the session row", emptyList<String>(), database.openIntents())
        assertEquals(listOf(SECURE_COPY), secureFiles.storageKeyFilesLeft())
        assertEquals(listOf(ArtifactKind.STAGED_PDF), secureFiles.copiedKinds)
        // The pipeline's plaintext is a duplicate once the session owns the encrypted copy.
        verify(store).deleteArtifact("saved.pdf")
        assertFalse(secureFiles.exists("saved.pdf"))
    }

    /**
     * Recovery decides ownership by comparing the encoded ref with `pending_scan_sessions.stagedPdfRef`
     * as a string, so the session must hold exactly the codec's form of the committed ref. Any other
     * spelling would let recovery delete a live session's PDF.
     */
    @Test
    fun `the session stores exactly the encoded committed ref`() = runTest(dispatcher) {
        givenFastScan()

        creator(scanRequest())

        assertEquals(COMMITTED_REF, sessions.sessions.single().stagedPdfRef)
        assertEquals(setOf(COMMITTED_REF), database.ownerColumns)
    }

    @Test
    fun `invalid import is rejected before app-private storage work`() = runTest(dispatcher) {
        whenever(resolver.getType(any())).thenReturn("image/png")

        assertEquals(
            PendingScanSessionCreationResult.Failure(PendingScanSessionCreationFailure.IMPORT_NOT_PDF),
            creator(importRequest())
        )
        verify(store, never()).savePdf(any(), any())
        assertTrue(database.states().isEmpty())
    }

    @Test
    fun `validation failure deletes staged artifact and does not create a session`() = runTest(dispatcher) {
        whenever(store.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(inspector.inspect(eq(File("saved.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(a4())
        whenever(store.validatePdf("saved.pdf")).thenReturn(PdfValidationResult.Invalid(PdfValidationError.TooManyPages))

        assertEquals(
            PendingScanSessionCreationResult.Failure(PendingScanSessionCreationFailure.PDF_TOO_MANY_PAGES),
            creator(scanRequest())
        )
        verify(store).deleteArtifact("saved.pdf")
        assertTrue(sessions.sessions.isEmpty())
        assertTrue("nothing is reserved before a valid pdf", database.states().isEmpty())
    }

    @Test
    fun `oversized import is reported as a PDF size validation failure`() = runTest(dispatcher) {
        whenever(store.savePdf(any(), eq("Scan.pdf"))).thenThrow(PdfFileSizeLimitExceededException())

        assertEquals(
            PendingScanSessionCreationResult.Failure(PendingScanSessionCreationFailure.PDF_TOO_LARGE),
            creator(scanRequest())
        )
        assertTrue(sessions.sessions.isEmpty())
    }

    @Test
    fun `a failed copy is a save io error and leaves no ref and no session`() = runTest(dispatcher) {
        givenFastScan()
        secureFiles.failCopyOf(ArtifactKind.STAGED_PDF)

        assertEquals(
            PendingScanSessionCreationResult.Failure(PendingScanSessionCreationFailure.SAVE_IO_ERROR),
            creator(scanRequest())
        )
        assertTrue(sessions.sessions.isEmpty())
        assertEquals(listOf(ArtifactState.DELETED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertEquals(emptyList<String>(), secureFiles.storageKeyFilesLeft())
        verify(store).deleteArtifact("saved.pdf")
    }

    @Test
    fun `a failed reservation is a save io error and creates nothing`() = runTest(dispatcher) {
        givenFastScan()
        database.reserveFailure = IllegalStateException("registry unavailable")

        assertEquals(
            PendingScanSessionCreationResult.Failure(PendingScanSessionCreationFailure.SAVE_IO_ERROR),
            creator(scanRequest())
        )
        assertTrue(sessions.sessions.isEmpty())
        assertTrue(database.states().isEmpty())
        assertEquals(emptyList<String>(), secureFiles.storageKeyFilesLeft())
        verify(store).deleteArtifact("saved.pdf")
    }

    @Test
    fun `session write failure takes the copy back and removes every plaintext artifact`() = runTest(dispatcher) {
        givenHighQualityScan()
        // A non-A4 page: the A4-normalized file becomes the staged pdf, saved and cleaned are obsolete.
        whenever(inspector.inspect(eq(File("cleaned.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(nonA4())
        var normalizedPath: String? = null
        whenever(normalizer.normalize(eq(File("cleaned.pdf")), any(), eq(PdfLayoutPolicy.A4PortraitFit))).thenAnswer {
            normalizedPath = (it.arguments[1] as File).absolutePath.also(secureFiles::produce)
            PdfA4NormalizationResult.SuccessRasterizedA4(1)
        }
        sessions.failOnUpsert = IllegalStateException("db unavailable")

        assertEquals(
            PendingScanSessionCreationResult.Failure(PendingScanSessionCreationFailure.SESSION_SAVE_FAILED),
            creator(scanRequest(PendingScanProcessingMode.HIGH_QUALITY))
        )
        assertTrue(sessions.sessions.isEmpty())
        assertEquals(listOf(ArtifactState.DELETED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertEquals(emptyList<String>(), secureFiles.storageKeyFilesLeft())
        verify(store).deleteArtifact("saved.pdf")
        verify(store).deleteArtifact("cleaned.pdf")
        verify(store).deleteArtifact(requireNotNull(normalizedPath))
        verify(store, times(3)).deleteArtifact(any())
    }

    /**
     * Cancellation, outcome one: the transaction rolled back. Forced by a commit store that throws
     * the cancellation before the row is written - the only way to reach this branch, since the copy
     * does not suspend and the commit itself runs `NonCancellable`.
     */
    @Test
    fun `cancellation before the row is written leaves no session and takes the copy back`() =
        runTest(dispatcher) {
            givenHighQualityScan()
            commitStore.beforeCommitRow = { throw CancellationException("scope cancelled") }

            val thrown = runCatching { creator(scanRequest(PendingScanProcessingMode.HIGH_QUALITY)) }
                .exceptionOrNull()

            assertTrue("cancellation must not become a business outcome", thrown is CancellationException)
            assertTrue(sessions.sessions.isEmpty())
            assertEquals(listOf(ArtifactState.DELETED), database.states())
            assertEquals(emptyList<String>(), database.openIntents())
            assertEquals(emptyList<String>(), secureFiles.storageKeyFilesLeft())
            verify(store).deleteArtifact("saved.pdf")
            verify(store).deleteArtifact("cleaned.pdf")
        }

    /**
     * Cancellation, outcome two: Room already committed. The cancellation still reaches the caller,
     * but the session and its PDF survive; nothing offers the committed ref for take-back.
     */
    @Test
    fun `cancellation after the commit keeps the session and its pdf and cleans the plaintext`() =
        runTest(dispatcher) {
            givenHighQualityScan()
            lateinit var caller: Job
            sessions.onUpsert = { caller.cancel() }

            var returned: PendingScanSessionCreationResult? = null
            caller = launch { returned = creator(scanRequest(PendingScanProcessingMode.HIGH_QUALITY)) }
            caller.join()

            assertTrue("the cancellation reaches the caller", caller.isCancelled)
            assertNull("a cancelled creation returns no result, not even Success", returned)
            assertEquals(COMMITTED_REF, sessions.sessions.single().stagedPdfRef)
            assertEquals(listOf(ArtifactState.REGISTERED), database.states())
            assertEquals(emptyList<String>(), database.openIntents())
            assertEquals("the session's readable pdf survives", listOf(SECURE_COPY), secureFiles.storageKeyFilesLeft())
            assertEquals("a committed ref is never offered for take-back", 0, database.claims)
            verify(store).deleteArtifact("saved.pdf")
            verify(store).deleteArtifact("cleaned.pdf")
        }

    /**
     * A kill after the copy and before the owning write: reproduced as the state a restart finds -
     * the commit never reaches its transaction - rather than as an exception the creator could
     * handle. Recovery leaves the unowned copy alone inside the grace window and takes it back on
     * the first pass after it. The restarted process has its own, empty set of live commits: the
     * dead one's intent is not among them (SEC2h-b0).
     */
    @Test
    fun `a kill between the copy and the session write is recovered after the grace window`() =
        runTest(dispatcher) {
            givenFastScan()
            val neverOpens = CompletableDeferred<Unit>()
            commitStore.beforeCommitRow = { neverOpens.await() }
            // The process that dies: nothing ever resumes it.
            CoroutineScope(dispatcher).launch { creator(scanRequest()) }
            testScheduler.advanceUntilIdle()

            assertTrue(sessions.sessions.isEmpty())
            assertEquals(listOf(ArtifactState.REGISTERED), database.states())
            assertEquals(1, database.openIntents().size)
            assertEquals(listOf(SECURE_COPY), secureFiles.storageKeyFilesLeft())

            val restarted = ArtifactCommitJournalRecovery(
                journal = database,
                documentStore = secureFiles,
                dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher),
                clock = { now },
                graceWindowMillis = ArtifactCommitJournalRecovery.DEFAULT_GRACE_WINDOW_MILLIS,
                liveIntents = LiveCommitIntents()
            )
            now = T0 + ArtifactCommitJournalRecovery.DEFAULT_GRACE_WINDOW_MILLIS - 1
            val early = restarted.recover()
            assertEquals(0, early.recovered)
            assertEquals(1, early.deferred)
            assertEquals("inside the grace window the copy stays", listOf(SECURE_COPY), secureFiles.storageKeyFilesLeft())
            assertEquals(listOf(ArtifactState.REGISTERED), database.states())

            now = T0 + ArtifactCommitJournalRecovery.DEFAULT_GRACE_WINDOW_MILLIS
            val due = restarted.recover()
            assertEquals(1, due.recovered)
            assertEquals(0, due.remaining)
            assertEquals(emptyList<String>(), secureFiles.storageKeyFilesLeft())
            assertEquals(listOf(ArtifactState.DELETED), database.states())
            assertEquals(emptyList<String>(), database.openIntents())
        }

    @Test
    fun `optimization replaces staged pdf and releases original only after session write`() = runTest(dispatcher) {
        whenever(store.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        optimizer.nextResult = ScanPdfOptimizationResult.Optimized("optimized.pdf", 4_000_000, 1_700_000, 2)
        whenever(inspector.inspect(eq(File("optimized.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(a4())
        whenever(store.validatePdf("optimized.pdf")).thenReturn(PdfValidationResult.Valid(2, 1_700_000))
        var originalDeletedBeforeSessionWrite: Boolean? = null
        sessions.onUpsert = {
            originalDeletedBeforeSessionWrite =
                mockingDetails(store).invocations.any { it.method.name == "deleteArtifact" }
        }

        assertTrue(creator(scanRequest()) is PendingScanSessionCreationResult.Success)
        assertEquals(
            "the original plaintext stays until the session that replaces it is written",
            false,
            originalDeletedBeforeSessionWrite
        )
        assertEquals(COMMITTED_REF, sessions.sessions.single().stagedPdfRef)
        assertTrue("the optimized pdf is what was adopted", secureFiles.deleted.contains("optimized.pdf"))
        verify(store).deleteArtifact("saved.pdf")
        verify(store).deleteArtifact("optimized.pdf")
    }

    private fun givenFastScan() {
        whenever(store.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(inspector.inspect(eq(File("saved.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(a4())
        whenever(store.validatePdf("saved.pdf")).thenReturn(PdfValidationResult.Valid(2, 10))
    }

    /** saved.pdf -> cleaned.pdf, so the pipeline leaves an obsolete plaintext besides the staged one. */
    private suspend fun givenHighQualityScan() {
        whenever(store.savePdf(any(), eq("Scan.pdf"))).thenReturn("saved.pdf")
        whenever(enhancer.enhanceScannedPdf("saved.pdf")).thenReturn(ScanCleanupResult.Enhanced("cleaned.pdf"))
        whenever(inspector.inspect(eq(File("cleaned.pdf")), eq(PdfLayoutPolicy.A4PortraitFit))).thenReturn(a4())
        whenever(store.validatePdf(any())).thenReturn(PdfValidationResult.Valid(1, 10))
    }

    private fun scanRequest(
        processingMode: PendingScanProcessingMode = PendingScanProcessingMode.FAST,
        reportedPageCount: Int? = 1
    ) = PendingScanSessionCreationRequest(
        requestedName = "Scan",
        fallbackFileName = "Scan.pdf",
        sourceUri = OperationalUri.from(mock<Uri>()),
        reportedPageCount = reportedPageCount,
        sourceType = PendingScanSourceType.SCAN,
        requiresSignature = false,
        processingMode = processingMode
    )

    private fun importRequest() = PendingScanSessionCreationRequest(
        requestedName = null,
        fallbackFileName = "Import.pdf",
        sourceUri = OperationalUri.from(mock<Uri>()),
        reportedPageCount = null,
        sourceType = PendingScanSourceType.IMPORT,
        requiresSignature = false
    )

    private fun a4() = PdfPageFormatInspection(1, true, true, false, false, false, 0, 0)
    private fun nonA4() = PdfPageFormatInspection(1, false, false, false, false, false, 1, 120)

    private companion object {
        const val T0 = 1_000_000L
        const val INTENT_ID = "intent-1"
        /** The fake database's first minted id, in the codec's form. */
        const val COMMITTED_REF = "spdf:00000000-0000-4000-8000-000000000001"
        const val SECURE_COPY = "/secure/spdf/spdf-00000000-0000-4000-8000-000000000001"
    }
}

/** The fake database's transactions, with a hook that runs before the committing transaction. */
private class GatedCommitStore(private val database: FakeArtifactCommitDatabase) : ArtifactCommitStore {
    var beforeCommitRow: (suspend () -> Unit)? = null

    override suspend fun reserve(intentId: String, kinds: List<ArtifactKind>): List<ReservedArtifact> =
        database.reserve(intentId, kinds)

    override suspend fun <T : Any> commitRow(intentId: String, artifacts: Int, writeRow: suspend () -> T?): T? {
        beforeCommitRow?.invoke()
        return database.commitRow(intentId, artifacts, writeRow)
    }
}

/**
 * Sessions written inside the fake transaction. The staged ref goes into the database's owner
 * columns, which is what the fake's claim compares against - the role `pending_scan_sessions`
 * plays for the real recovery.
 */
private class RecordingSessions(private val database: FakeArtifactCommitDatabase) : PendingScanSessionRepository {
    val sessions = mutableListOf<PendingScanSession>()
    var failOnUpsert: Exception? = null
    var onUpsert: (() -> Unit)? = null

    override suspend fun upsertSession(session: PendingScanSession) {
        failOnUpsert?.let { throw it }
        sessions += session
        session.stagedPdfRef?.let { database.ownerColumns += it }
        onUpsert?.invoke()
    }

    override suspend fun getSession(sessionId: String): PendingScanSession? =
        sessions.firstOrNull { it.sessionId == sessionId }

    override fun observeSession(sessionId: String): Flow<PendingScanSession?> = emptyFlow()
    override suspend fun updateStatus(sessionId: String, status: PendingScanSessionStatus, errorCode: String?, updatedAt: Long) = Unit
    override suspend fun markSessionActive(sessionId: String, lastOpenedAt: Long, activeLeaseUntil: Long) = Unit
    override suspend fun deleteSession(sessionId: String) = Unit
    override suspend fun cleanupExpiredSessions(nowMillis: Long) = PendingScanSessionCleanupResult(0)
}

private class RecordingOptimizer : ScanPdfOptimizer {
    var nextResult: ScanPdfOptimizationResult =
        ScanPdfOptimizationResult.Skipped(ScanPdfOptimizationReason.Disabled)

    override suspend fun optimizeScannedPdf(inputPath: String): ScanPdfOptimizationResult = nextResult
}
