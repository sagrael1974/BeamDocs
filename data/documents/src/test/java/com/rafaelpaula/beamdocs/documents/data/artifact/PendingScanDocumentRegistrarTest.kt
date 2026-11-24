package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.ArtifactTransitionResult
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.ArtifactFailure
import com.rafaelpaula.beamdocs.core.file.ArtifactReadResult
import com.rafaelpaula.beamdocs.core.file.ArtifactWriteResult
import com.rafaelpaula.beamdocs.core.file.DocumentArtifactStore
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionDao
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactOwnerReferenceDao
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactStoragePathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.PendingScanArtifactAccess
import com.rafaelpaula.beamdocs.documents.domain.migration.ArtifactMaterializationScheduler
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.model.StagedPreviewSource
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanDocumentResult
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ensureActive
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
import org.mockito.kotlin.mock
import org.mockito.kotlin.mockingDetails
import org.mockito.kotlin.whenever

/**
 * The pending-scan half of the ref-first commit (S0-c1b).
 *
 * Two things are pinned here that the flow used to get wrong. One: the thumbnail reaches
 * `documents.thumbnailUri` as a ref or not at all, and failing to render one never costs the user
 * the document. Two: the promoted PDF never leaves this class as a value — it is produced, owned and
 * taken back inside a single call, which is what keeps a legacy session's file path out of `:app`.
 */
class PendingScanDocumentRegistrarTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var database: FakeArtifactCommitDatabase
    private lateinit var documentStore: FakeSecureDocumentStore
    private lateinit var artifactStore: FakeDocumentArtifactStore
    private lateinit var artifacts: FakePendingScanArtifactAccess
    private lateinit var owners: FakeOwnerReferences
    private val logger = mock<PrivacyLogger>()
    private lateinit var dao: DocumentsDao
    private lateinit var sessionDao: PendingScanSessionDao
    private lateinit var registrar: PendingScanDocumentRegistrar

    @Before
    fun setUp() {
        database = FakeArtifactCommitDatabase()
        documentStore = FakeSecureDocumentStore()
        artifactStore = FakeDocumentArtifactStore()
        artifacts = FakePendingScanArtifactAccess()
        owners = FakeOwnerReferences(database)
        dao = mock()
        sessionDao = mock()
        registrar = PendingScanDocumentRegistrar(
            dao = dao,
            sessionDao = sessionDao,
            artifacts = artifacts,
            thumbnails = PendingScanThumbnailRenderer(
                artifactStore = artifactStore,
                artifactPaths = documentArtifactPaths(),
                documentStore = documentStore,
                dispatchers = dispatchers(),
                privacyLogger = PrivacyLogger()
            ),
            ownerReferences = owners,
            privacyLogger = logger,
            committer = DocumentArtifactCommitter(
                liveIntents = database.liveIntents,
                store = database,
                recovery = ArtifactCommitJournalRecovery(
                    liveIntents = database.liveIntents,
                    journal = database,
                    documentStore = documentStore,
                    dispatchers = dispatchers(),
                    clock = { NOW },
                    graceWindowMillis = 0L
                ),
                documentStore = documentStore,
                dispatchers = dispatchers(),
                intentIds = { INTENT_ID }
            ),
            clock = SystemDefaultZoneClock
        )
    }

    @Test
    fun `cancellation during render removes promotion in an active cleanup context`() = runTest(dispatcher) {
        givenSession()
        val entered = CompletableDeferred<Unit>()
        artifactStore.beforeRead = {
            entered.complete(Unit)
            awaitCancellation()
        }
        val job = launch { registrar.savePendingDocument(SESSION_ID) }
        entered.await()
        job.cancelAndJoin()
        assertTrue(job.isCancelled)
        assertEquals(listOf(PROMOTED_PDF to ArtifactKind.DOCUMENT_PDF), artifacts.removed)
        assertEquals(emptyList<ArtifactState>(), database.states())
    }

    @Test
    fun `the staged pdf is promoted and its thumbnail reaches the row as a ref`() = runTest(dispatcher) {
        givenSession()
        artifactStore.readable(STAGED_REF, STAGED_READABLE)
        documentStore.rendersThumbnail(STAGED_READABLE, RENDERED_THUMBNAIL)
        val written = captureWrittenEntity()

        val result = assertCreated(registrar.savePendingDocument(SESSION_ID))

        assertEquals(DOCUMENT_ID, result.documentId)
        assertEquals(
            "the data layer owns the stored representation of the thumbnail ref",
            true,
            ArtifactRefCodec.looksLikeRef(written().thumbnailUri)
        )
        assertEquals(PROMOTED_PDF, written().fileUri)
        assertEquals(listOf(ArtifactState.REGISTERED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertTrue(
            "the rendered file is a duplicate once the row owns the copy",
            RENDERED_THUMBNAIL in documentStore.deleted
        )
    }

    @Test
    fun `no thumbnail still saves the document and reserves nothing`() = runTest(dispatcher) {
        givenSession()
        artifactStore.missing(STAGED_REF)

        val written = captureWrittenEntity()
        val saved = registrar.savePendingDocument(SESSION_ID)

        assertEquals(PendingScanDocumentResult.Created(DOCUMENT_ID), saved)
        assertNull(written().thumbnailUri)
        assertEquals(
            "nothing was adopted, so nothing may be minted or journalled",
            emptyList<ArtifactState>(),
            database.states()
        )
        assertEquals(emptyList<String>(), database.openIntents())
    }

    @Test
    fun `a staged pdf that cannot be promoted saves nothing`() = runTest(dispatcher) {
        givenSession()
        artifacts.promotesTo(null)

        val saved = registrar.savePendingDocument(SESSION_ID)

        assertEquals(PendingScanDocumentResult.PdfUnavailable, saved)
        assertEquals(emptyList<ArtifactState>(), database.states())
        assertEquals(emptyList<Pair<String?, ArtifactKind>>(), artifacts.removed)
    }

    @Test
    fun `a declined row takes back both the render and the promoted pdf`() = runTest(dispatcher) {
        givenSession()
        artifactStore.readable(STAGED_REF, STAGED_READABLE)
        documentStore.rendersThumbnail(STAGED_READABLE, RENDERED_THUMBNAIL)
        whenever(dao.insertPendingSessionDocument(any())).thenReturn(-1L)

        val saved = registrar.savePendingDocument(SESSION_ID)

        assertEquals(PendingScanDocumentResult.NotWritten, saved)
        assertEquals(listOf(ArtifactState.DELETED), database.states())
        assertEquals(emptyList<String>(), database.openIntents())
        assertTrue(RENDERED_THUMBNAIL in documentStore.deleted)
        assertEquals(
            "a document artifact no row owns is this call's to take back",
            listOf<Pair<String?, ArtifactKind>>(PROMOTED_PDF to ArtifactKind.DOCUMENT_PDF),
            artifacts.removed
        )
        assertEquals(
            "the copy the committer made must not outlive the commit either",
            emptyList<String>(),
            documentStore.storageKeyFilesLeft()
        )
    }

    @Test
    fun `a session that already has its row promotes nothing`() = runTest(dispatcher) {
        givenSession()
        whenever(dao.getPendingBySessionId(SESSION_ID)).thenReturn(
            entity(id = DOCUMENT_ID, thumbnailUri = ArtifactRefCodec.encode(THUMBNAIL_REF))
        )

        val saved = registrar.savePendingDocument(SESSION_ID)

        assertEquals(PendingScanDocumentResult.Existing(DOCUMENT_ID), saved)
        assertEquals(
            "a second promotion would be an artifact no row ever points at",
            0,
            artifacts.promotions
        )
        assertEquals(emptyList<ArtifactState>(), database.states())
    }

    @Test
    fun `insert collision returns the canonical row and retires only losing artifacts`() =
        runTest(dispatcher) {
            givenSession()
            artifactStore.readable(STAGED_REF, STAGED_READABLE)
            documentStore.rendersThumbnail(STAGED_READABLE, RENDERED_THUMBNAIL)
            whenever(dao.insertPendingSessionDocument(any())).thenReturn(-1L)
            // The winner promoted its own copy of the staged PDF, so the canonical row owns a
            // different locator from the one this losing call produced.
            database.ownerColumns += CANONICAL_PDF
            whenever(dao.getPendingBySessionId(SESSION_ID)).thenReturn(
                null,
                entity(
                    id = DOCUMENT_ID,
                    thumbnailUri = ArtifactRefCodec.encode(THUMBNAIL_REF),
                    fileUri = CANONICAL_PDF
                )
            )

            val result = registrar.savePendingDocument(SESSION_ID)

            assertEquals(PendingScanDocumentResult.Existing(DOCUMENT_ID), result)
            assertEquals(listOf(ArtifactState.DELETED), database.states())
            assertEquals(emptyList<String>(), database.openIntents())
            assertTrue(RENDERED_THUMBNAIL in documentStore.deleted)
            assertEquals(
                listOf(PROMOTED_PDF to ArtifactKind.DOCUMENT_PDF),
                artifacts.removed
            )
            assertEquals(emptyList<String>(), documentStore.storageKeyFilesLeft())
        }

    /**
     * SEC2h-0, path (a): with a thumbnail, the committer delivers a cancellation that arrived during
     * the commit through its `ensureActive()` after the row is written.
     */
    @Test
    fun `cancellation after the row committed with a thumbnail keeps the document pdf`() =
        runTest(dispatcher) {
            givenRenderableStagedPdf()
            lateinit var caller: Job
            givenRowInsertThat(duringCommit = { caller.cancel() })
            caller = launch { registrar.savePendingDocument(SESSION_ID) }
            caller.join()

            assertCommittedPdfKept(caller)
            assertEquals(listOf(ArtifactState.REGISTERED), database.states())
            assertTrue(
                "the plaintext render is a duplicate of the committed thumbnail",
                RENDERED_THUMBNAIL in documentStore.deleted
            )
        }

    /**
     * SEC2h-0, path (b): without a thumbnail the committer's empty-sources path hands the row
     * callback to the store directly, and Room can commit the row and still resume the cancelled
     * caller with the exception.
     */
    @Test
    fun `cancellation after the row committed without a thumbnail keeps the document pdf`() =
        runTest(dispatcher) {
            artifactStore.missing(STAGED_REF)
            lateinit var caller: Job
            givenRowInsertThat(duringCommit = { caller.cancel() })
            caller = launch { registrar.savePendingDocument(SESSION_ID) }
            caller.join()

            assertCommittedPdfKept(caller)
            assertEquals(emptyList<ArtifactState>(), database.states())
        }

    @Test
    fun `cancellation with a row the transaction rolled back still removes the promoted pdf`() =
        runTest(dispatcher) {
            artifactStore.missing(STAGED_REF)
            lateinit var caller: Job
            // The insert ran, but the session was claimed elsewhere: the whole transaction rolls back.
            givenRowInsertThat(duringCommit = { caller.cancel() }, finalized = { 0 })
            caller = launch { registrar.savePendingDocument(SESSION_ID) }
            caller.join()

            assertTrue(caller.isCancelled)
            assertPromotedPdfRemoved()
        }

    @Test
    fun `a failure after the insert rolls the row back and removes the promoted pdf`() =
        runTest(dispatcher) {
            givenRenderableStagedPdf()
            givenRowInsertThat(duringCommit = {}, finalized = { throw IllegalStateException("disk full") })

            val thrown = runCatching { registrar.savePendingDocument(SESSION_ID) }.exceptionOrNull()

            assertTrue("the failure propagates, was $thrown", thrown is IllegalStateException)
            assertPromotedPdfRemoved()
            assertEquals(listOf(ArtifactState.DELETED), database.states())
            assertTrue(RENDERED_THUMBNAIL in documentStore.deleted)
        }

    @Test
    fun `an owner check that fails keeps the promoted pdf`() = runTest(dispatcher) {
        givenSession()
        artifactStore.missing(STAGED_REF)
        whenever(dao.insertPendingSessionDocument(any())).thenReturn(-1L)
        owners.failure = IllegalStateException("database closed")

        val saved = registrar.savePendingDocument(SESSION_ID)

        assertEquals(PendingScanDocumentResult.NotWritten, saved)
        assertEquals(
            "a file nothing names is recoverable; a document without its PDF is not",
            emptyList<Pair<String?, ArtifactKind>>(),
            artifacts.removed
        )
        assertTrue(artifacts.isReadable(PROMOTED_PDF))
        val warnings = mockingDetails(logger).invocations.filter { it.method.name.startsWith("warn") }
        assertEquals(
            "one code-only warning",
            listOf("pending_finalize_owner_check_failed"),
            warnings.map { it.arguments[0].toString() }
        )
        val logged = warnings.flatMap { invocation -> invocation.arguments.map { it.toString() } }
        assertTrue(
            "the warning carries no ref, locator or exception message",
            logged.none { "dpdf:" in it || PROMOTED_PDF in it || "database closed" in it }
        )
    }

    private fun assertCreated(result: PendingScanDocumentResult): PendingScanDocumentResult.Created {
        assertTrue("expected a created row, was $result", result is PendingScanDocumentResult.Created)
        return result as PendingScanDocumentResult.Created
    }

    private suspend fun givenSession() {
        whenever(sessionDao.getById(SESSION_ID)).thenReturn(session())
        whenever(sessionDao.finalizeIfUnclaimed(any(), any(), any())).thenReturn(1)
    }

    private suspend fun captureWrittenEntity(): () -> DocumentEntity {
        var captured: DocumentEntity? = null
        whenever(dao.insertPendingSessionDocument(any())).thenAnswer { invocation ->
            captured = invocation.arguments[0] as DocumentEntity
            database.ownerColumns += requireNotNull(captured).fileUri
            DOCUMENT_ID
        }
        whenever(sessionDao.finalizeIfUnclaimed(any(), any(), any())).thenReturn(1)
        return { requireNotNull(captured) { "the row was never written" } }
    }

    /**
     * The row insert as the transaction sees it: the owner column is written, then [duringCommit]
     * runs (a test cancels the caller there), then the session is finalized - or not, which rolls
     * the insert back with the rest of the transaction.
     */
    private suspend fun givenRowInsertThat(duringCommit: () -> Unit, finalized: () -> Int = { 1 }) {
        whenever(sessionDao.getById(SESSION_ID)).thenReturn(session())
        whenever(dao.insertPendingSessionDocument(any())).thenAnswer { invocation ->
            database.ownerColumns += (invocation.arguments[0] as DocumentEntity).fileUri
            duringCommit()
            DOCUMENT_ID
        }
        whenever(sessionDao.finalizeIfUnclaimed(any(), any(), any())).thenAnswer { finalized() }
    }

    private fun givenRenderableStagedPdf() {
        artifactStore.readable(STAGED_REF, STAGED_READABLE)
        documentStore.rendersThumbnail(STAGED_READABLE, RENDERED_THUMBNAIL)
    }

    private fun assertCommittedPdfKept(caller: Job) {
        assertTrue("the cancellation still reaches the caller", caller.isCancelled)
        assertTrue("the document row was committed", PROMOTED_PDF in database.ownerColumns)
        assertEquals(
            "a PDF a committed row owns is never taken back",
            emptyList<Pair<String?, ArtifactKind>>(),
            artifacts.removed
        )
        assertTrue("the committed document's PDF still opens", artifacts.isReadable(PROMOTED_PDF))
    }

    private fun assertPromotedPdfRemoved() {
        assertTrue("no row owns the promoted PDF", PROMOTED_PDF !in database.ownerColumns)
        assertEquals(listOf(PROMOTED_PDF to ArtifactKind.DOCUMENT_PDF), artifacts.removed)
        assertFalse(artifacts.isReadable(PROMOTED_PDF))
    }

    private fun session(): PendingScanSessionEntity = PendingScanSessionEntity(
        sessionId = SESSION_ID,
        sourceType = PendingScanSessionSourceType.SCAN,
        stagedPdfRef = "spdf:staged",
        displayName = "Scan.pdf",
        pageCount = 2,
        fileSizeBytes = 1_024L,
        requiresSignature = true,
        status = PendingScanSessionStatus.FINALIZING,
        createdAt = NOW,
        updatedAt = NOW
    )

    private fun entity(
        id: Long,
        thumbnailUri: String?,
        fileUri: String = PROMOTED_PDF
    ): DocumentEntity = DocumentEntity(
        id = id,
        fileName = "Scan.pdf",
        fileUri = fileUri,
        thumbnailUri = thumbnailUri,
        createdAt = NOW,
        pageCount = 2,
        isPending = true,
        pendingSessionId = SESSION_ID
    )

    /**
     * The real dual-read resolver rather than a stand-in: a legacy locator has to be classified as
     * one for the fallback render to reach it at all.
     */
    private fun documentArtifactPaths(): DocumentArtifactPaths {
        val registry: ArtifactRegistry = mock()
        val locators = LegacyArtifactLocatorResolver()
        return DocumentArtifactPaths(
            locators,
            ArtifactStoragePathResolver(registry, documentStore)
        )
    }

    private fun dispatchers() = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)

    /** Staging as the registrar sees it: a ref to render from, a promotion, and a way back. */
    private class FakePendingScanArtifactAccess : PendingScanArtifactAccess {
        val removed = mutableListOf<Pair<String?, ArtifactKind>>()
        var promotions = 0
            private set
        private var promoted: String? = PROMOTED_PDF

        fun promotesTo(locator: String?) {
            promoted = locator
        }

        override suspend fun stagedPdfPath(stored: String?): String? = null

        override suspend fun stagedPreviewSource(stored: String?): StagedPreviewSource =
            StagedPreviewSource.Unavailable

        override suspend fun stagedPdfRef(sessionId: String, stored: String?): StagedPdfRef? =
            STAGED_REF

        private val documentPdfs = mutableSetOf<String>()

        /** Whether the promoted document PDF [locator] still has its bytes. */
        fun isReadable(locator: String): Boolean = locator in documentPdfs

        override suspend fun promoteToDocumentPdf(sessionId: String, stored: String?): String? {
            promotions += 1
            promoted?.let { documentPdfs += it }
            return promoted
        }

        override suspend fun remove(stored: String?, kind: ArtifactKind) {
            kotlin.coroutines.coroutineContext.ensureActive()
            removed += stored to kind
            documentPdfs -= stored.orEmpty()
        }

        override suspend fun removeStagedPdf(sessionId: String, stored: String?) {
            removed += stored to ArtifactKind.STAGED_PDF
        }

        override suspend fun releaseStagedPdf(sessionId: String, stored: String?): Boolean = true

        override suspend fun releaseThumbnail(stored: String?): Boolean = true
    }

    /**
     * The owner query over the fake database's committed owner columns, which its transaction
     * rolls back with a declined or throwing row - so "owned" means committed, as it does in Room.
     */
    private class FakeOwnerReferences(private val database: FakeArtifactCommitDatabase) :
        ArtifactOwnerReferenceDao {
        var failure: Exception? = null

        override suspend fun documentsReference(ref: String): Boolean {
            failure?.let { throw it }
            return ref in database.ownerColumns
        }

        override suspend fun pendingScanSessionsReference(ref: String): Boolean = false

        override suspend fun ocrArtifactsReference(ref: String): Boolean = false
    }

    /** Only the read the renderer performs is real here; the rest of the contract is unused. */
    private class FakeDocumentArtifactStore : DocumentArtifactStore {
        var beforeRead: suspend () -> Unit = {}
        private val paths = mutableMapOf<ArtifactRef, String>()

        fun readable(ref: ArtifactRef, path: String) {
            paths[ref] = path
        }

        fun missing(ref: ArtifactRef) {
            paths -= ref
        }

        override suspend fun <T> withReadableArtifact(
            ref: ArtifactRef,
            purpose: ReadablePdfPurpose,
            block: suspend (File) -> T
        ): ArtifactReadResult<T> {
            beforeRead()
            val path = paths[ref] ?: return ArtifactReadResult.Missing
            return ArtifactReadResult.Success(block(File(path)))
        }

        override suspend fun verify(ref: ArtifactRef): ArtifactState = ArtifactState.AVAILABLE

        override suspend fun plaintextSizeOf(ref: ArtifactRef): Long? = null

        override suspend fun promoteStaged(
            ref: StagedPdfRef,
            kind: ArtifactKind
        ): ArtifactWriteResult = ArtifactWriteResult.Failed(ArtifactFailure.UNREADABLE)

        override suspend fun delete(ref: ArtifactRef): ArtifactTransitionResult =
            ArtifactTransitionResult.Applied(ArtifactState.DELETED)
    }

    private companion object {
        const val SESSION_ID = "session-1"
        const val INTENT_ID = "intent-1"
        const val NOW = 1_000L
        const val DOCUMENT_ID = 42L
        const val PROMOTED_PDF = "dpdf:33333333-3333-4333-8333-333333333333"
        const val CANONICAL_PDF = "dpdf:44444444-4444-4444-8444-444444444444"
        const val STAGED_READABLE = "/plain/staged-readable.pdf"
        const val RENDERED_THUMBNAIL = "/plain/staged-thumb.jpg"
        val STAGED_REF = StagedPdfRef(ArtifactId("11111111-1111-1111-1111-111111111111"))
        val THUMBNAIL_REF =
            DocumentThumbnailRef(ArtifactId("22222222-2222-4222-8222-222222222222"))
    }
}
