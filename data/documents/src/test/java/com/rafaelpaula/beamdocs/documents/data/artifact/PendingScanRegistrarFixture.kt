package com.rafaelpaula.beamdocs.documents.data.artifact

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.ArtifactTransitionResult
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.ArtifactReadResult
import com.rafaelpaula.beamdocs.core.file.DocumentArtifactStore
import com.rafaelpaula.beamdocs.core.file.ReadablePdfPurpose
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionDao
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactCommitJournalRecovery
import com.rafaelpaula.beamdocs.documents.data.local.artifact.PendingScanArtifactAccess
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.model.StagedPreviewSource
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

/**
 * The registrar over the hand-built commit database, shared by the registrar's JVM tests.
 *
 * The staged PDF is a real file of [FakeSecureDocumentStore] (so the committer can copy it), the
 * render comes from the staged ref through [FakeDocumentArtifactStore], and the row insert writes
 * the owner columns the fake transaction rolls back - so "owned" means committed, as in Room.
 */
internal class PendingScanRegistrarFixture(dispatcher: CoroutineDispatcher) {
    val database = FakeArtifactCommitDatabase()
    val documentStore = FakeSecureDocumentStore()
    val artifactStore = FakeDocumentArtifactStore()
    val artifacts = FakePendingScanArtifactAccess()
    val dao: DocumentsDao = mock()
    val sessionDao: PendingScanSessionDao = mock()
    val logger: PrivacyLogger = mock()
    private val dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
    private var intents = 0

    val committer = DocumentArtifactCommitter(
        liveIntents = database.liveIntents,
        store = database,
        recovery = recoveryWith(database.liveIntents, clock = { NOW }, graceWindowMillis = 0L),
        documentStore = documentStore,
        dispatchers = dispatchers,
        intentIds = { "intent-${++intents}" }
    )

    val registrar = PendingScanDocumentRegistrar(
        dao = dao,
        sessionDao = sessionDao,
        artifacts = artifacts,
        thumbnails = PendingScanThumbnailRenderer(
            artifactStore = artifactStore,
            documentStore = documentStore,
            dispatchers = dispatchers,
            privacyLogger = logger
        ),
        committer = committer,
        clock = SystemDefaultZoneClock
    )

    /** The written row, once [givenRowInsert] captured it. */
    var written: DocumentEntity? = null
        private set

    init {
        documentStore.produce(STAGED_PATH)
    }

    /** A recovery pass over the same journal, with its own live registry: a restarted process. */
    fun recoveryWith(
        liveIntents: LiveCommitIntents,
        clock: () -> Long,
        graceWindowMillis: Long
    ) = ArtifactCommitJournalRecovery(
        liveIntents = liveIntents,
        journal = database,
        documentStore = documentStore,
        dispatchers = dispatchers,
        clock = clock,
        graceWindowMillis = graceWindowMillis
    )

    fun givenRenderableStagedPdf() {
        artifactStore.readable(STAGED_REF, STAGED_READABLE)
        documentStore.rendersThumbnail(STAGED_READABLE, RENDERED_THUMBNAIL)
    }

    /**
     * The row insert as the transaction sees it: the owner columns are written, then
     * [duringCommit] runs (a test cancels the caller there), then [inserted] decides the id and
     * [finalized] the session claim - `-1` or `0` declines, which rolls the insert back.
     */
    suspend fun givenRowInsert(
        duringCommit: () -> Unit = {},
        inserted: () -> Long = { DOCUMENT_ID },
        finalized: () -> Int = { 1 }
    ) {
        whenever(sessionDao.getById(SESSION_ID)).thenReturn(session())
        whenever(dao.insertPendingSessionDocument(any())).thenAnswer { invocation ->
            val entity = invocation.arguments[0] as DocumentEntity
            val id = inserted()
            if (id != -1L) {
                written = entity
                database.ownerColumns += entity.fileUri
                entity.thumbnailUri?.let { database.ownerColumns += it }
            }
            duringCommit()
            id
        }
        whenever(sessionDao.finalizeIfUnclaimed(any(), any(), any())).thenAnswer { finalized() }
    }

