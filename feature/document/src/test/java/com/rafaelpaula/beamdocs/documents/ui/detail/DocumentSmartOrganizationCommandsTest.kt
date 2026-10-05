package com.rafaelpaula.beamdocs.documents.ui.detail

import com.rafaelpaula.beamdocs.core.preferences.DocumentSettingsRepository
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.domain.naming.SmartNamingShadowStatsRecorder
import com.rafaelpaula.beamdocs.documents.domain.repository.CorrectionMemoryRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.DocumentsRepository
import com.rafaelpaula.beamdocs.documents.domain.repository.FoldersRepository
import com.rafaelpaula.beamdocs.documents.domain.usecase.RecordFolderLearningUseCase
import com.rafaelpaula.beamdocs.documents.domain.usecase.ResolveTargetFolderUseCase
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartSuggestionFingerprint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

/**
 * Pins the learning contract of an accepted suggestion: the rule that produced the rejected
 * proposal is demoted *before* the document moves, which is the opposite order from an explicit
 * move in [DocumentDetailFolderCommands].
 */
class DocumentSmartOrganizationCommandsTest {

    private lateinit var documentsRepository: DocumentsRepository
    private lateinit var foldersRepository: FoldersRepository
    private lateinit var correctionMemoryRepository: CorrectionMemoryRepository
    private lateinit var settingsRepository: DocumentSettingsRepository
    private lateinit var commands: DocumentSmartOrganizationCommands

    @Before
    fun setUp() {
        documentsRepository = mock()
        foldersRepository = mock()
        correctionMemoryRepository = mock()
        settingsRepository = mock()
        commands = DocumentSmartOrganizationCommands(
            documentsRepository = documentsRepository,
            correctionMemoryRepository = correctionMemoryRepository,
            settingsRepository = settingsRepository,
            resolveTargetFolder = ResolveTargetFolderUseCase(foldersRepository),
            recordFolderLearning = RecordFolderLearningUseCase(
                documentsRepository = documentsRepository,
                foldersRepository = foldersRepository,
                correctionMemoryRepository = correctionMemoryRepository
            ),
            smartNamingShadowStatsRecorder = SmartNamingShadowStatsRecorder()
        )
    }

    @Test
    fun `explicit folder-only rejection never decides or clears the invisible name`() = runTest {
        val doc = document().copy(sourceType = "import")
        val result = commands.ignoreSuggestion(doc, "Invoices", suggestedName = null, includeName = false)
        assertEquals(SmartOrganizationResult.Applied, result)
        verify(settingsRepository).recordSmartSuggestionIgnored(DOCUMENT_ID,
            SmartSuggestionFingerprint.forFolder("Invoices", CONFIDENCE).storageKey())
        verify(settingsRepository, never()).recordSmartSuggestionIgnored(DOCUMENT_ID,
            SmartSuggestionFingerprint.forName(SUGGESTED_NAME, CONFIDENCE).storageKey())
        verify(documentsRepository, never()).updateSmartMetadata(any(), any(), any())
    }

    @Test
    fun `ignoring an import never decides its name, even when the caller includes it`() = runTest {
        val doc = document(preferredFolderName = "Invoices").copy(sourceType = SOURCE_TYPE_IMPORT)

        val result = commands.ignoreSuggestion(doc, null, suggestedName = "Learned name", includeName = true)

        assertEquals(SmartOrganizationResult.Applied, result)
        verify(settingsRepository).recordSmartSuggestionIgnored(DOCUMENT_ID,
            SmartSuggestionFingerprint.forFolder("Invoices", CONFIDENCE).storageKey())
        verify(settingsRepository, never()).recordSmartSuggestionIgnored(DOCUMENT_ID,
            SmartSuggestionFingerprint.forName("Learned name", CONFIDENCE).storageKey())
        verify(settingsRepository, never()).recordSmartSuggestionIgnored(DOCUMENT_ID,
            SmartSuggestionFingerprint.forName(SUGGESTED_NAME, CONFIDENCE).storageKey())
        verify(documentsRepository, never()).updateSmartMetadata(any(), any(), any())
    }

