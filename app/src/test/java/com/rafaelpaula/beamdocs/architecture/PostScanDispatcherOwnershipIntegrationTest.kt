package com.rafaelpaula.beamdocs.architecture

import com.rafaelpaula.beamdocs.core.artifact.ArtifactId
import com.rafaelpaula.beamdocs.core.artifact.ArtifactKind
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRecord
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRef
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRefCodec
import com.rafaelpaula.beamdocs.core.artifact.ArtifactRegistry
import com.rafaelpaula.beamdocs.core.artifact.ArtifactState
import com.rafaelpaula.beamdocs.core.artifact.ArtifactTransitionResult
import com.rafaelpaula.beamdocs.core.artifact.DocumentThumbnailRef
import com.rafaelpaula.beamdocs.core.artifact.StagedPdfRef
import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionFinalizeScheduler
import com.rafaelpaula.beamdocs.documents.data.artifact.DocumentDeleter
import com.rafaelpaula.beamdocs.documents.data.local.DocumentEntity
import com.rafaelpaula.beamdocs.documents.data.local.DocumentsDao
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionDao
import com.rafaelpaula.beamdocs.documents.data.local.PendingScanSessionEntity
import com.rafaelpaula.beamdocs.documents.data.local.artifact.ArtifactStoragePathResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactPaths
import com.rafaelpaula.beamdocs.documents.data.local.artifact.DocumentArtifactRefs
import com.rafaelpaula.beamdocs.documents.data.local.artifact.LegacyArtifactLocatorResolver
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RegistryPendingScanArtifactAccess
import com.rafaelpaula.beamdocs.documents.data.local.artifact.RoomDocumentArtifactStore
import com.rafaelpaula.beamdocs.documents.data.repository.DocumentDeletionImpl
import com.rafaelpaula.beamdocs.documents.data.repository.DocumentsRepositoryImpl
import com.rafaelpaula.beamdocs.documents.data.repository.PendingScanSessionRepositoryImpl
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.usecase.DeleteDocumentUseCase
import com.rafaelpaula.beamdocs.documents.ui.postscan.CompletePendingScanSessionReviewResult
import com.rafaelpaula.beamdocs.documents.ui.postscan.CompletePendingScanSessionReviewUseCase
import com.rafaelpaula.beamdocs.documents.ui.postscan.DiscardPendingScanSessionResult
import com.rafaelpaula.beamdocs.documents.ui.postscan.DiscardPendingScanSessionUseCase
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import java.util.concurrent.Executors

/**
 * B2, criterion 4: the PostScan complete and discard use cases no longer pick a dispatcher, so
 * called from a single-thread "main" every blocking leaf under them - resolving a staged path
 * (the store creates its directory), deleting artifact files, the document deletion - must run on
 * the io its owning repository injects. The Room DAOs stay on the caller: Room suspend calls are
 * main-safe by contract. Real data-layer classes, mocked DAOs, registry, store and deleter.
 */
class PostScanDispatcherOwnershipIntegrationTest {

    private val mainExecutor = Executors.newSingleThreadExecutor { runnable -> Thread(runnable, MAIN_THREAD) }
    private val ioExecutor = Executors.newSingleThreadExecutor { runnable -> Thread(runnable, IO_THREAD) }
    private val main = mainExecutor.asCoroutineDispatcher()
    private val dispatchers = CoroutineDispatchers(main = main, io = ioExecutor.asCoroutineDispatcher(), default = main)

    private val staged = StagedPdfRef(id(1))
    private val thumbnail = DocumentThumbnailRef(id(2))
    private val blockingCalls = mutableListOf<Pair<String, String>>()

    @After
    fun tearDown() {
        mainExecutor.shutdownNow()
        ioExecutor.shutdownNow()
    }

    @Test
    fun `complete resolves and deletes the staged pdf on the injected io`() = runBlocking {
        val f = fixture(session(status = PendingScanSessionStatus.FINALIZED, documentId = 42L))

        val result = withContext(main) { CompletePendingScanSessionReviewUseCase(f.sessions)(SESSION_ID) }

        assertEquals(CompletePendingScanSessionReviewResult.Completed, result)
        assertEquals(listOf("artifactPath", "artifactPath", "deleteArtifact"), blockingCalls.map { it.first })
        assertEquals(setOf(IO_THREAD), blockingCalls.map { it.second }.toSet())
    }