    fun writtenPdf(): String = requireNotNull(written) { "the row was never written" }.fileUri

    /** The storage-key file a committed ref's bytes live in. */
    fun committedFileOf(encodedRef: String, kind: ArtifactKind): String {
        val ref = requireNotNull(ArtifactRefCodec.decodeOrNull(encodedRef, kind))
        return documentStore.artifactPath("${kind.token}-${ref.id.value}", kind)
    }

    fun stagedIntact(): Boolean =
        documentStore.exists(STAGED_PATH) && STAGED_PATH !in documentStore.deleted && artifacts.removed.isEmpty()

    fun session(status: PendingScanSessionStatus = PendingScanSessionStatus.FINALIZING) =
        PendingScanSessionEntity(
            sessionId = SESSION_ID,
            sourceType = PendingScanSessionSourceType.SCAN,
            stagedPdfRef = STAGED_LOCATOR,
            displayName = "Scan.pdf",
            pageCount = 2,
            fileSizeBytes = 1_024L,
            requiresSignature = true,
            status = status,
            createdAt = NOW,
            updatedAt = NOW
        )

    fun entity(id: Long, fileUri: String): DocumentEntity = DocumentEntity(
        id = id,
        fileName = "Scan.pdf",
        fileUri = fileUri,
        thumbnailUri = null,
        createdAt = NOW,
        pageCount = 2,
        isPending = true,
        pendingSessionId = SESSION_ID
    )

    /** Staging as the registrar sees it: a path to copy, a ref to render from, and a way back. */
    class FakePendingScanArtifactAccess : PendingScanArtifactAccess {
        val removed = mutableListOf<Pair<String?, ArtifactKind>>()
        var stagedPath: String? = STAGED_PATH

        override suspend fun stagedPdfPath(stored: String?): String? = stagedPath

        override suspend fun stagedPreviewSource(stored: String?): StagedPreviewSource =
            StagedPreviewSource.Unavailable

        override suspend fun stagedPdfRef(sessionId: String, stored: String?): StagedPdfRef? = STAGED_REF

        override suspend fun remove(stored: String?, kind: ArtifactKind) {
            removed += stored to kind
        }

        override suspend fun removeStagedPdf(sessionId: String, stored: String?) {
            removed += stored to ArtifactKind.STAGED_PDF
        }

        override suspend fun releaseStagedPdf(sessionId: String, stored: String?): Boolean =
            error("the registrar never releases the staged PDF")

        override suspend fun releaseThumbnail(stored: String?): Boolean =
            error("the registrar never releases a session thumbnail")
    }

    /** Only the read the renderer performs is real here; the rest of the contract is unused. */
    class FakeDocumentArtifactStore : DocumentArtifactStore {
        var beforeRead: suspend () -> Unit = {}
        private val paths = mutableMapOf<ArtifactRef, String>()

        fun readable(ref: ArtifactRef, path: String) {
            paths[ref] = path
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

        override suspend fun delete(ref: ArtifactRef): ArtifactTransitionResult =
            error("the registrar deletes no artifact through the store")
    }

    companion object {
        const val SESSION_ID = "session-1"
        const val NOW = FakeArtifactCommitDatabase.NOW
        const val DOCUMENT_ID = 42L
        const val STAGED_LOCATOR = "spdf:11111111-1111-4111-8111-111111111111"
        const val STAGED_PATH = "/secure/spdf/staged-key"
        const val STAGED_READABLE = "/plain/staged-readable.pdf"
        const val RENDERED_THUMBNAIL = "/plain/staged-thumb.jpg"
        val STAGED_REF = StagedPdfRef(ArtifactId("11111111-1111-4111-8111-111111111111"))
    }
}