    @Test
    fun `an import applies its folder and keeps its own name`() = runTest {
        givenExistingFolder(id = 11L, name = "Invoices")
        val doc = document(preferredFolderName = "Invoices", suggestedFolderId = 11L)
            .copy(sourceType = SOURCE_TYPE_IMPORT)

        val result = commands.applyEditedSuggestion(
            doc = doc,
            name = SUGGESTED_NAME,
            category = null,
            folderName = "Invoices",
            visibleProposedFolderName = "Invoices"
        )

        assertEquals(SmartOrganizationResult.Applied, result)
        verify(documentsRepository, never()).renameDocumentWithNameSource(any(), any(), any())
        verify(correctionMemoryRepository, never()).recordTitleCorrection(any(), any(), any(), any())
        verify(settingsRepository, never()).recordSmartSuggestionAccepted(DOCUMENT_ID,
            SmartSuggestionFingerprint.forName(SUGGESTED_NAME, CONFIDENCE).storageKey())
        verify(settingsRepository).recordSmartSuggestionAccepted(DOCUMENT_ID,
            SmartSuggestionFingerprint.forFolder("Invoices", CONFIDENCE).storageKey())
        verify(documentsRepository).updateSmartMetadata(DOCUMENT_ID, CATEGORY, SUGGESTED_NAME)
        verify(documentsRepository).moveDocumentsToFolder(listOf(DOCUMENT_ID), 11L)
    }

    @Test
    fun `a scan's edited suggestion still applies and accepts the name`() = runTest {
        val result = commands.applyEditedSuggestion(
            doc = document(),
            name = SUGGESTED_NAME,
            category = null,
            folderName = null,
            visibleProposedFolderName = null
        )

        assertEquals(SmartOrganizationResult.Applied, result)
        verify(documentsRepository).renameDocumentWithNameSource(
            DOCUMENT_ID,
            SUGGESTED_NAME,
            DocumentNameSource.SMART_APPLIED
        )
        verify(settingsRepository).recordSmartSuggestionAccepted(DOCUMENT_ID,
            SmartSuggestionFingerprint.forName(SUGGESTED_NAME, CONFIDENCE).storageKey())
        verify(documentsRepository).updateSmartMetadata(DOCUMENT_ID, CATEGORY, null)
    }

    @Test
    fun `a cancelled write is rethrown, not reported as a failure`() = runTest {
        whenever(documentsRepository.renameDocumentWithNameSource(any(), any(), any()))
            .thenThrow(CancellationException("left the screen"))

        val thrown = runCatching { commands.applySmartName(document(), name = "Acme invoice") }
            .exceptionOrNull()

        assertTrue(thrown is CancellationException)
    }

    @Test
    fun `an accepted folder suggestion demotes the corrected rule before the move`() = runTest {
        givenExistingFolder(id = 11L, name = "Bills")

        val result = commands.applySmartFolder(
            doc = document(preferredFolderId = 3L, preferredFolderMemoryRuleId = "rule-1"),
            folderName = "Bills",
            category = null
        )

        assertEquals(SmartOrganizationResult.Applied, result)
        inOrder(documentsRepository, correctionMemoryRepository) {
            verify(correctionMemoryRepository).demoteRule(eq("rule-1"), any())
            verify(documentsRepository).moveDocumentsToFolder(listOf(DOCUMENT_ID), 11L)
        }
    }

    @Test
    fun `an accepted folder suggestion without a category leaves classification alone`() = runTest {
        givenExistingFolder(id = 11L, name = "Bills")

        commands.applySmartFolder(document(), folderName = "Bills", category = null)

        verify(documentsRepository, never()).updateSmartMetadata(any(), any(), any())
        verify(settingsRepository).recordSmartSuggestionAccepted(
            DOCUMENT_ID,
            SmartSuggestionFingerprint.forFolder("Bills", CONFIDENCE).storageKey()
        )
    }

    @Test
    fun `a confirmed category is written with the suggestion kept alive`() = runTest {
        givenExistingFolder(id = 11L, name = "Bills")

        commands.applySmartFolder(document(), folderName = "Bills", category = "receipt")

        verify(documentsRepository).updateSmartMetadata(DOCUMENT_ID, "receipt", SUGGESTED_NAME)
    }

    @Test
    fun `a blank folder name does nothing`() = runTest {
        val result = commands.applySmartFolder(document(), folderName = "  ", category = null)

        assertEquals(SmartOrganizationResult.NoOp, result)
        verifyNoInteractions(documentsRepository)
        verifyNoInteractions(correctionMemoryRepository)
    }

