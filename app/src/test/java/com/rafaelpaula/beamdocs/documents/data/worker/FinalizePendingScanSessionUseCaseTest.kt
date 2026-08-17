package com.rafaelpaula.beamdocs.documents.data.worker

import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.isNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

/**
 * Moved here from `:feature:postscan` together with the class under test.
 * The copy that lived in `com.rafaelpaula.beamdocs.documents.ui.postscan` was
 * byte-identical apart from its package line and was never wired to anything –
 * `PendingScanSessionFinalizeWorker` resolves this one via same-package lookup,
 * so the tested class and the running class had drifted apart.
 */
class FinalizePendingScanSessionUseCaseTest {
    private val sessionRepository: PendingScanSessionRepository = mock()
    private val documentsRepository: DocumentsRepository = mock()
    private val documentStore: SecureDocumentStore = mock()
    private val ocrScheduler: OcrScheduler = mock()
    private val useCase = FinalizePendingScanSessionUseCase(
        pendingScanSessionRepository = sessionRepository,
        documentsRepository = documentsRepository,
        documentStore = documentStore,
        ocrScheduler = ocrScheduler,
        privacyLogger = PrivacyLogger()
    )

    @Test
    fun `finalizing a ready session queues OCR so analysis is ready during PostScan`() = runTest {
        // Reverses the previous "hidden pending document without starting OCR"
        // behaviour. On-device measurement showed OCR only ever started after
        // the user pressed save, which left PostScan with no analysis at all
        // (ocrStatus NONE, all nine analysis columns null) and made the Smart
        // suggestion fall back to header-only recognition.
        whenever(sessionRepository.getSession("session-1")).thenReturn(readySession())
        whenever(documentStore.generateThumbnail("staged.pdf")).thenReturn("thumb.jpg")
        whenever(sessionRepository.promoteStagedPdf("session-1")).thenReturn("secure.pdf")
        whenever(
            documentsRepository.savePendingDocumentForSession(
                pendingSessionId = "session-1",
                fileName = "Scan.pdf",
                fileUri = "secure.pdf",
                thumbnailUri = "thumb.jpg",
                pageCount = 2,
                requiresSignature = true,
                sourceType = SOURCE_TYPE_SCAN
            )
        ).thenReturn(42L)

        val result = useCase("session-1")

        assertEquals(FinalizePendingScanSessionResult.Finalized(42L), result)
        verify(sessionRepository).updateStatus(
            sessionId = eq("session-1"),
            status = eq(PendingScanSessionStatus.FINALIZING),
            errorCode = isNull(),
            updatedAt = any()
        )
        verify(sessionRepository).attachFinalizedArtifacts(
            sessionId = eq("session-1"),
            documentId = eq(42L),
            thumbnailRef = eq("thumb.jpg"),
            updatedAt = any()
        )
        verify(ocrScheduler).enqueue(42L)
        // Queuing must not pre-write a status: updateOcrStatus wipes the nine
        // analysis columns for any status other than DONE.
        verify(documentsRepository, never()).updateOcrStatus(any(), any(), any())
    }

    @Test
    fun `scheduler failure does not fail finalization`() = runTest {
        // The save-time enqueue still covers a document left at NONE, so a
        // scheduler blowing up here must not cost the user their document.
        whenever(sessionRepository.getSession("session-1")).thenReturn(readySession())
        whenever(documentStore.generateThumbnail("staged.pdf")).thenReturn("thumb.jpg")
        whenever(sessionRepository.promoteStagedPdf("session-1")).thenReturn("secure.pdf")
        whenever(
            documentsRepository.savePendingDocumentForSession(
                pendingSessionId = "session-1",
                fileName = "Scan.pdf",
                fileUri = "secure.pdf",
                thumbnailUri = "thumb.jpg",
                pageCount = 2,
                requiresSignature = true,
                sourceType = SOURCE_TYPE_SCAN
            )
        ).thenReturn(42L)
        whenever(ocrScheduler.enqueue(42L)).thenThrow(IllegalStateException("WorkManager unavailable"))

        val result = useCase("session-1")

        assertEquals(FinalizePendingScanSessionResult.Finalized(42L), result)
    }