    @Test
    fun `discard deletes the document, the staged pdf and the thumbnail on the injected io`() = runBlocking {
        val f = fixture(session(status = PendingScanSessionStatus.READY_FOR_REVIEW, documentId = null))
        val discard = DiscardPendingScanSessionUseCase(
            pendingScanSessionRepository = f.sessions,
            documentsRepository = f.documents,
            deleteDocument = DeleteDocumentUseCase(f.deletion, f.documents, mock()),
            finalizeScheduler = mock<PendingScanSessionFinalizeScheduler>(),
            clock = SystemDefaultZoneClock
        )

        val result = withContext(main) { discard(SESSION_ID) }

        assertEquals(DiscardPendingScanSessionResult.Discarded, result)
        assertEquals(
            listOf(
                "artifactPath", // getSession: the staged preview path
                "deleteDocument",
                "artifactPath", "deleteArtifact", // the staged PDF
                "artifactPath", "deleteArtifact" // the pending thumbnail no document took over
            ),
            blockingCalls.map { it.first }
        )
        assertEquals(setOf(IO_THREAD), blockingCalls.map { it.second }.toSet())
    }

    private class Fixture(
        val sessions: PendingScanSessionRepositoryImpl,
        val documents: DocumentsRepositoryImpl,
        val deletion: DocumentDeletionImpl
    )

    private fun fixture(entity: PendingScanSessionEntity): Fixture {
        val sessionDao = mock<PendingScanSessionDao> { onBlocking { getById(SESSION_ID) } doReturn entity }
        val documentsDao = mock<DocumentsDao> {
            onBlocking { getPendingBySessionId(SESSION_ID) } doReturn pendingDocument()
        }
        val registry = mock<ArtifactRegistry> {
            listOf<ArtifactRef>(staged, thumbnail).forEach { ref ->
                onBlocking { recordOf(ref) } doReturn
                    ArtifactRecord(ref, ArtifactState.AVAILABLE, storageKey = ref.id.value, updatedAtMillis = 1)
            }
            onBlocking { updateState(any(), any()) } doReturn ArtifactTransitionResult.Applied(ArtifactState.DELETED)
        }
        val store = mock<SecureDocumentStore> {
            on { artifactPath(any(), any()) } doAnswer { record("artifactPath"); "secure/${it.getArgument<String>(0)}" }
            on { deleteArtifact(any()) } doAnswer { record("deleteArtifact"); true }
        }
        val deleter = mock<DocumentDeleter> {
            onBlocking { delete(42L) } doAnswer { record("deleteDocument"); Unit }
        }
        val locators = LegacyArtifactLocatorResolver()
        val storagePaths = ArtifactStoragePathResolver(registry, store)
        val paths = DocumentArtifactPaths(locators, storagePaths)
        val access = RegistryPendingScanArtifactAccess(
            registry = registry,
            locators = locators,
            artifactPaths = paths,
            artifactRefs = DocumentArtifactRefs(locators),
            artifactStore = RoomDocumentArtifactStore(registry, storagePaths, store, dispatchers),
            documentStore = store,
            dispatchers = dispatchers
        )
        return Fixture(
            sessions = PendingScanSessionRepositoryImpl(sessionDao, documentsDao, access),
            documents = DocumentsRepositoryImpl(documentsDao, mock(), store, paths, mock(), mock(), dispatchers, clock = SystemDefaultZoneClock),
            deletion = DocumentDeletionImpl(deleter, dispatchers)
        )
    }

    private fun record(call: String) {
        // Coroutine debug mode appends " @coroutine#n" to the thread name.
        synchronized(blockingCalls) { blockingCalls += call to Thread.currentThread().name.substringBefore(" @") }
    }

    private fun session(status: PendingScanSessionStatus, documentId: Long?) = PendingScanSessionEntity(
        sessionId = SESSION_ID,
        sourceType = PendingScanSessionSourceType.SCAN,
        stagedPdfRef = ArtifactRefCodec.encode(staged),
        displayName = "Scan.pdf",
        pageCount = 1,
        requiresSignature = false,
        status = status,
        documentId = documentId,
        thumbnailRef = ArtifactRefCodec.encode(thumbnail),
        createdAt = 1L,
        updatedAt = 1L
    )

    private fun pendingDocument() = DocumentEntity(
        id = 42, fileName = "Document.pdf", fileUri = "", thumbnailUri = null, createdAt = 1, pageCount = 1
    )

    private fun id(value: Int) = ArtifactId("00000000-0000-4000-8000-%012d".format(value))

    private companion object {
        const val SESSION_ID = "session-1"
        const val MAIN_THREAD = "b2-main"
        const val IO_THREAD = "b2-injected-io"
    }
}
