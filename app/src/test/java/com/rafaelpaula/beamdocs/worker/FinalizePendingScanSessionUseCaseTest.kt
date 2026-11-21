package com.rafaelpaula.beamdocs.worker

import com.rafaelpaula.beamdocs.core.common.CoroutineDispatchers
import com.rafaelpaula.beamdocs.core.common.SystemDefaultZoneClock
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.data.worker.PendingScanSessionFinalizeWorker
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentOcrState
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentQueries
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanDocumentResult
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanDocumentWriter
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.EnqueueDocumentOcrUseCase
import com.rafaelpaula.beamdocs.documents.domain.usecase.FinalizedPendingScanDocumentVerifier
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.eq
import org.mockito.kotlin.isNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

/** The production io these use cases hard-coded before B2, so these tests keep their threading. */
private val appDispatchers = CoroutineDispatchers(main = Dispatchers.Unconfined, io = Dispatchers.IO, default = Dispatchers.Default)

/**
 * Moved here from `:feature:postscan` together with the class under test.
 * The copy that lived in `com.rafaelpaula.beamdocs.documents.ui.postscan` was
 * byte-identical apart from its package line and was never wired to anything –
 * `PendingScanSessionFinalizeWorker` resolves this one via same-package lookup,
 * so the tested class and the running class had drifted apart.
 *
 * Since S0-c1b the artifacts are none of this use case's business: promotion,
 * render and row happen inside the data layer. What is asserted here is that it
 * names a session, maps the three outcomes to the right session state, and
 * passes on a typed ref — no locator of any kind reaches it.
 */
class FinalizePendingScanSessionUseCaseTest {
    private val sessionRepository: PendingScanSessionRepository = mock()
    private val documentWriter: PendingScanDocumentWriter = mock()
    private val ocrScheduler: OcrScheduler = mock()

    /** Finalize writes no OCR status, so nothing may touch the document row through OCR. */
    private val documentsRepository: FinalizePendingScanSessionUseCaseDocumentRoles = mock()
    private val existingDocumentIds = mutableSetOf<Long>()
    private val useCase = FinalizePendingScanSessionUseCase(
        pendingScanSessionRepository = sessionRepository,
        pendingScanDocumentWriter = documentWriter,
        enqueueDocumentOcr = EnqueueDocumentOcrUseCase(documentsRepository, documentsRepository, ocrScheduler),
        finalizedDocumentVerifier = object : FinalizedPendingScanDocumentVerifier {
            override suspend fun exists(documentId: Long): Boolean = documentId in existingDocumentIds
        },
        privacyLogger = PrivacyLogger(),
        dispatchers = appDispatchers,
        clock = SystemDefaultZoneClock
    )

    @Test
    fun `finalizing a ready session queues OCR so analysis is ready during PostScan`() = runTest {
        // Reverses the previous "hidden pending document without starting OCR"
        // behaviour. On-device measurement showed OCR only ever started after
        // the user pressed save, which left PostScan with no analysis at all
        // (ocrStatus NONE, all nine analysis columns null) and made the Smart
        // suggestion fall back to header-only recognition.
        whenever(sessionRepository.getSession("session-1")).thenReturn(readySession())
        whenever(documentWriter.savePendingDocument("session-1"))
            .thenReturn(PendingScanDocumentResult.Created(42L))

        val result = useCase("session-1")

        assertEquals(FinalizePendingScanSessionResult.Finalized(42L), result)
        verify(sessionRepository).updateStatus(
            sessionId = eq("session-1"),
            status = eq(PendingScanSessionStatus.FINALIZING),
            errorCode = isNull(),
            updatedAt = any()
        )
        verify(ocrScheduler).enqueue(42L)
        // Queuing must not pre-write a status: updateOcrStatus wipes the nine
        // analysis columns for any status other than DONE.
        verifyNoInteractions(documentsRepository)
    }

    @Test
    fun `scheduler failure does not fail finalization`() = runTest {
        // The save-time enqueue still covers a document left at NONE, so a
        // scheduler blowing up here must not cost the user their document.
        whenever(sessionRepository.getSession("session-1")).thenReturn(readySession())
        whenever(documentWriter.savePendingDocument(any()))
            .thenReturn(PendingScanDocumentResult.Created(42L))
        whenever(ocrScheduler.enqueue(42L)).thenThrow(IllegalStateException("WorkManager unavailable"))

        val result = useCase("session-1")

        assertEquals(FinalizePendingScanSessionResult.Finalized(42L), result)
        verifyNoInteractions(documentsRepository)
    }

    @Test
    fun `a scheduler cancellation that is not the caller's does not fail finalization`() = runTest {
        // The enqueue cannot suspend, so a CancellationException from it belongs to the
        // scheduler; finalize has always swallowed it with every other scheduler failure.
        whenever(sessionRepository.getSession("session-1")).thenReturn(readySession())
        whenever(documentWriter.savePendingDocument(any()))
            .thenReturn(PendingScanDocumentResult.Created(42L))
        whenever(ocrScheduler.enqueue(42L)).thenThrow(CancellationException("work request cancelled"))

        val result = useCase("session-1")

        assertEquals(FinalizePendingScanSessionResult.Finalized(42L), result)
        verifyNoInteractions(documentsRepository)
    }

