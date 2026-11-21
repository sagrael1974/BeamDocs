package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentMaintenance
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionCleanupResult
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.DeleteDocumentUseCase
import com.rafaelpaula.beamdocs.documents.domain.usecase.DocumentThumbnailRepairScheduler
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentDeletion

/**
 * Startup cleanup of expired drafts: one draft per call through [DeleteDocumentUseCase], an
 * ordinary failure isolated to its draft, and a cancellation that stops everything. The
 * maintenance runs on [dispatcher], so its delay and the test share one virtual clock; it starts
 * [STARTUP_DELAY_MS] after the first [DocumentsStartupMaintenance.startOnce] and never again.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DocumentsStartupMaintenanceTest {

    private val dispatcher = StandardTestDispatcher()

    private val repository: RepositoryWithDeletion = mock()
    private val sessions: PendingScanSessionRepository = mock {
        onBlocking { cleanupExpiredSessions(any()) } doReturn PendingScanSessionCleanupResult(0)
    }
    private val ocrScheduler: OcrScheduler = mock()
    private val thumbnailRepair = CountingThumbnailRepairScheduler()

    private val maintenance = DocumentsStartupMaintenance(
        repository = repository,
        pendingScanSessionRepository = sessions,
        deleteDocument = DeleteDocumentUseCase(repository, repository, ocrScheduler),
        thumbnailRepairScheduler = thumbnailRepair,
        privacyLogger = PrivacyLogger(),
        errorTracker = ErrorTracker(PrivacyLogger()),
        clock = Clock.fixed(Instant.ofEpochMilli(NOW_MILLIS), ZoneOffset.UTC),
        dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
    )

    @Test
    fun `each expired draft is deleted on its own, its OCR cancelled first`() = runTest(dispatcher) {
        selectDrafts(1L, 2L)
        repository.stub { onBlocking { deleteExpiredPendingDraft(any(), any()) } doReturn true }

        maintenance.startOnce()
        advanceUntilIdle()

        inOrder(repository, ocrScheduler, sessions) {
            verify(repository).cleanupExpiredCaches()
            // The cutoff is exactly one day before the injected clock's instant.
            verify(repository).getExpiredPendingDraftIds(eq(EXPECTED_CUTOFF_MILLIS))
            verify(ocrScheduler).cancel(1L)
            verify(repository).deleteExpiredPendingDraft(eq(1L), eq(EXPECTED_CUTOFF_MILLIS))
            verify(ocrScheduler).cancel(2L)
            verify(repository).deleteExpiredPendingDraft(eq(2L), eq(EXPECTED_CUTOFF_MILLIS))
            verify(sessions).cleanupExpiredSessions(eq(NOW_MILLIS))
        }
        verify(repository, never()).deleteDocument(any())
        verify(repository, never()).deleteDocuments(any())
        assertEquals(1, thumbnailRepair.enqueueCount)
    }

    @Test
    fun `an ordinary failure leaves only that draft and the others still go`() = runTest(dispatcher) {
        selectDrafts(1L, 2L)
        repository.stub {
            onBlocking { deleteExpiredPendingDraft(eq(1L), any()) } doThrow IllegalStateException("busy")
            onBlocking { deleteExpiredPendingDraft(eq(2L), any()) } doReturn true
        }

        maintenance.startOnce()
        advanceUntilIdle()

        verify(repository).deleteExpiredPendingDraft(eq(2L), any())
        verify(sessions).cleanupExpiredSessions(any())
        assertEquals(1, thumbnailRepair.enqueueCount)
    }

    @Test
    fun `a cancellation stops the remaining drafts and the rest of the maintenance`() = runTest(dispatcher) {
        selectDrafts(1L, 2L)
        repository.stub {
            onBlocking { deleteExpiredPendingDraft(eq(1L), any()) } doThrow CancellationException("stopped")
            onBlocking { deleteExpiredPendingDraft(eq(2L), any()) } doReturn true
        }

        maintenance.startOnce()
        advanceUntilIdle()

        verify(repository, never()).deleteExpiredPendingDraft(eq(2L), any())
        verify(sessions, never()).cleanupExpiredSessions(any())
        assertEquals(0, thumbnailRepair.enqueueCount)
    }

    @Test
    fun `the maintenance starts exactly when the delay has passed`() = runTest(dispatcher) {
        selectDrafts()

        maintenance.startOnce()
        advanceTimeBy(STARTUP_DELAY_MS - 1)
        runCurrent()

        verify(repository, never()).cleanupExpiredCaches()

        advanceTimeBy(1)
        runCurrent()

        verify(repository, times(1)).cleanupExpiredCaches()
    }

    @Test
    fun `a second start during the delay or after completion runs nothing more`() = runTest(dispatcher) {
        selectDrafts()

        maintenance.startOnce()
        advanceTimeBy(STARTUP_DELAY_MS / 2)
        // A rotation inside the delay reveals the new activity and starts again.
        maintenance.startOnce()
        advanceUntilIdle()
        maintenance.startOnce()
        advanceTimeBy(STARTUP_DELAY_MS * 4)
        advanceUntilIdle()

        verify(repository, times(1)).cleanupExpiredCaches()
        verify(sessions, times(1)).cleanupExpiredSessions(any())
        assertEquals(1, thumbnailRepair.enqueueCount)
    }

    @Test
    fun `a failed attempt is not repeated`() = runTest(dispatcher) {
        selectDrafts()
        repository.stub { onBlocking { cleanupExpiredCaches() } doThrow IllegalStateException("disk") }

        maintenance.startOnce()
        advanceUntilIdle()
        maintenance.startOnce()
        advanceTimeBy(STARTUP_DELAY_MS * 4)
        advanceUntilIdle()

        verify(repository, times(1)).cleanupExpiredCaches()
        // The thumbnail repair is its own step and still goes once after a failed cleanup.
        assertEquals(1, thumbnailRepair.enqueueCount)
    }

    @Test
    fun `a cancelled attempt is not repeated`() = runTest(dispatcher) {
        selectDrafts(1L)
        repository.stub {
            onBlocking { deleteExpiredPendingDraft(eq(1L), any()) } doThrow CancellationException("stopped")
        }

        maintenance.startOnce()
        advanceUntilIdle()
        maintenance.startOnce()
        advanceTimeBy(STARTUP_DELAY_MS * 4)
        advanceUntilIdle()

        verify(repository, times(1)).cleanupExpiredCaches()
        verify(repository, times(1)).deleteExpiredPendingDraft(eq(1L), any())
        assertEquals(0, thumbnailRepair.enqueueCount)
    }

    private fun selectDrafts(vararg ids: Long) {
        repository.stub { onBlocking { getExpiredPendingDraftIds(any()) } doReturn ids.toList() }
    }

    private class CountingThumbnailRepairScheduler : DocumentThumbnailRepairScheduler {
        var enqueueCount = 0
            private set

        override fun enqueue() {
            enqueueCount += 1
        }
    }
}

private const val NOW_MILLIS = 1_800_000_000_000L
private const val STARTUP_DELAY_MS = 2_500L
private const val EXPECTED_CUTOFF_MILLIS = NOW_MILLIS - 24 * 60 * 60 * 1000L

/** One mock for the roles the subject reaches, so stubs and verifications stay on one object. */
private interface RepositoryWithDeletion : DocumentDeletion, DocumentMaintenance, DocumentQueries
