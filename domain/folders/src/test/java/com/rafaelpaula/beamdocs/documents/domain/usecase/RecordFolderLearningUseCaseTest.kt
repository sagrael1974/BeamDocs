package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.documents.domain.repository.CorrectionMemoryRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

class RecordFolderLearningUseCaseTest {
    private lateinit var documentsRepository: DocumentsRepository
    private lateinit var foldersRepository: FoldersRepository
    private lateinit var correctionMemoryRepository: CorrectionMemoryRepository
    private lateinit var useCase: RecordFolderLearningUseCase

    @Before
    fun setUp() {
        documentsRepository = mock()
        foldersRepository = mock()
        correctionMemoryRepository = mock()
        useCase = RecordFolderLearningUseCase(
            documentsRepository,
            foldersRepository,
            correctionMemoryRepository
        )
    }

    @Test
    fun `Smart action demotes corrected memory before move then records selected folder`() = runTest {
        val input = input(selectedFolderId = 8L, preferredFolderId = 4L, ruleId = "memory-rule")

        useCase.moveAndRecord(input, demoteBeforeMove = true)

        inOrder(correctionMemoryRepository, documentsRepository, foldersRepository) {
            verify(correctionMemoryRepository).demoteRule("memory-rule", "folder_corrected")
            verify(documentsRepository).moveDocumentsToFolder(listOf(7L), 8L)
            verify(foldersRepository).recordFolderPreference("invoice", 8L)
            verify(correctionMemoryRepository).recordFolderCorrection(
                analysisType = "INVOICE",
                issuer = "ACME",
                folderId = 8L,
                confidence = 0.91f
            )
        }
    }

    @Test
    fun `normal move persists folder learning only after the document move succeeds`() = runTest {
        val input = input(selectedFolderId = 8L, preferredFolderId = 4L, ruleId = "memory-rule")

        useCase.moveAndRecord(input, demoteBeforeMove = false)

        inOrder(documentsRepository, correctionMemoryRepository, foldersRepository) {
            verify(documentsRepository).moveDocumentsToFolder(listOf(7L), 8L)
            verify(correctionMemoryRepository).demoteRule("memory-rule", "folder_corrected")
            verify(foldersRepository).recordFolderPreference("invoice", 8L)
            verify(correctionMemoryRepository).recordFolderCorrection(
                analysisType = "INVOICE",
                issuer = "ACME",
                folderId = 8L,
                confidence = 0.91f
            )
        }
    }

    @Test
    fun `post scan can move and demote without recording learning before commit`() = runTest {
        val input = input(selectedFolderId = null, preferredFolderId = 4L, ruleId = "memory-rule")

        useCase.moveAndDemote(input, demoteBeforeMove = true)

        verify(correctionMemoryRepository).demoteRule("memory-rule", "folder_corrected")
        verify(documentsRepository).moveDocumentsToFolder(listOf(7L), null)
        verify(foldersRepository, never()).recordFolderPreference(org.mockito.kotlin.any(), org.mockito.kotlin.any())
        verify(correctionMemoryRepository, never()).recordFolderCorrection(
            org.mockito.kotlin.any(),
            org.mockito.kotlin.any(),
            org.mockito.kotlin.any(),
            org.mockito.kotlin.any()
        )
    }

    private fun input(
        selectedFolderId: Long?,
        preferredFolderId: Long?,
        ruleId: String?
    ) = FolderLearningInput(
        documentId = 7L,
        category = "invoice",
        analysisType = "INVOICE",
        issuer = "ACME",
        confidence = 0.91f,
        selectedFolderId = selectedFolderId,
        preferredFolderId = preferredFolderId,
        preferredFolderMemoryRuleId = ruleId
    )
}
