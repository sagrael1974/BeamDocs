package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionFinalizeScheduler
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentDeletion
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingDocuments
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.DeleteDocumentUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import java.util.concurrent.Executors

/**
 * B2: the two PostScan session use cases pick no dispatcher - their repositories own the IO - and
 * dropping their `withContext(Dispatchers.IO)` keeps a cancellation a cancellation.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PostScanSessionUseCaseDispatchTest {

    private val mainExecutor = Executors.newSingleThreadExecutor { runnable -> Thread(runnable, MAIN_THREAD) }
    private val main = mainExecutor.asCoroutineDispatcher()
    private val threads = mutableListOf<String>()
    private val finalizeScheduler: PendingScanSessionFinalizeScheduler = mock()
    private val ocrScheduler: OcrScheduler = mock()

    @After
    fun tearDown() {
        mainExecutor.shutdownNow()
    }

    @Test
    fun `complete calls its repository on the caller's thread`() = runBlocking {
        val sessions = recordingSessions(finalized = true)

        val result = withContext(main) { CompletePendingScanSessionReviewUseCase(sessions)("session-1") }

        assertEquals(CompletePendingScanSessionReviewResult.Completed, result)
        assertEquals(listOf(MAIN_THREAD, MAIN_THREAD), threads)
    }

    @Test
    fun `discard calls its repositories on the caller's thread`() = runBlocking {
        val sessions = recordingSessions(finalized = false)
        val documents = mock<DiscardRepositories> {
            onBlocking { getPendingDocumentIdForSession(any()) } doSuspendableAnswer { record(); 42L }
            onBlocking { deleteDocument(any()) } doSuspendableAnswer { record() }
        }

        val result = withContext(main) { discard(sessions, documents)("session-1") }

        assertEquals(DiscardPendingScanSessionResult.Discarded, result)
        // getSession, updateStatus, the pending id, deleteDocument, deleteSession.
        assertEquals(List(5) { MAIN_THREAD }, threads)
    }

    @Test
    fun `a cancellation during deleteSession reaches the complete caller instead of Failed`() = runBlocking {
        val entered = CompletableDeferred<Unit>()
        val sessions = mock<PendingScanSessionRepository> {
            onBlocking { getSession(any()) } doSuspendableAnswer { session(finalized = true) }
            onBlocking { deleteSession(any()) } doSuspendableAnswer { entered.complete(Unit); awaitCancellation() }
        }
        var result: CompletePendingScanSessionReviewResult? = null

        val caller = async(main, start = CoroutineStart.UNDISPATCHED) {
            result = CompletePendingScanSessionReviewUseCase(sessions)("session-1")
        }
        entered.await()
        caller.cancel()
        caller.join()

        assertTrue(caller.isCancelled)
        assertEquals(null, result)
    }

    @Test
    fun `a cancellation during updateStatus reaches the discard caller and deletes nothing`() = runBlocking {
        val entered = CompletableDeferred<Unit>()
        val sessions = mock<PendingScanSessionRepository> {
            onBlocking { getSession(any()) } doSuspendableAnswer { session(finalized = false) }
            onBlocking { updateStatus(any(), any(), anyOrNull(), any()) } doSuspendableAnswer {
                entered.complete(Unit)
                awaitCancellation()
            }
        }
        val documents = mock<DiscardRepositories>()
        var result: DiscardPendingScanSessionResult? = null

        val caller = async(main, start = CoroutineStart.UNDISPATCHED) {
            result = discard(sessions, documents)("session-1")
        }
        entered.await()
        caller.cancel()
        caller.join()

        assertTrue(caller.isCancelled)
        assertEquals(null, result)
        verify(sessions, never()).deleteSession(any())
        verify(documents, never()).deleteDocument(any())
    }

    private fun discard(sessions: PendingScanSessionRepository, documents: DiscardRepositories) =
        DiscardPendingScanSessionUseCase(
            pendingScanSessionRepository = sessions,
            documentsRepository = documents,
            deleteDocument = DeleteDocumentUseCase(documents, documents, ocrScheduler),
            finalizeScheduler = finalizeScheduler,
            clock = SystemDefaultZoneClock
        )

    private fun recordingSessions(finalized: Boolean) = mock<PendingScanSessionRepository> {
        onBlocking { getSession(any()) } doSuspendableAnswer { record(); session(finalized) }
        onBlocking { updateStatus(any(), any(), anyOrNull(), any()) } doSuspendableAnswer { record() }
        onBlocking { deleteSession(any()) } doSuspendableAnswer { record() }
    }

    private fun record() {
        // Coroutine debug mode appends " @coroutine#n" to the thread name.
        synchronized(threads) { threads += Thread.currentThread().name.substringBefore(" @") }
    }

    private fun session(finalized: Boolean) = PendingScanSession(
        sessionId = "session-1",
        sourceType = PendingScanSessionSourceType.SCAN,
        stagedPdfRef = "staged.pdf",
        displayName = "Scan.pdf",
        pageCount = 1,
        requiresSignature = false,
        status = if (finalized) PendingScanSessionStatus.FINALIZED else PendingScanSessionStatus.READY_FOR_REVIEW,
        documentId = if (finalized) 42L else null,
        createdAt = 1L,
        updatedAt = 1L
    )

    private companion object {
        const val MAIN_THREAD = "b2-main"
    }
}

/** One mock for the roles the discard reaches, so stubs and verifications stay on one object. */
private interface DiscardRepositories : DocumentDeletion, DocumentQueries, PendingDocuments
