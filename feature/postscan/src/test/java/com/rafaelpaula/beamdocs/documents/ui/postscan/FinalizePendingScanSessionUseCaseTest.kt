package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.privacy.PrivacyLogger
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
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
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.eq
import org.mockito.kotlin.isNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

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
    fun `finalizes ready session into hidden pending document and enqueues OCR`() = runTest {
        whenever(sessionRepository.getSession("session-1")).thenReturn(readySession())
        whenever(documentStore.generateThumbnail("staged.pdf")).thenReturn("thumb.jpg")
        whenever(documentStore.securePdf("staged.pdf")).thenReturn("secure.pdf")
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
        verify(documentsRepository).updateOcrStatus(42L, null, OcrStatus.PENDING)
        verify(ocrScheduler).enqueue(42L)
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
        verify(documentStore, never()).securePdf(any())
        verify(sessionRepository).attachFinalizedArtifacts(
            sessionId = eq("session-1"),
            documentId = eq(42L),
            thumbnailRef = eq("thumb.jpg"),
            updatedAt = any()
        )
    }

    @Test
    fun `retry with existing pending document for session reuses row`() = runTest {
        whenever(sessionRepository.getSession("session-1")).thenReturn(readySession())
        whenever(documentsRepository.getPendingDocumentIdForSession("session-1")).thenReturn(42L)
        whenever(documentsRepository.getDocument(42L)).thenReturn(document(42L))

        val result = useCase("session-1")

        assertEquals(FinalizePendingScanSessionResult.AlreadyFinalized(42L), result)
        verify(documentStore, never()).securePdf(any())
        verify(documentsRepository, never()).savePendingDocumentForSession(any(), any(), any(), any(), any(), any(), any())
        verify(sessionRepository).attachFinalizedArtifacts(
            sessionId = eq("session-1"),
            documentId = eq(42L),
            thumbnailRef = isNull(),
            updatedAt = any()
        )
    }

    @Test
    fun `missing thumbnail remains non fatal`() = runTest {
        whenever(sessionRepository.getSession("session-1")).thenReturn(readySession())
        whenever(documentStore.generateThumbnail("staged.pdf")).thenReturn(null)
        whenever(documentStore.securePdf("staged.pdf")).thenReturn("secure.pdf")
        whenever(documentsRepository.savePendingDocumentForSession(any(), any(), any(), isNull(), any(), any(), any()))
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
        whenever(documentStore.securePdf("staged.pdf")).thenReturn(null)

        val result = useCase("session-1")

        assertEquals(FinalizePendingScanSessionResult.Failed, result)
        verify(sessionRepository).updateStatus(
            sessionId = eq("session-1"),
            status = eq(PendingScanSessionStatus.FINALIZE_FAILED),
            errorCode = eq("secure_pdf_failed"),
            updatedAt = any()
        )
        verify(documentStore).deleteArtifact("thumb.jpg")
        verify(documentsRepository, never()).saveDocument(any(), any(), any(), any(), any(), any(), any())
        verify(documentsRepository, never()).savePendingDocumentForSession(any(), any(), any(), any(), any(), any(), any())
    }

    @Test
    fun `ocr enqueue failure keeps finalized document and marks OCR failed`() = runTest {
        whenever(sessionRepository.getSession("session-1")).thenReturn(readySession())
        whenever(documentStore.generateThumbnail("staged.pdf")).thenReturn("thumb.jpg")
        whenever(documentStore.securePdf("staged.pdf")).thenReturn("secure.pdf")
        whenever(documentsRepository.savePendingDocumentForSession(any(), any(), any(), any(), any(), any(), any()))
            .thenReturn(42L)
        doThrow(IllegalStateException("boom")).whenever(ocrScheduler).enqueue(42L)

        val result = useCase("session-1")

        assertEquals(FinalizePendingScanSessionResult.Finalized(42L), result)
        verify(documentsRepository).updateOcrStatus(42L, null, OcrStatus.PENDING)
        verify(documentsRepository).updateOcrStatus(42L, null, OcrStatus.FAILED)
    }

    private fun readySession(
        status: PendingScanSessionStatus = PendingScanSessionStatus.READY_FOR_REVIEW,
        documentId: Long? = null,
        thumbnailRef: String? = null
    ): PendingScanSession =
        PendingScanSession(
            sessionId = "session-1",
            sourceType = PendingScanSessionSourceType.SCAN,
            stagedPdfRef = "staged.pdf",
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
