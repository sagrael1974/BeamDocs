package com.rafaelpaula.beamdocs.documents.domain.usecase

import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_SCAN
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.documents.domain.reminders.ReminderScheduler
import com.rafaelpaula.beamdocs.documents.domain.repository.CorrectionMemoryRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationLimit
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCreationResult
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentRemindersRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentCommands
import com.rafaelpaula.beamdocs.documents.domain.repository.PendingDocuments
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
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
    private lateinit var documentsRepository: CommandsAndPending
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
            documentCommands = documentsRepository,
            pendingDocuments = documentsRepository,
            remindersRepository = remindersRepository,
            settingsRepository = settingsRepository,
            reminderScheduler = reminderScheduler,
            recordFolderLearning = RecordFolderLearningUseCase(
                documentsRepository = documentsRepository,
                foldersRepository = foldersRepository,
                correctionMemoryRepository = mock<CorrectionMemoryRepository>()
            ),
            smartNamingShadowStatsRecorder = SmartNamingShadowStatsRecorder()
        )
    }

    @Test
    fun `saves critical path without creating a proposed smart folder`() = runTest {
        val reminder = reminder(isPending = false)
        whenever(documentsRepository.commitPendingDocumentWithinLimit(7L, DocumentCreationLimit.Free()))
            .thenReturn(DocumentCreationResult.Committed(7L))
        whenever(remindersRepository.getDocumentReminders(7L)).thenReturn(listOf(reminder))

        val result = useCase(input(proposedFolderName = "Invoices"))

        assertTrue(result is PostScanReviewResult.Saved)
        assertEquals(null, (result as PostScanReviewResult.Saved).value.folderLearning.selectedFolderId)
        verify(foldersRepository, never()).createFolder(any())
        verify(documentsRepository).renameDocumentWithNameSource(
            7L,
            "Invoice August",
            com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource.SMART_APPLIED
        )
        verify(settingsRepository).recordSmartSuggestionAccepted(7L, "name-key")
        verify(settingsRepository).recordSmartSuggestionAccepted(7L, "folder-key")
        verify(documentsRepository, never()).moveDocumentsToFolder(any(), any())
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
    fun `deferred name suggestion commits without Smart persistence side effects`() = runTest {
        whenever(documentsRepository.commitPendingDocumentWithinLimit(7L, DocumentCreationLimit.Free()))
            .thenReturn(DocumentCreationResult.Committed(7L))
        whenever(remindersRepository.getDocumentReminders(7L)).thenReturn(emptyList())

        val result = useCase(
            input(
                proposedFolderName = null,
                nameOutcome = PostScanSmartOutcome.DEFERRED,
                folderOutcome = PostScanSmartOutcome.NONE
            )
        )

        assertTrue(result is PostScanReviewResult.Saved)
        verify(settingsRepository, never()).recordSmartSuggestionAccepted(any(), any())
        verify(settingsRepository, never()).recordSmartSuggestionIgnored(any(), any())
        verify(documentsRepository, never()).updateSmartMetadata(any(), any(), any())
    }

    @Test
    fun `import never records an invisible name acceptance even from a stale caller`() = runTest {
        whenever(documentsRepository.commitPendingDocumentWithinLimit(7L, DocumentCreationLimit.Free()))
            .thenReturn(DocumentCreationResult.Committed(7L))
        whenever(remindersRepository.getDocumentReminders(7L)).thenReturn(emptyList())
        val result = useCase(input().copy(sourceType = SOURCE_TYPE_IMPORT,
            currentName = "Original-uuid", name = "Original-uuid", folderOutcome = PostScanSmartOutcome.NONE))
        assertTrue(result is PostScanReviewResult.Saved)
        verify(documentsRepository, never()).renameDocumentWithNameSource(any(), any(), any())
        verify(settingsRepository, never()).recordSmartSuggestionAccepted(any(), any())
        verify(settingsRepository, never()).recordSmartSuggestionIgnored(any(), any())
        verify(documentsRepository, never()).updateSmartMetadata(any(), any(), any())
    }

    @Test
    fun `import manual edit stays a user name with no title learning while folder acceptance still records`() = runTest {
        whenever(documentsRepository.commitPendingDocumentWithinLimit(7L, DocumentCreationLimit.Free()))
            .thenReturn(DocumentCreationResult.Committed(7L))
        whenever(remindersRepository.getDocumentReminders(7L)).thenReturn(emptyList())
        val result = useCase(input(nameOutcome = PostScanSmartOutcome.CORRECTED)
            .copy(sourceType = SOURCE_TYPE_IMPORT))
        assertTrue(result is PostScanReviewResult.Saved)
        assertEquals(null, (result as PostScanReviewResult.Saved).value.correctedTitle)
        verify(documentsRepository).renameDocumentWithNameSource(7L, "Invoice August", DocumentNameSource.USER)
        verify(settingsRepository, never()).recordSmartSuggestionAccepted(7L, "name-key")
        verify(settingsRepository, never()).recordSmartSuggestionIgnored(7L, "name-key")
        verify(settingsRepository).recordSmartSuggestionAccepted(7L, "folder-key")
    }

    @Test
    fun `an untouched lowercase import name is saved with a capital letter and keeps its source`() = runTest {
        whenever(documentsRepository.commitPendingDocumentWithinLimit(7L, DocumentCreationLimit.Free()))
            .thenReturn(DocumentCreationResult.Committed(7L))
        whenever(remindersRepository.getDocumentReminders(7L)).thenReturn(emptyList())

        val result = useCase(
            input(nameOutcome = PostScanSmartOutcome.NONE, folderOutcome = PostScanSmartOutcome.NONE).copy(
                sourceType = SOURCE_TYPE_IMPORT,
                currentName = "bilet",
                currentNameSource = DocumentNameSource.GENERATED,
                name = "Bilet"
            )
        )

        assertTrue(result is PostScanReviewResult.Saved)
        assertEquals(null, (result as PostScanReviewResult.Saved).value.correctedTitle)
        verify(documentsRepository).renameDocumentWithNameSource(7L, "Bilet", DocumentNameSource.GENERATED)
    }

    @Test
    fun `a lowercase name the user typed is saved with a capital letter as a user name`() = runTest {
        whenever(documentsRepository.commitPendingDocumentWithinLimit(7L, DocumentCreationLimit.Free()))
            .thenReturn(DocumentCreationResult.Committed(7L))
        whenever(remindersRepository.getDocumentReminders(7L)).thenReturn(emptyList())

        val result = useCase(
            input(nameOutcome = PostScanSmartOutcome.CORRECTED).copy(name = "  faktura ABC ")
        )

        assertTrue(result is PostScanReviewResult.Saved)
        assertEquals("Faktura ABC", (result as PostScanReviewResult.Saved).value.correctedTitle)
        verify(documentsRepository).renameDocumentWithNameSource(7L, "Faktura ABC", DocumentNameSource.USER)
    }

    @Test
    fun `a name that already matches the stored name is not renamed`() = runTest {
        whenever(documentsRepository.commitPendingDocumentWithinLimit(7L, DocumentCreationLimit.Free()))
            .thenReturn(DocumentCreationResult.Committed(7L))
        whenever(remindersRepository.getDocumentReminders(7L)).thenReturn(emptyList())

        useCase(input(nameOutcome = PostScanSmartOutcome.NONE).copy(currentName = "iPhone rachunek", name = "iPhone rachunek"))

        verify(documentsRepository, never()).renameDocumentWithNameSource(any(), any(), any())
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
        proposedFolderName: String? = "Invoices",
        nameOutcome: PostScanSmartOutcome = PostScanSmartOutcome.CONFIRMED,
        folderOutcome: PostScanSmartOutcome = PostScanSmartOutcome.CONFIRMED
    ) = PostScanReviewInput(
        documentId = 7L,
        currentName = "Scan",
        currentNameSource = DocumentNameSource.GENERATED,
        category = "invoice",
        analysisConfidence = 0.91f,
        isPending = true,
        sourceType = SOURCE_TYPE_SCAN,
        name = "Invoice August",
        folderId = folderId,
        requiresSignature = true,
        proposedFolderName = proposedFolderName,
        nameOutcome = nameOutcome,
        folderOutcome = folderOutcome,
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

/** One mock for the roles the subject reaches, so stubs and verifications stay on one object. */
private interface CommandsAndPending : DocumentCommands, PendingDocuments
