package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.documents.domain.model.FolderException
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class ResolveTargetFolderUseCaseTest {
    private lateinit var foldersRepository: FoldersRepository
    private lateinit var useCase: ResolveTargetFolderUseCase

    @Before
    fun setUp() {
        foldersRepository = mock()
        useCase = ResolveTargetFolderUseCase(foldersRepository)
    }

    @Test
    fun `returns exact matching proposed folder before category alias`() = runTest {
        whenever(foldersRepository.getFolders()).thenReturn(
            flowOf(
                listOf(
                    folder(id = 1L, name = "Invoices"),
                    folder(id = 2L, name = "Client invoices")
                )
            )
        )

        assertEquals(2L, useCase("invoice", 0.91f, "client INVOICES"))
        verify(foldersRepository, never()).createFolder(org.mockito.kotlin.any())
    }

    @Test
    fun `category name in another language reuses the single alias folder`() = runTest {
        whenever(foldersRepository.getFolders()).thenReturn(flowOf(listOf(folder(8L, "Faktury"))))

        assertEquals(8L, useCase("invoice", 0.91f, "Facturas"))
        verify(foldersRepository, never()).createFolder(org.mockito.kotlin.any())
    }

    @Test
    fun `a name the user chose wins over an alias folder`() = runTest {
        whenever(foldersRepository.getFolders()).thenReturn(flowOf(listOf(folder(8L, "Faktury"))))
        whenever(foldersRepository.createFolder("Invoices 2026")).thenReturn(9L)

        assertEquals(9L, useCase("invoice", 0.91f, "Invoices 2026"))
    }

    @Test
    fun `category name with several alias folders picks nothing and creates nothing`() = runTest {
        whenever(foldersRepository.getFolders()).thenReturn(
            flowOf(listOf(folder(1L, "Faktury"), folder(2L, "Facturas")))
        )

        assertEquals(null, useCase("invoice", 0.91f, "Invoices"))
        verify(foldersRepository, never()).createFolder(org.mockito.kotlin.any())
    }

    @Test
    fun `a confirmed existing-folder suggestion moves to that folder after a rename`() = runTest {
        whenever(foldersRepository.getFolders()).thenReturn(flowOf(listOf(folder(8L, "Rachunki za prąd"))))

        assertEquals(8L, useCase("invoice", 0.91f, "Faktury", SuggestedExistingFolder(8L, "Faktury")))
        verify(foldersRepository, never()).createFolder(org.mockito.kotlin.any())
    }

    @Test
    fun `a confirmed existing-folder suggestion whose folder is gone creates nothing`() = runTest {
        whenever(foldersRepository.getFolders()).thenReturn(flowOf(listOf(folder(9L, "Umowy"))))

        assertEquals(null, useCase("invoice", 0.91f, "Faktury", SuggestedExistingFolder(8L, "Faktury")))
        verify(foldersRepository, never()).createFolder(org.mockito.kotlin.any())
    }

    @Test
    fun `a name other than the suggested folder resolves as before`() = runTest {
        whenever(foldersRepository.getFolders()).thenReturn(flowOf(listOf(folder(9L, "Umowy"))))
        whenever(foldersRepository.createFolder("Invoices 2026")).thenReturn(10L)

        assertEquals(10L, useCase("invoice", 0.91f, "Invoices 2026", SuggestedExistingFolder(8L, "Faktury")))
    }

    @Test
    fun `creates confirmed folder when allowed category has no existing match`() = runTest {
        whenever(foldersRepository.getFolders()).thenReturn(flowOf(emptyList()))
        whenever(foldersRepository.createFolder("Insurance")).thenReturn(23L)

        assertEquals(23L, useCase("insurance", 0.91f, "Insurance"))
    }

    @Test
    fun `does not resolve anything when proposal is absent`() = runTest {
        assertEquals(null, useCase("contract", 0.91f, proposedName = null))
        verify(foldersRepository, never()).getFolders()
    }

    @Test
    fun `does not inspect folders for a category blocked by policy`() = runTest {
        assertEquals(null, useCase("other", 0.91f, "Other"))
        verify(foldersRepository, never()).getFolders()
    }

    @Test
    fun `returns null when post scan creation failure is intentionally suppressed`() = runTest {
        val failingUseCase = ResolveTargetFolderUseCase(failingFoldersRepository())

        assertEquals(
            null,
            failingUseCase(
                category = "invoice",
                confidence = 0.91f,
                proposedName = "Invoices",
                creationFailureHandling = FolderCreationFailureHandling.ReturnNull
            )
        )
    }

    @Test
    fun `propagates creation failure for explicit Detail action`() = runTest {
        var thrown: FolderException? = null

        try {
            ResolveTargetFolderUseCase(failingFoldersRepository())(
                category = "invoice",
                confidence = 0.91f,
                proposedName = "Invoices"
            )
        } catch (error: FolderException) {
            thrown = error
        }

        assertTrue(thrown is FolderException.FolderAlreadyExists)
    }

    private fun failingFoldersRepository() = object : FoldersRepository {
        override fun getFolders(): Flow<List<FolderItem>> = flowOf(emptyList())
        override suspend fun createFolder(name: String): Long =
            throw FolderException.FolderAlreadyExists(name)
        override suspend fun deleteFolder(id: Long) = Unit
        override suspend fun deleteFolderKeepingDocuments(id: Long) = Unit
        override suspend fun renameFolder(id: Long, newName: String) = Unit
        override suspend fun setFolderPinned(folderId: Long, pinned: Boolean) = Unit
        override suspend fun getFolderById(id: Long): FolderItem? = null
        override suspend fun recordFolderPreference(category: String?, folderId: Long?) = Unit
        override suspend fun getPreferredFolderForCategory(category: String): FolderItem? = null
    }

    private fun folder(id: Long, name: String) = FolderItem(id, name, createdAt = 1L)
}
