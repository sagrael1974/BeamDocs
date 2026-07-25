package com.rafaelpaula.beamdocs.documents.ui.list.home

import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeDocumentRowTest {
    @Test
    fun `document card keeps shared 76dp thumbnail contract`() {
        assertEquals(76.dp, stableDocumentThumbnailSize(BeamUi.documentCardThumbnailSize))
        assertEquals(76.dp, stableDocumentThumbnailSize(96.dp))
    }

    @Test
    fun `document card keeps shared 92dp outer rhythm`() {
        assertEquals(
            92.dp,
            documentCardOuterMinHeight(
                thumbnailSize = BeamUi.documentCardThumbnailSize,
                verticalPadding = BeamUi.documentCardVerticalPadding
            )
        )
        assertEquals(
            92.dp,
            documentCardOuterMinHeight(
                thumbnailSize = 64.dp,
                verticalPadding = BeamUi.documentCardVerticalPadding
            )
        )
    }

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