    @Test
    fun `second finalizer reuses the canonical row and does not requeue OCR`() = runTest {
        whenever(sessionRepository.getSession("session-1")).thenReturn(readySession())
        whenever(documentWriter.savePendingDocument("session-1"))
            .thenReturn(PendingScanDocumentResult.Existing(42L))
        val result = useCase("session-1")

        assertEquals(FinalizePendingScanSessionResult.AlreadyFinalized(42L), result)
        verify(documentWriter).savePendingDocument("session-1")
        verify(ocrScheduler, never()).enqueue(any())
    }

    @Test
    fun `missing thumbnail remains non fatal`() = runTest {
        // The data layer reports "no thumbnail" as a saved row with a null ref.
        // Finalization must not treat that as a failure.
        whenever(sessionRepository.getSession("session-1")).thenReturn(readySession())
        whenever(documentWriter.savePendingDocument(any()))
            .thenReturn(PendingScanDocumentResult.Created(42L))

        val result = useCase("session-1")

        assertEquals(FinalizePendingScanSessionResult.Finalized(42L), result)
    }

    @Test
    fun `a declined document row fails the session and leaves nothing to clean up`() = runTest {
        // Everything the attempt produced was taken back inside the data layer,
        // so this use case has no artifact of its own to discard.
        whenever(sessionRepository.getSession("session-1")).thenReturn(readySession())
        whenever(documentWriter.savePendingDocument(any()))
            .thenReturn(PendingScanDocumentResult.NotWritten)

        val result = useCase("session-1")

        assertEquals(FinalizePendingScanSessionResult.Failed, result)
        verify(sessionRepository).updateStatus(
            sessionId = eq("session-1"),
            status = eq(PendingScanSessionStatus.FINALIZE_FAILED),
            errorCode = eq("document_row_not_written"),
            updatedAt = any()
        )
        verify(ocrScheduler, never()).enqueue(any())
    }

    @Test
    fun `secure pdf failure marks session finalize failed and does not create document`() = runTest {
        whenever(sessionRepository.getSession("session-1")).thenReturn(readySession())
        whenever(documentWriter.savePendingDocument(any()))
            .thenReturn(PendingScanDocumentResult.PdfUnavailable)

        val result = useCase("session-1")

        assertEquals(FinalizePendingScanSessionResult.Failed, result)
        verify(sessionRepository).updateStatus(
            sessionId = eq("session-1"),
            status = eq(PendingScanSessionStatus.FINALIZE_FAILED),
            errorCode = eq("secure_pdf_failed"),
            updatedAt = any()
        )
        // No document row means nothing to OCR.
        verify(ocrScheduler, never()).enqueue(any())
    }

    @Test
    fun `retry with existing document id verifies row and returns already finalized`() = runTest {
        existingDocumentIds += 42L
        whenever(sessionRepository.getSession("session-1")).thenReturn(
            readySession(
                status = PendingScanSessionStatus.FINALIZING,
                documentId = 42L,
                thumbnailRef = "dthumb:22222222-2222-4222-8222-222222222222"
            )
        )
        val result = useCase("session-1")

        assertEquals(FinalizePendingScanSessionResult.AlreadyFinalized(42L), result)
        verify(documentWriter, never()).savePendingDocument(any())
        verify(ocrScheduler, never()).enqueue(any())
    }

    /**
     * A session that names a document whose row is gone was not finalized by anyone: reporting
     * AlreadyFinalized would call a deleted document a success. Nothing is written, so the
     * session stays for retention cleanup to release.
     */
    @Test
    fun `a session whose document row is gone is reported as gone and left untouched`() = runTest {
        whenever(sessionRepository.getSession("session-1")).thenReturn(
            readySession(status = PendingScanSessionStatus.FINALIZING, documentId = 42L)
        )

        val result = useCase("session-1")

        assertEquals(FinalizePendingScanSessionResult.DocumentGone, result)
        verify(sessionRepository, never()).updateStatus(any(), any(), anyOrNull(), any())
        verify(documentWriter, never()).savePendingDocument(any())
        verify(ocrScheduler, never()).enqueue(any())
    }

    private fun readySession(
        status: PendingScanSessionStatus = PendingScanSessionStatus.READY_FOR_REVIEW,
        documentId: Long? = null,
        thumbnailRef: String? = null
    ): PendingScanSession =
        PendingScanSession(
            sessionId = "session-1",
            sourceType = PendingScanSessionSourceType.SCAN,
            stagedPdfRef = "spdf:staged",
            stagedPdfPath = "staged.pdf",
            displayName = "Scan.pdf",
            pageCount = 2,
            requiresSignature = true,
            status = status,
            documentId = documentId,
            thumbnailRef = thumbnailRef,
            createdAt = 1L,
            updatedAt = 1L
        )

}

/** The document roles the subject under test is built from, behind one mock. */
private interface FinalizePendingScanSessionUseCaseDocumentRoles : DocumentOcrState, DocumentQueries
