package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.core.errors.ErrorTracker
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentMaintenance
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionCleanupResult
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.DeleteDocumentUseCase
import com.rafaelpaula.beamdocs.documents.domain.usecase.DocumentThumbnailRepairScheduler
import kotlinx.coroutines.CancellationException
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
import org.mockito.kotlin.verify
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentDeletion

/**
 * Startup cleanup of expired drafts: one draft per call through [DeleteDocumentUseCase], an
 * ordinary failure isolated to its draft, and a cancellation that stops everything.
 */
class DocumentsStartupMaintenanceTest {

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
        errorTracker = ErrorTracker(PrivacyLogger())
    )

    @Test
    fun `each expired draft is deleted on its own, its OCR cancelled first`() = runTest {
        selectDrafts(1L, 2L)
        repository.stub { onBlocking { deleteExpiredPendingDraft(any(), any()) } doReturn true }

        maintenance.schedule(this)
        testScheduler.advanceUntilIdle()

        inOrder(repository, ocrScheduler, sessions) {
            verify(repository).cleanupExpiredCaches()
            verify(repository).getExpiredPendingDraftIds(any())
            verify(ocrScheduler).cancel(1L)
            verify(repository).deleteExpiredPendingDraft(eq(1L), any())
            verify(ocrScheduler).cancel(2L)
            verify(repository).deleteExpiredPendingDraft(eq(2L), any())
            verify(sessions).cleanupExpiredSessions(any())
        }
        verify(repository, never()).deleteDocument(any())
        verify(repository, never()).deleteDocuments(any())
        assertEquals(1, thumbnailRepair.enqueueCount)
    }

    @Test
    fun `an ordinary failure leaves only that draft and the others still go`() = runTest {
        selectDrafts(1L, 2L)
        repository.stub {
            onBlocking { deleteExpiredPendingDraft(eq(1L), any()) } doThrow IllegalStateException("busy")
            onBlocking { deleteExpiredPendingDraft(eq(2L), any()) } doReturn true
        }

        maintenance.schedule(this)
        testScheduler.advanceUntilIdle()

        verify(repository).deleteExpiredPendingDraft(eq(2L), any())
        verify(sessions).cleanupExpiredSessions(any())
        assertEquals(1, thumbnailRepair.enqueueCount)
    }

    @Test
    fun `a cancellation stops the remaining drafts and the rest of the maintenance`() = runTest {
        selectDrafts(1L, 2L)
        repository.stub {
            onBlocking { deleteExpiredPendingDraft(eq(1L), any()) } doThrow CancellationException("stopped")
            onBlocking { deleteExpiredPendingDraft(eq(2L), any()) } doReturn true
        }

        maintenance.schedule(this)
        testScheduler.advanceUntilIdle()

        verify(repository, never()).deleteExpiredPendingDraft(eq(2L), any())
        verify(sessions, never()).cleanupExpiredSessions(any())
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

/** One mock for the roles the subject reaches, so stubs and verifications stay on one object. */
private interface RepositoryWithDeletion : DocumentDeletion, DocumentMaintenance, DocumentQueries
