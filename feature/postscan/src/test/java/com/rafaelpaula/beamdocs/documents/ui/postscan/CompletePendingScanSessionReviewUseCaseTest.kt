package com.rafaelpaula.beamdocs.documents.ui.postscan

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
    private val useCase = CompletePendingScanSessionReviewUseCase(
        pendingScanSessionRepository = sessionRepository
    )

    @Test
    fun `complete deletes the session so the data layer releases the staged pdf`() = runTest {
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
        verify(sessionRepository).deleteSession("session-1")
    }
}
