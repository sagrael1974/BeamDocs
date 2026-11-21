package com.rafaelpaula.beamdocs.documents.ui.contract

import com.rafaelpaula.beamdocs.documents.domain.naming.SuggestedNameBasis
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class DocumentDetailUiModelTest {

    @Test
    fun `toDetailUiModel hides stale smart metadata while OCR is not done`() {
        listOf(
            OcrStatus.NONE,
            OcrStatus.PENDING,
            OcrStatus.PROCESSING,
            OcrStatus.NO_TEXT,
            OcrStatus.FAILED
        ).forEach { status ->
            val uiModel = recognizedDocument(status).toDetailUiModel(
                preferredFolderName = "Bank",
                folderName = "Archive",
                today = LocalDate.now()
            )

            assertEquals(status, uiModel.ocrStatus)
            assertEquals("partial text remains readable", uiModel.extractedText)
            assertEquals("Archive", uiModel.folderName)
            assertNull(uiModel.category)
            assertNull(uiModel.categoryLabel)
            assertNull(uiModel.suggestedName)
            assertNull(uiModel.learnedTitleProposal)
            assertEquals(false, uiModel.canAutoPrefillLearnedTitle)
            assertNull(uiModel.preferredFolderName)
            assertNull(uiModel.analysisType)
            assertNull(uiModel.analysisIssuer)
            assertNull(uiModel.analysisDate)
            assertNull(uiModel.analysisConfidence)
            assertNull(uiModel.analysisSignalFingerprint)
            assertNull(uiModel.namingFinalPrivacyBand)
            assertEquals(0, uiModel.namingSuppressedFieldCount)
            assertEquals(false, uiModel.canCreateA4Copy)
        }
    }

    @Test
    fun `toDetailUiModel keeps smart metadata when OCR is done`() {
        val uiModel = recognizedDocument(OcrStatus.DONE).toDetailUiModel(
            preferredFolderName = "Bank",
            learnedTitleProposal = "Smart Name",
            canAutoPrefillLearnedTitle = true,
            folderName = "Archive",
            today = LocalDate.now()
        )

        assertEquals("bank", uiModel.category)
        assertEquals("Smart Name", uiModel.suggestedName)
        assertEquals("Smart Name", uiModel.learnedTitleProposal)
        assertEquals(true, uiModel.canAutoPrefillLearnedTitle)
        assertEquals("Bank", uiModel.preferredFolderName)
        assertEquals("BANK", uiModel.analysisType)
        assertEquals("BNP PARIBAS", uiModel.analysisIssuer)
        assertEquals("2026-05-10", uiModel.analysisDate)
        assertEquals(0.91f, uiModel.analysisConfidence)
        assertEquals("fingerprint-v1", uiModel.analysisSignalFingerprint)
        assertEquals(String.format(Locale.getDefault(), "%.1f MB", 1.5), uiModel.formattedFileSize)
        assertEquals(PrivacySafetyBand.HIGH, uiModel.namingFinalPrivacyBand)
        assertEquals(2, uiModel.namingSuppressedFieldCount)
    }

    @Test
    fun `toDetailUiModel keeps A4 copy eligibility independent from OCR smart state`() {
        val uiModel = recognizedDocument(OcrStatus.PROCESSING).toDetailUiModel(
            canCreateA4Copy = true,
            today = LocalDate.now()
        )

        assertEquals(true, uiModel.canCreateA4Copy)
        assertNull(uiModel.category)
        assertNull(uiModel.suggestedName)
    }

    @Test
    fun `document detail reminder status treats today as scheduled and yesterday as overdue`() {
        val today = LocalDate.of(2026, 7, 5)

        assertEquals(
            DocumentDetailReminderStatus.Scheduled,
            documentDetailReminderStatus("2026-07-05", today)
        )
        assertEquals(
            DocumentDetailReminderStatus.Overdue,
            documentDetailReminderStatus("2026-07-04", today)
        )
        assertEquals(
            DocumentDetailReminderStatus.Scheduled,
            documentDetailReminderStatus("2026-07-06", today)
        )
        assertNull(documentDetailReminderStatus("not-a-date", today))
    }

    @Test
    fun `toDetailUiModel shows a valid document date only when OCR is done and never substitutes the date added`() {
        val done = recognizedDocument(OcrStatus.DONE).toDetailUiModel(today = LocalDate.now())

        assertEquals(DocumentDayFormat.format(LocalDate.of(2026, 5, 10), Locale.getDefault()), done.formattedDocumentDate)
        assertNull(recognizedDocument(OcrStatus.PENDING).toDetailUiModel(today = LocalDate.now()).formattedDocumentDate)
        assertNull(recognizedDocument(OcrStatus.DONE).copy(analysisDate = "2026-02-30").toDetailUiModel(today = LocalDate.now()).formattedDocumentDate)
        assertNull(recognizedDocument(OcrStatus.DONE).copy(analysisDate = null).toDetailUiModel(today = LocalDate.now()).formattedDocumentDate)
        assertEquals(false, done.formattedDate.isBlank())
    }

    @Test
    fun `a stored stand-alone title or issuer reaches the ui model and an older row does not`() {
        val standalone = recognizedDocument(OcrStatus.DONE).copy(
            category = null,
            analysisType = null,
            analysisIssuer = null,
            analysisConfidence = null,
            suggestedNameBasis = SuggestedNameBasis.CONCRETE_TITLE
        )

        assertEquals(true, standalone.toDetailUiModel(today = LocalDate.now()).isStandaloneTitleSuggestion)
        assertEquals(
            true,
            standalone.copy(suggestedNameBasis = SuggestedNameBasis.ISSUER).toDetailUiModel(today = LocalDate.now()).isStandaloneTitleSuggestion
        )
        assertEquals(false, standalone.copy(suggestedNameBasis = null).toDetailUiModel(today = LocalDate.now()).isStandaloneTitleSuggestion)
        assertEquals(
            false,
            standalone.copy(ocrStatus = OcrStatus.FAILED).toDetailUiModel(today = LocalDate.now()).isStandaloneTitleSuggestion
        )
        // A typed suggestion is never treated as stand-alone.
        assertEquals(
            false,
            recognizedDocument(OcrStatus.DONE).copy(suggestedNameBasis = SuggestedNameBasis.CONCRETE_TITLE)
                .toDetailUiModel(today = LocalDate.now()).isStandaloneTitleSuggestion
        )
    }

    private fun recognizedDocument(status: OcrStatus) = DocumentItem(
        id = 7L,
        fileName = "recognized.pdf",
        fileUri = "path/to/recognized.pdf",
        thumbnailUri = null,
        createdAt = 0L,
        pageCount = 1,
        fileSizeBytes = 1_572_864L,
        extractedText = "partial text remains readable",
        ocrStatus = status,
        folderId = 12L,
        category = "bank",
        suggestedName = "Smart Name",
        analysisType = "BANK",
        analysisIssuer = "BNP PARIBAS",
        analysisDate = "2026-05-10",
        analysisConfidence = 0.91f,
        analysisSignalFingerprint = "fingerprint-v1",
        namingFinalPrivacyBand = PrivacySafetyBand.HIGH,
        namingSuppressedFieldCount = 2
    )
}