    @Test
    fun `an unresolvable folder target does nothing`() = runTest {
        val result = commands.applySmartFolder(
            doc = document(category = null),
            folderName = "Bills",
            category = null
        )

        assertEquals(SmartOrganizationResult.NoOp, result)
        verify(documentsRepository, never()).moveDocumentsToFolder(any(), any())
    }

    @Test
    fun `an accepted existing folder suggestion moves to that folder after a rename`() = runTest {
        givenExistingFolder(id = 11L, name = "Bills 2026")

        val result = commands.applySmartFolder(
            doc = document(preferredFolderName = "Bills", suggestedFolderId = 11L),
            folderName = "Bills",
            category = null
        )

        assertEquals(SmartOrganizationResult.Applied, result)
        verify(documentsRepository).moveDocumentsToFolder(listOf(DOCUMENT_ID), 11L)
        verify(foldersRepository, never()).createFolder(any())
    }

    @Test
    fun `an accepted existing folder suggestion whose folder is gone creates nothing`() = runTest {
        givenExistingFolder(id = 12L, name = "Contracts")

        val result = commands.applySmartFolder(
            doc = document(preferredFolderName = "Invoices", suggestedFolderId = 11L),
            folderName = "Invoices",
            category = null
        )

        assertEquals(SmartOrganizationResult.NoOp, result)
        verify(foldersRepository, never()).createFolder(any())
        verify(documentsRepository, never()).moveDocumentsToFolder(any(), any())
    }

    @Test
    fun `an edited suggestion keeping a vanished suggested folder creates nothing`() = runTest {
        givenExistingFolder(id = 12L, name = "Contracts")

        val result = commands.applyEditedSuggestion(
            doc = document(preferredFolderName = "Invoices", suggestedFolderId = 11L),
            name = SUGGESTED_NAME,
            category = null,
            folderName = "Invoices",
            visibleProposedFolderName = "Invoices"
        )

        assertEquals(SmartOrganizationResult.Applied, result)
        verify(foldersRepository, never()).createFolder(any())
        verify(documentsRepository, never()).moveDocumentsToFolder(any(), any())
    }

    @Test
    fun `an accepted name is applied and recorded as a correction`() = runTest {
        val result = commands.applySmartName(document(), name = "Acme invoice")

        assertEquals(SmartOrganizationResult.Applied, result)
        verify(documentsRepository).renameDocumentWithNameSource(
            DOCUMENT_ID,
            "Acme invoice",
            DocumentNameSource.SMART_APPLIED
        )
        verify(correctionMemoryRepository).recordTitleCorrection(
            analysisType = ANALYSIS_TYPE,
            issuer = ISSUER,
            title = "Acme invoice",
            confidence = CONFIDENCE
        )
        verify(documentsRepository).updateSmartMetadata(DOCUMENT_ID, CATEGORY, null)
    }

    @Test
    fun `an accepted lowercase name is saved with a capital first letter`() = runTest {
        commands.applySmartName(document(), name = "acme invoice")

        verify(documentsRepository).renameDocumentWithNameSource(
            DOCUMENT_ID,
            "Acme invoice",
            DocumentNameSource.SMART_APPLIED
        )
    }

    @Test
    fun `accepting the name the document already has skips the rename`() = runTest {
        commands.applySmartName(document(), name = DISPLAY_NAME)

        verify(documentsRepository, never()).renameDocumentWithNameSource(any(), any(), any())
        verify(documentsRepository).updateSmartMetadata(DOCUMENT_ID, CATEGORY, null)
    }

    @Test
    fun `a blank name does nothing`() = runTest {
        assertEquals(
            SmartOrganizationResult.NoOp,
            commands.applySmartName(document(), name = "   ")
        )
        verifyNoInteractions(documentsRepository)
    }

    @Test
    fun `ignoring records a fingerprint for every distinct visible name`() = runTest {
        val result = commands.ignoreSuggestion(
            doc = document(),
            proposedFolderName = null,
            suggestedName = "Learned name"
        )

        assertEquals(SmartOrganizationResult.Applied, result)
        verify(settingsRepository).recordSmartSuggestionIgnored(
            DOCUMENT_ID,
            SmartSuggestionFingerprint.forName("Learned name", CONFIDENCE).storageKey()
        )
        verify(settingsRepository).recordSmartSuggestionIgnored(
            DOCUMENT_ID,
            SmartSuggestionFingerprint.forName(SUGGESTED_NAME, CONFIDENCE).storageKey()
        )
    }

