package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.core.billing.ProAccessManager
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class CheckDocumentCreationCapacityUseCaseTest {
    private lateinit var documentsRepository: DocumentsRepository
    private lateinit var proAccessManager: ProAccessManager
    private lateinit var useCase: CheckDocumentCreationCapacityUseCase

    @Before
    fun setUp() {
        documentsRepository = mock()
        proAccessManager = mock()
        useCase = CheckDocumentCreationCapacityUseCase(documentsRepository, proAccessManager)
    }

    @Test
    fun `free entitlement allows creation below the limit`() = runTest {
        whenever(proAccessManager.isProUnlockedFlow).thenReturn(flowOf(false))
        whenever(documentsRepository.getDocumentCount()).thenReturn(flowOf(59))

        assertEquals(
            DocumentCreationCapacity(DocumentCreationLimit.Free(), hasCapacity = true),
            useCase()
        )
    }

    @Test
    fun `free entitlement rejects creation at the limit`() = runTest {
        whenever(proAccessManager.isProUnlockedFlow).thenReturn(flowOf(false))
        whenever(documentsRepository.getDocumentCount()).thenReturn(flowOf(60))

        assertEquals(
            DocumentCreationCapacity(DocumentCreationLimit.Free(), hasCapacity = false),
            useCase()
        )
    }

    @Test
    fun `pro entitlement has unlimited creation capacity`() = runTest {
        whenever(proAccessManager.isProUnlockedFlow).thenReturn(flowOf(true))
        whenever(documentsRepository.getDocumentCount()).thenReturn(flowOf(Int.MAX_VALUE))

        assertEquals(
            DocumentCreationCapacity(DocumentCreationLimit.Unlimited, hasCapacity = true),
            useCase()
        )
    }
}
