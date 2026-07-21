package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.core.platform.postscan.PendingScanSessionFinalizeScheduler
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class DiscardPendingScanSessionUseCaseTest {
    private val sessionRepository: PendingScanSessionRepository = mock()
    private val documentsRepository: DocumentsRepository = mock()
    private val documentStore: SecureDocumentStore = mock()
    private val ocrScheduler: OcrScheduler = mock()
    private val finalizeScheduler: PendingScanSessionFinalizeScheduler = mock()
    private val useCase = DiscardPendingScanSessionUseCase(
        pendingScanSessionRepository = sessionRepository,
        documentsRepository = documentsRepository,
        documentStore = documentStore,
        ocrScheduler = ocrScheduler,
        finalizeScheduler = finalizeScheduler
    )

    @Test
    fun `discard before finalize deletes staged pdf and session only`() = runTest {
        whenever(sessionRepository.getSession("session-1")).thenReturn(readySession())

        val result = useCase("session-1")

        assertEquals(DiscardPendingScanSessionResult.Discarded, result)
        verify(finalizeScheduler).cancel("session-1")
        verify(documentStore).deleteArtifact("staged.pdf")
        verify(documentsRepository).deletePendingDocumentForSession("session-1")
        verify(documentsRepository, never()).deleteDocument(any())
        verify(ocrScheduler, never()).cancel(any())
        verify(sessionRepository).updateStatus(
            sessionId = eq("session-1"),
            status = eq(PendingScanSessionStatus.DISCARDED),
            errorCode = eq(null),
            updatedAt = any()
        )
        verify(sessionRepository).deleteSession("session-1")
    }

    @Test
    fun `discard after finalization cancels OCR and deletes pending document row`() = runTest {
        whenever(sessionRepository.getSession("session-1")).thenReturn(
            readySession(
                status = PendingScanSessionStatus.FINALIZED,
                documentId = 42L,
                thumbnailRef = "thumb.jpg"
            )
        )

        val result = useCase("session-1")

        assertEquals(DiscardPendingScanSessionResult.Discarded, result)
        verify(finalizeScheduler).cancel("session-1")
        verify(ocrScheduler).cancel(42L)
        verify(documentsRepository).deleteDocument(42L)
        verify(documentsRepository, never()).deletePendingDocumentForSession(any())
        verify(documentStore).deleteArtifact("staged.pdf")
        verify(documentStore, never()).deleteArtifact("thumb.jpg")
        verify(sessionRepository).deleteSession("session-1")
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
            pageCount = 1,
            requiresSignature = false,
            status = status,
            documentId = documentId,
            thumbnailRef = thumbnailRef,
            createdAt = 1L,
            updatedAt = 1L
        )
}
