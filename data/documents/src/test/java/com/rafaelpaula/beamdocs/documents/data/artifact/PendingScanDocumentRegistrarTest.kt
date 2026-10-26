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
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactReadPathResolver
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
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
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
    private lateinit var dao: DocumentsDao
    private lateinit var sessionDao: PendingScanSessionDao
    private lateinit var registrar: PendingScanDocumentRegistrar

    @Before
    fun setUp() {
        database = FakeArtifactCommitDatabase()
        documentStore = FakeSecureDocumentStore()
        artifactStore = FakeDocumentArtifactStore()
        artifacts = FakePendingScanArtifactAccess()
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
            committer = DocumentArtifactCommitter(
                store = database,
                recovery = ArtifactCommitJournalRecovery(
                    journal = database,
                    documentStore = documentStore,
                    dispatchers = dispatchers(),
                    clock = { NOW },
                    graceWindowMillis = 0L
                ),
                documentStore = documentStore,
                dispatchers = dispatchers(),
                intentIds = { INTENT_ID }
            )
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
    fun `a legacy session renders from the promoted copy its own promotion consumed`() =
        runTest(dispatcher) {
            // `securePdf` encrypts the staged plaintext and deletes it, so by the time the render
            // happens the staged artifact is gone and only the promoted copy holds the bytes. The
            // locator it produced is a file path — and it never leaves this layer.
            givenSession()
            artifacts.promotesTo(LEGACY_PROMOTED_PATH)
            artifactStore.missing(STAGED_REF)
            documentStore.produce(LEGACY_PROMOTED_PATH)
            documentStore.rendersThumbnail(LEGACY_PROMOTED_PATH, RENDERED_THUMBNAIL)
            val written = captureWrittenEntity()

            assertCreated(registrar.savePendingDocument(SESSION_ID))

            assertTrue(ArtifactRefCodec.looksLikeRef(written().thumbnailUri))
            assertEquals(LEGACY_PROMOTED_PATH, written().fileUri)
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
            whenever(dao.getPendingBySessionId(SESSION_ID)).thenReturn(
                null,
                entity(id = DOCUMENT_ID, thumbnailUri = ArtifactRefCodec.encode(THUMBNAIL_REF))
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

    private fun assertCreated(result: PendingScanDocumentResult): PendingScanDocumentResult.Created {
        assertTrue("expected a created row, was $result", result is PendingScanDocumentResult.Created)
        return result as PendingScanDocumentResult.Created
    }

    private suspend fun givenSession() {
        whenever(sessionDao.getById(SESSION_ID)).thenReturn(session())
        whenever(sessionDao.finalizeIfUnclaimed(any(), any(), anyOrNull(), any())).thenReturn(1)
    }

    private suspend fun captureWrittenEntity(): () -> DocumentEntity {
        var captured: DocumentEntity? = null
        whenever(dao.insertPendingSessionDocument(any())).thenAnswer { invocation ->
            captured = invocation.arguments[0] as DocumentEntity
            DOCUMENT_ID
        }
        whenever(sessionDao.finalizeIfUnclaimed(any(), any(), anyOrNull(), any())).thenReturn(1)
        return { requireNotNull(captured) { "the row was never written" } }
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

    private fun entity(id: Long, thumbnailUri: String?): DocumentEntity = DocumentEntity(
        id = id,
        fileName = "Scan.pdf",
        fileUri = PROMOTED_PDF,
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
        val locators = LegacyArtifactLocatorResolver(registry = registry)
        return DocumentArtifactPaths(
            locators,
            ArtifactReadPathResolver(
                locators = locators,
                materializedPaths = ArtifactStoragePathResolver(registry, documentStore),
                materialization = object : ArtifactMaterializationScheduler {
                    override fun enqueue() = Unit
                }
            )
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

        override suspend fun register(stagedPath: String): String? = null

        override suspend fun promoteToDocumentPdf(sessionId: String, stored: String?): String? {
            promotions += 1
            return promoted
        }

        override suspend fun remove(stored: String?, kind: ArtifactKind) {
            kotlin.coroutines.coroutineContext.ensureActive()
            removed += stored to kind
        }

        override suspend fun removeStagedPdf(sessionId: String, stored: String?) {
            removed += stored to ArtifactKind.STAGED_PDF
        }

        override suspend fun releaseStagedPdf(sessionId: String, stored: String?): Boolean = true

        override suspend fun releaseThumbnail(stored: String?): Boolean = true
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
        const val LEGACY_PROMOTED_PATH = "/secure/legacy-promoted.pdf"
        const val STAGED_READABLE = "/plain/staged-readable.pdf"
        const val RENDERED_THUMBNAIL = "/plain/staged-thumb.jpg"
        val STAGED_REF = StagedPdfRef(ArtifactId("11111111-1111-1111-1111-111111111111"))
        val THUMBNAIL_REF =
            DocumentThumbnailRef(ArtifactId("22222222-2222-4222-8222-222222222222"))
    }
}
