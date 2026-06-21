package com.rafaelpaula.beamdocs.documents.ui.postscan

import com.rafaelpaula.beamdocs.core.file.SecureDocumentStore
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSession
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionSourceType
import com.rafaelpaula.beamdocs.documents.domain.model.PendingScanSessionStatus
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingScanSessionRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class CompletePendingScanSessionReviewUseCaseTest {
    private val sessionRepository: PendingScanSessionRepository = mock()
    private val documentStore: SecureDocumentStore = mock()
    private val useCase = CompletePendingScanSessionReviewUseCase(
        pendingScanSessionRepository = sessionRepository,
        documentStore = documentStore
    )

    @Test
    fun `complete removes staged pdf and session without deleting finalized document`() = runTest {
        whenever(sessionRepository.getSession("session-1")).thenReturn(
            PendingScanSession(
                sessionId = "session-1",
                sourceType = PendingScanSessionSourceType.SCAN,
                stagedPdfRef = "staged.pdf",
                displayName = "Scan.pdf",
                pageCount = 1,
                requiresSignature = false,
                status = PendingScanSessionStatus.FINALIZED,
                documentId = 42L,
                createdAt = 1L,
                updatedAt = 1L
            )
        )

        val result = useCase("session-1")

        assertEquals(CompletePendingScanSessionReviewResult.Completed, result)
        verify(documentStore).deleteArtifact("staged.pdf")
        verify(sessionRepository).deleteSession("session-1")
    }
}
