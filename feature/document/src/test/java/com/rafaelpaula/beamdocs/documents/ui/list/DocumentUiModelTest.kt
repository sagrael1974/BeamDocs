package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.domain.naming.PrivacySafetyBand
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Test

class DocumentUiModelTest {
    @Test
    fun `toUiModel does not derive formatted size from filesystem`() {
        val pdf = Files.createTempFile("beamdocs-size-mapping", ".pdf").toFile()
        pdf.writeBytes(ByteArray(2048))

        val uiModel = DocumentItem(
            id = 1L,
            fileName = "Invoice.pdf",
            fileUri = pdf.absolutePath,
            thumbnailUri = null,
            createdAt = 0L,
            pageCount = 1,
            isFavorite = true
        ).toUiModel()

        assertEquals("", uiModel.formattedSize)
        assertEquals(true, uiModel.isFavorite)
    }

    @Test
    fun `toUiModel resolves list title without changing display name`() {
        val uiModel = DocumentItem(
            id = 1L,
            fileName = "Scan 2026-07-05.pdf",
            fileUri = "/tmp/document.pdf",
            thumbnailUri = null,
            createdAt = 0L,
            pageCount = 1,
            ocrStatus = OcrStatus.DONE,
            suggestedName = "Faktura 2026-07-05",
            analysisConfidence = 0.7f,
            namingFinalPrivacyBand = PrivacySafetyBand.HIGH,
            nameSource = DocumentNameSource.GENERATED
        ).toUiModel()

        assertEquals("Scan 2026-07-05", uiModel.displayName)
        assertEquals("Faktura 2026-07-05", uiModel.listTitle)
    }
}
