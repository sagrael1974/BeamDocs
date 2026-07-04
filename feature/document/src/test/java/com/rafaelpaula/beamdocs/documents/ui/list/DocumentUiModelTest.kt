package com.rafaelpaula.beamdocs.documents.ui.list

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentItem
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
}
