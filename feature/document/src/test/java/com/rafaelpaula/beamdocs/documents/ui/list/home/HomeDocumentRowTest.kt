package com.rafaelpaula.beamdocs.documents.ui.list.home

import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDocumentRowTest {
    @Test
    fun `fresh unfiled document stays neutral`() {
        val document = document(createdAtMillis = NOW - days(2), folderId = null)

        assertFalse(document.isUnfiledAttentionState(nowMillis = NOW))
    }

    @Test
    fun `old unfiled document needs attention`() {
        val document = document(createdAtMillis = NOW - days(3), folderId = null)

        assertTrue(document.isUnfiledAttentionState(nowMillis = NOW))
    }

    @Test
    fun `filed document does not need unfiled attention`() {
        val document = document(createdAtMillis = NOW - days(10), folderId = 12L)

        assertFalse(document.isUnfiledAttentionState(nowMillis = NOW))
    }

    @Test
    fun `missing creation time stays neutral`() {
        val document = document(createdAtMillis = 0L, folderId = null)

        assertFalse(document.isUnfiledAttentionState(nowMillis = NOW))
    }

    private fun document(
        createdAtMillis: Long,
        folderId: Long?
    ): DocumentUiModel =
        DocumentUiModel(
            id = 1L,
            fileName = "scan.pdf",
            displayName = "Scan",
            createdAtMillis = createdAtMillis,
            formattedDate = "21 Jul 2026",
            pageCount = 1,
            thumbnailUri = null,
            fileUri = "local",
            formattedSize = "",
            ocrStatus = OcrStatus.DONE,
            extractedText = null,
            folderId = folderId,
            folderName = folderId?.let { "Folder" }
        )

    private fun days(value: Long): Long = value * 24L * 60L * 60L * 1000L

    private companion object {
        private const val NOW = 1_779_456_000_000L
    }
}
