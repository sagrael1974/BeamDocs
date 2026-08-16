package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.CorrectionMemoryRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class SavePostScanReviewUseCaseTest {
    private lateinit var documentsRepository: DocumentsRepository
    private lateinit var remindersRepository: DocumentRemindersRepository
    private lateinit var settingsRepository: DocumentSettingsRepository
    private lateinit var reminderScheduler: ReminderScheduler
    private lateinit var foldersRepository: FoldersRepository
    private lateinit var useCase: SavePostScanReviewUseCase

    @Before
    fun setUp() {
        documentsRepository = mock()
        remindersRepository = mock()
        settingsRepository = mock()
        reminderScheduler = mock()
        foldersRepository = mock()
        useCase = SavePostScanReviewUseCase(
            documentsRepository = documentsRepository,
            remindersRepository = remindersRepository,
            settingsRepository = settingsRepository,
            reminderScheduler = reminderScheduler,
            resolveTargetFolder = ResolveTargetFolderUseCase(foldersRepository),
            recordFolderLearning = RecordFolderLearningUseCase(
                documentsRepository = documentsRepository,
                foldersRepository = foldersRepository,
                correctionMemoryRepository = mock<CorrectionMemoryRepository>()
            ),
            smartNamingShadowStatsRecorder = SmartNamingShadowStatsRecorder()
        )
    }

    @Test
    fun `saves critical path with a new smart folder and pending reminder`() = runTest {
        val reminder = reminder(isPending = false)
        whenever(foldersRepository.getFolders()).thenReturn(flowOf(emptyList()))
        whenever(foldersRepository.createFolder("Invoices")).thenReturn(12L)
        whenever(documentsRepository.commitPendingDocumentWithinLimit(7L, DocumentCreationLimit.Free()))
            .thenReturn(DocumentCreationResult.Committed(7L))
        whenever(remindersRepository.getDocumentReminders(7L)).thenReturn(listOf(reminder))

        val result = useCase(input(proposedFolderName = "Invoices"))

        assertTrue(result is PostScanReviewResult.Saved)
        assertEquals(12L, (result as PostScanReviewResult.Saved).value.folderLearning.selectedFolderId)
        verify(documentsRepository).renameDocumentWithNameSource(
            7L,
            "Invoice August",
            com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource.SMART_APPLIED
        )
        verify(settingsRepository).recordSmartSuggestionAccepted(7L, "name-key")
        verify(settingsRepository).recordSmartSuggestionAccepted(7L, "folder-key")
        verify(documentsRepository).moveDocumentsToFolder(listOf(7L), 12L)
        verify(documentsRepository).updateRequiresSignature(7L, true)
        verify(remindersRepository).commitPendingReminders(7L)
        verify(reminderScheduler).schedule(reminder)
        verify(settingsRepository).incrementScanCount()
    }

    @Test
    fun `returns limit reached without committing reminders or scan counter`() = runTest {
        whenever(documentsRepository.commitPendingDocumentWithinLimit(7L, DocumentCreationLimit.Free()))
            .thenReturn(DocumentCreationResult.LimitReached)

        val result = useCase(input(folderId = 4L, proposedFolderName = null))

        assertEquals(PostScanReviewResult.LimitReached, result)
        verify(remindersRepository, never()).commitPendingReminders(any())
        verify(reminderScheduler, never()).schedule(any())
        verify(settingsRepository, never()).incrementScanCount()
    }

    @Test
    fun `returns failed when a critical write fails`() = runTest {
        doThrow(IllegalStateException("write failed"))
            .whenever(documentsRepository)
            .updateRequiresSignature(7L, true)

        val result = useCase(input(folderId = 4L, proposedFolderName = null))

        assertTrue(result is PostScanReviewResult.Failed)
        verify(documentsRepository, never()).commitPendingDocumentWithinLimit(any(), any())
    }

    private fun input(
        folderId: Long? = null,
        proposedFolderName: String? = "Invoices"
    ) = PostScanReviewInput(
        documentId = 7L,
        currentName = "Scan",
        category = "invoice",
        analysisConfidence = 0.91f,
        isPending = true,
        sourceType = SOURCE_TYPE_SCAN,
        name = "Invoice August",
        folderId = folderId,
        requiresSignature = true,
        proposedFolderName = proposedFolderName,
        nameOutcome = PostScanSmartOutcome.CONFIRMED,
        folderOutcome = PostScanSmartOutcome.CONFIRMED,
        nameOutcomeFingerprintKeys = listOf("name-key"),
        folderOutcomeFingerprintKeys = listOf("folder-key"),
        folderLearning = FolderLearningInput(
            documentId = 7L,
            category = "invoice",
            analysisType = "invoice",
            issuer = null,
            confidence = 0.91f,
            selectedFolderId = null,
            preferredFolderId = null,
            preferredFolderMemoryRuleId = null
        ),
        creationLimit = DocumentCreationLimit.Free()
    )

    private fun reminder(isPending: Boolean) = DocumentReminder(
        reminderId = "reminder-1",
        documentId = 7L,
        title = "Invoice August",
        dueDate = "2026-09-01",
        reminderOption = DocumentReminderOption.SAME_DAY,
        source = DocumentReminderSource.MANUAL,
        isPending = isPending,
        createdAt = 1L,
        updatedAt = 1L
    )
}
