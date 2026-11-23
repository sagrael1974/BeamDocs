package com.rafaelpaula.beamdocs.documents.startup

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.file.ProcessLeftoverSweep
import com.rafaelpaula.beamdocs.core.file.ProcessLeftoverSweepResult
import com.rafaelpaula.beamdocs.core.file.ProcessStartBoundary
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
import kotlin.time.TestTimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
 * maintenance and the dwell run on [dispatcher], so they share one virtual clock: an attempt is
 * reserved only after [DWELL_MS] of uninterrupted eligibility, and never more than once.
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
    private val leftoverSweep = RecordingLeftoverSweep()
    // Recorded at PROCESS_START_MILLIS, an hour before the draft cleanup clock (NOW_MILLIS).
    private val processStartBoundary = ProcessStartBoundary(
        Clock.fixed(Instant.ofEpochMilli(PROCESS_START_MILLIS), ZoneOffset.UTC),
        TestTimeSource()
    ).also { it.record() }

    private val maintenance = DocumentsStartupMaintenance(
        staleDraftCleanup = StalePendingDraftCleanup(
            repository = repository,
            pendingScanSessionRepository = sessions,
            deleteDocument = DeleteDocumentUseCase(repository, repository, ocrScheduler),
            privacyLogger = PrivacyLogger(),
            errorTracker = ErrorTracker(PrivacyLogger()),
            clock = Clock.fixed(Instant.ofEpochMilli(NOW_MILLIS), ZoneOffset.UTC)
        ),
        thumbnailRepairScheduler = thumbnailRepair,
        leftoverSweep = leftoverSweep,
        processStartBoundary = processStartBoundary,
        privacyLogger = PrivacyLogger(),
        errorTracker = ErrorTracker(PrivacyLogger()),
        dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
    )

    @Test
    fun `the leftover sweep runs once per process against the boundary fixed at process start`() =
        runTest(dispatcher) {
            selectDrafts()

            maintenance.tryStart()
            advanceUntilIdle()
            maintenance.tryStart()
            advanceUntilIdle()

            // The boundary stored at process start, never the clock read when the sweep runs.
            assertEquals(listOf(PROCESS_START_MILLIS), leftoverSweep.boundaries)
            verify(repository, times(1)).cleanupExpiredCaches()
            assertEquals(1, thumbnailRepair.enqueueCount)
        }

    @Test
    fun `an ordinary sweep failure still lets the draft cleanup and the thumbnail repair run`() =
        runTest(dispatcher) {
            selectDrafts(1L)
            repository.stub { onBlocking { deleteExpiredPendingDraft(any(), any()) } doReturn true }
            leftoverSweep.failure = IllegalStateException("cache unreadable")

            maintenance.tryStart()
            advanceUntilIdle()

            assertEquals(listOf(PROCESS_START_MILLIS), leftoverSweep.boundaries)
            verify(repository).deleteExpiredPendingDraft(eq(1L), any())
            verify(sessions).cleanupExpiredSessions(any())
            assertEquals(1, thumbnailRepair.enqueueCount)
        }

    @Test
    fun `no recorded boundary sweeps without one (live runs only) and the rest still runs`() = runTest(dispatcher) {
        val unrecorded = DocumentsStartupMaintenance(
            staleDraftCleanup = StalePendingDraftCleanup(
                repository = repository,
                pendingScanSessionRepository = sessions,
                deleteDocument = DeleteDocumentUseCase(repository, repository, ocrScheduler),
                privacyLogger = PrivacyLogger(),
                errorTracker = ErrorTracker(PrivacyLogger()),
                clock = Clock.fixed(Instant.ofEpochMilli(NOW_MILLIS), ZoneOffset.UTC)
            ),
            thumbnailRepairScheduler = thumbnailRepair,
            leftoverSweep = leftoverSweep,
            processStartBoundary = ProcessStartBoundary(Clock.systemUTC(), TestTimeSource()),
            privacyLogger = PrivacyLogger(),
            errorTracker = ErrorTracker(PrivacyLogger()),
            dispatchers = CoroutineDispatchers(dispatcher, dispatcher, dispatcher)
        )
        selectDrafts()

        unrecorded.tryStart()
        advanceUntilIdle()

        assertEquals("the sweep still runs for the families that need no clock", listOf<Long?>(null), leftoverSweep.boundaries)
        verify(repository).cleanupExpiredCaches()
        assertEquals(1, thumbnailRepair.enqueueCount)
    }

    @Test
    fun `a cancelled sweep propagates and stops the rest of the maintenance`() = runTest(dispatcher) {
        selectDrafts(1L)
        leftoverSweep.failure = CancellationException("stopped")

        maintenance.tryStart()
        advanceUntilIdle()

        verify(repository, never()).cleanupExpiredCaches()
        verify(sessions, never()).cleanupExpiredSessions(any())
        assertEquals(0, thumbnailRepair.enqueueCount)
    }

    @Test
    fun `each expired draft is deleted on its own, its OCR cancelled first`() = runTest(dispatcher) {
        selectDrafts(1L, 2L)
        repository.stub { onBlocking { deleteExpiredPendingDraft(any(), any()) } doReturn true }

        maintenance.tryStart()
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

        maintenance.tryStart()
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

        maintenance.tryStart()
        advanceUntilIdle()

        verify(repository, never()).deleteExpiredPendingDraft(eq(2L), any())
        verify(sessions, never()).cleanupExpiredSessions(any())
        assertEquals(0, thumbnailRepair.enqueueCount)
    }

    @Test
    fun `a continuous dwell starts the maintenance exactly at its end`() = runTest(dispatcher) {
        selectDrafts()
        val eligible = MutableStateFlow(true)
        val dwell = launch { maintenance.startAfterDwell(eligible) }

        advanceTimeBy(DWELL_MS - 1)
        runCurrent()
        verify(repository, never()).cleanupExpiredCaches()

        advanceTimeBy(1)
        runCurrent()
        verify(repository, times(1)).cleanupExpiredCaches()
        dwell.cancel()
    }

    @Test
    fun `a dwell cut short reserves nothing and a later full dwell starts once`() = runTest(dispatcher) {
        selectDrafts()
        val eligible = MutableStateFlow(true)
        val dwell = launch { maintenance.startAfterDwell(eligible) }

        // Back, PostScan, a scan or App Lock just before the end of the dwell.
        advanceTimeBy(DWELL_MS - 1)
        eligible.value = false
        advanceTimeBy(DWELL_MS * 4)
        runCurrent()
        verify(repository, never()).cleanupExpiredCaches()

        // The next library entry gets a new chance, and the dwell counts from it.
        eligible.value = true
        advanceTimeBy(DWELL_MS - 1)
        runCurrent()
        verify(repository, never()).cleanupExpiredCaches()
        advanceTimeBy(1)
        advanceUntilIdle()
        verify(repository, times(1)).cleanupExpiredCaches()
        dwell.cancel()
    }

    @Test
    fun `eligibility lost in the last instant of the dwell, not yet collected, starts nothing`() = runTest(dispatcher) {
        selectDrafts()
        val eligible = MutableStateFlow(true)
        // Queued first at the dwell's end, so it runs before the dwell resumes and before the
        // collector can hear the change: a scan tapped in the frame the dwell ends.
        launch {
            delay(DWELL_MS)
            eligible.value = false
        }
        val dwell = launch { maintenance.startAfterDwell(eligible) }

        advanceTimeBy(DWELL_MS * 4)
        advanceUntilIdle()

        verify(repository, never()).cleanupExpiredCaches()
        dwell.cancel()
    }

    @Test
    fun `a short interruption inside the dwell restarts it in full`() = runTest(dispatcher) {
        selectDrafts()
        val eligible = MutableStateFlow(true)
        val dwell = launch { maintenance.startAfterDwell(eligible) }

        // A brief PostScan or lock at 2 000 ms, back on the library 100 ms later.
        advanceTimeBy(2_000)
        eligible.value = false
        runCurrent()
        advanceTimeBy(100)
        eligible.value = true
        runCurrent()

        // The first dwell would have ended at 2 500 ms; the new one ends at 2 100 + 2 500.
        advanceTimeBy(DWELL_MS - 1)
        runCurrent()
        verify(repository, never()).cleanupExpiredCaches()
        advanceTimeBy(1)
        runCurrent()
        verify(repository, times(1)).cleanupExpiredCaches()
        dwell.cancel()
    }

    @Test
    fun `a cancelled caller cancels the wait and the next caller dwells in full`() = runTest(dispatcher) {
        selectDrafts()
        // The activity goes away during the dwell; the next one composes its own shell.
        val first = launch { maintenance.startAfterDwell(MutableStateFlow(true)) }
        advanceTimeBy(DWELL_MS - 1)
        first.cancel()
        advanceTimeBy(DWELL_MS * 4)
        runCurrent()
        verify(repository, never()).cleanupExpiredCaches()

        val second = launch { maintenance.startAfterDwell(MutableStateFlow(true)) }
        advanceTimeBy(DWELL_MS - 1)
        runCurrent()
        verify(repository, never()).cleanupExpiredCaches()
        advanceTimeBy(1)
        advanceUntilIdle()
        verify(repository, times(1)).cleanupExpiredCaches()
        second.cancel()
    }

    @Test
    fun `further dwells after a completed attempt start nothing`() = runTest(dispatcher) {
        selectDrafts()
        assertNoRunAfterAttempt()
        verify(sessions, times(1)).cleanupExpiredSessions(any())
        assertEquals(1, thumbnailRepair.enqueueCount)
    }

    @Test
    fun `further dwells after a failed attempt start nothing`() = runTest(dispatcher) {
        selectDrafts()
        repository.stub { onBlocking { cleanupExpiredCaches() } doThrow IllegalStateException("disk") }
        assertNoRunAfterAttempt()
        // The thumbnail repair is its own step and still goes once after a failed cleanup.
        assertEquals(1, thumbnailRepair.enqueueCount)
    }

    @Test
    fun `further dwells after a cancelled attempt start nothing`() = runTest(dispatcher) {
        selectDrafts(1L)
        repository.stub {
            onBlocking { deleteExpiredPendingDraft(eq(1L), any()) } doThrow CancellationException("stopped")
        }
        assertNoRunAfterAttempt()
        verify(repository, times(1)).deleteExpiredPendingDraft(eq(1L), any())
        assertEquals(0, thumbnailRepair.enqueueCount)
    }

    /** One attempt through a full dwell, then a toggled dwell, a new caller and a direct start. */
    private suspend fun TestScope.assertNoRunAfterAttempt() {
        val eligible = MutableStateFlow(true)
        val dwell = launch { maintenance.startAfterDwell(eligible) }
        advanceTimeBy(DWELL_MS)
        advanceUntilIdle()
        verify(repository, times(1)).cleanupExpiredCaches()

        eligible.value = false
        runCurrent()
        eligible.value = true
        advanceTimeBy(DWELL_MS * 4)
        advanceUntilIdle()
        val again = launch { maintenance.startAfterDwell(MutableStateFlow(true)) }
        advanceTimeBy(DWELL_MS * 4)
        advanceUntilIdle()
        maintenance.tryStart()
        advanceUntilIdle()

        verify(repository, times(1)).cleanupExpiredCaches()
        dwell.cancel()
        again.cancel()
    }

    private fun selectDrafts(vararg ids: Long) {
        repository.stub { onBlocking { getExpiredPendingDraftIds(any()) } doReturn ids.toList() }
    }

    private class RecordingLeftoverSweep : ProcessLeftoverSweep {
        val boundaries = mutableListOf<Long?>()
        var failure: Exception? = null

        override suspend fun sweep(processStartMillis: Long?): ProcessLeftoverSweepResult {
            boundaries += processStartMillis
            failure?.let { throw it }
            return ProcessLeftoverSweepResult.NONE
        }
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
private const val PROCESS_START_MILLIS = NOW_MILLIS - 60 * 60 * 1000L
private const val DWELL_MS = 2_500L
private const val EXPECTED_CUTOFF_MILLIS = NOW_MILLIS - 24 * 60 * 60 * 1000L

/** One mock for the roles the subject reaches, so stubs and verifications stay on one object. */
private interface RepositoryWithDeletion : DocumentDeletion, DocumentMaintenance, DocumentQueries