    @Test
    fun `retry with existing pending document for session reuses row and does not requeue`() = runTest {
        whenever(sessionRepository.getSession("session-1")).thenReturn(readySession())
        whenever(documentsRepository.getPendingDocumentIdForSession("session-1")).thenReturn(42L)
        whenever(documentsRepository.getDocument(42L)).thenReturn(document(42L))

        val result = useCase("session-1")

        assertEquals(FinalizePendingScanSessionResult.AlreadyFinalized(42L), result)
        verify(sessionRepository, never()).promoteStagedPdf(any())
        verify(documentsRepository, never()).savePendingDocumentForSession(
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any()
        )
        verify(sessionRepository).attachFinalizedArtifacts(
            sessionId = eq("session-1"),
            documentId = eq(42L),
            thumbnailRef = isNull(),
            updatedAt = any()
        )
        // A finalize retry must not REPLACE (i.e. restart) an extraction that
        // the first pass already started.
        verify(ocrScheduler, never()).enqueue(any())
    }

    @Test
    fun `missing thumbnail remains non fatal`() = runTest {
        whenever(sessionRepository.getSession("session-1")).thenReturn(readySession())
        whenever(documentStore.generateThumbnail("staged.pdf")).thenReturn(null)
        whenever(sessionRepository.promoteStagedPdf("session-1")).thenReturn("secure.pdf")
        whenever(
            documentsRepository.savePendingDocumentForSession(
                pendingSessionId = any(),
                fileName = any(),
                fileUri = any(),
                thumbnailUri = isNull(),
                pageCount = any(),
                fileSizeBytes = isNull(),
                requiresSignature = any(),
                sourceType = any()
            )
        )
            .thenReturn(42L)

        val result = useCase("session-1")

        assertEquals(FinalizePendingScanSessionResult.Finalized(42L), result)
        verify(sessionRepository).attachFinalizedArtifacts(
            sessionId = eq("session-1"),
            documentId = eq(42L),
            thumbnailRef = isNull(),
            updatedAt = any()
        )
    }

    @Test
    fun `secure pdf failure marks session finalize failed and does not create document`() = runTest {
        whenever(sessionRepository.getSession("session-1")).thenReturn(readySession())
        whenever(documentStore.generateThumbnail("staged.pdf")).thenReturn("thumb.jpg")
        whenever(sessionRepository.promoteStagedPdf("session-1")).thenReturn(null)

        val result = useCase("session-1")

        assertEquals(FinalizePendingScanSessionResult.Failed, result)
        verify(sessionRepository).updateStatus(
            sessionId = eq("session-1"),
            status = eq(PendingScanSessionStatus.FINALIZE_FAILED),
            errorCode = eq("secure_pdf_failed"),
            updatedAt = any()
        )
        verify(documentStore).deleteArtifact("thumb.jpg")
        verify(documentsRepository, never()).saveDocument(any(), any(), any(), any(), any(), any(), any(), any())
        verify(documentsRepository, never()).savePendingDocumentForSession(
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any()
        )
        // No document row means nothing to OCR.
        verify(ocrScheduler, never()).enqueue(any())
    }

    @Test
    fun `retry with existing document id verifies row and returns already finalized`() = runTest {
        whenever(sessionRepository.getSession("session-1")).thenReturn(
            readySession(
                status = PendingScanSessionStatus.FINALIZING,
                documentId = 42L,
                thumbnailRef = "thumb.jpg"
            )
        )
        whenever(documentsRepository.getDocument(42L)).thenReturn(document(42L))

        val result = useCase("session-1")

        assertEquals(FinalizePendingScanSessionResult.AlreadyFinalized(42L), result)
        verify(sessionRepository, never()).promoteStagedPdf(any())
        verify(sessionRepository).attachFinalizedArtifacts(
            sessionId = eq("session-1"),
            documentId = eq(42L),
            thumbnailRef = eq("thumb.jpg"),
            updatedAt = any()
        )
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

    private fun document(id: Long): DocumentItem =
        DocumentItem(
            id = id,
            fileName = "Scan.pdf",
            fileUri = "secure.pdf",
            thumbnailUri = "thumb.jpg",
            createdAt = 1L,
            pageCount = 2,
            isPending = true
        )
}