    @Test
    fun `ignoring falls back to the folder name the screen showed`() = runTest {
        commands.ignoreSuggestion(
            doc = document(preferredFolderName = "Bills"),
            proposedFolderName = null,
            suggestedName = null
        )

        verify(settingsRepository).recordSmartSuggestionIgnored(
            DOCUMENT_ID,
            SmartSuggestionFingerprint.forFolder("Bills", CONFIDENCE).storageKey()
        )
    }

    @Test
    fun `ignoring with nothing visible does nothing`() = runTest {
        val result = commands.ignoreSuggestion(
            doc = document(suggestedName = null),
            proposedFolderName = null,
            suggestedName = null
        )

        assertEquals(SmartOrganizationResult.NoOp, result)
        verifyNoInteractions(settingsRepository)
    }

    @Test
    fun `a failed write is reported`() = runTest {
        whenever(documentsRepository.renameDocumentWithNameSource(any(), any(), any()))
            .thenThrow(IllegalStateException("database closed"))

        assertTrue(
            commands.applySmartName(document(), name = "Acme invoice")
                is SmartOrganizationResult.Failed
        )
    }

    @Test
    fun `an unchanged title records no correction`() = runTest {
        commands.recordTitleCorrectionIfChanged(document(), newName = "  $DISPLAY_NAME  ")

        verifyNoInteractions(correctionMemoryRepository)
    }

    @Test
    fun `forgetting is skipped when the issuer taught nothing`() = runTest {
        val result = commands.forgetCorrectionsForIssuer(
            document(hasCorrectionMemoryForIssuer = false)
        )

        assertEquals(SmartOrganizationResult.NoOp, result)
        verifyNoInteractions(correctionMemoryRepository)
    }

    @Test
    fun `forgetting drops every correction for the issuer`() = runTest {
        val result = commands.forgetCorrectionsForIssuer(
            document(hasCorrectionMemoryForIssuer = true)
        )

        assertEquals(SmartOrganizationResult.Applied, result)
        verify(correctionMemoryRepository).forgetCorrectionsForIssuer(ISSUER)
    }

    private suspend fun givenExistingFolder(id: Long, name: String) {
        whenever(foldersRepository.getFolders()).thenReturn(
            flowOf(listOf(FolderItem(id = id, name = name, createdAt = 0L)))
        )
    }

    private fun document(
        category: String? = CATEGORY,
        suggestedName: String? = SUGGESTED_NAME,
        preferredFolderName: String? = null,
        preferredFolderId: Long? = null,
        suggestedFolderId: Long? = null,
        preferredFolderMemoryRuleId: String? = null,
        hasCorrectionMemoryForIssuer: Boolean = false
    ) = DocumentDetailUiModel(
        id = DOCUMENT_ID,
        fileName = "$DISPLAY_NAME.pdf",
        displayName = DISPLAY_NAME,
        formattedDate = "01 Mar 2026, 10:00",
        pageCount = 1,
        thumbnailUri = null,
        fileUri = "secure/invoice.bdpdf",
        ocrStatus = OcrStatus.DONE,
        extractedText = null,
        category = category,
        suggestedName = suggestedName,
        preferredFolderName = preferredFolderName,
        preferredFolderId = preferredFolderId,
        suggestedFolderId = suggestedFolderId,
        preferredFolderMemoryRuleId = preferredFolderMemoryRuleId,
        analysisType = ANALYSIS_TYPE,
        analysisIssuer = ISSUER,
        analysisConfidence = CONFIDENCE,
        hasCorrectionMemoryForIssuer = hasCorrectionMemoryForIssuer
    )

    private companion object {
        const val DOCUMENT_ID = 42L
        const val DISPLAY_NAME = "Scan 2026-03-01"
        const val SUGGESTED_NAME = "Acme invoice 2026-03"
        const val CATEGORY = "invoice"
        const val ANALYSIS_TYPE = "INVOICE"
        const val ISSUER = "Acme"
        const val CONFIDENCE = 0.9f
    }
}
