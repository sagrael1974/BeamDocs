package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentCardTest {
    @Test
    fun `document card keeps shared 76dp thumbnail contract`() {
        assertEquals(76.dp, DocumentCardMetrics().stableThumbnailSize)
        assertEquals(76.dp, DocumentCardMetrics(thumbnailSize = 96.dp).stableThumbnailSize)
    }

    @Test
    fun `document card keeps shared 92dp outer rhythm`() {
        assertEquals(92.dp, DocumentCardMetrics().outerMinHeight)
        assertEquals(92.dp, DocumentCardMetrics(thumbnailSize = 64.dp).outerMinHeight)
    }

    @Test
    fun `taller thumbnail grows the outer height beyond the shared minimum`() {
        val metrics = DocumentCardMetrics(
            thumbnailSize = BeamUi.documentThumbnailMaxSize,
            verticalPadding = 24.dp
        )

        assertEquals(BeamUi.documentThumbnailMaxSize + 48.dp, metrics.outerMinHeight)
    }

    @Test
    fun `date and page count share one line while they fit`() {
        assertTrue(
            documentMetaFitsOneLine(
                measuredWidthPx = 300,
                availableWidthPx = 320,
                allowDateWrap = false
            )
        )
    }

    @Test
    fun `an exactly fitting metadata line stays on one line`() {
        assertTrue(
            documentMetaFitsOneLine(
                measuredWidthPx = 320,
                availableWidthPx = 320,
                allowDateWrap = false
            )
        )
    }

    @Test
    fun `the page count drops to a second line instead of truncating the date`() {
        assertFalse(
            documentMetaFitsOneLine(
                measuredWidthPx = 321,
                availableWidthPx = 320,
                allowDateWrap = false
            )
        )
    }

    @Test
    fun `the large text path always stacks the metadata`() {
        assertFalse(
            documentMetaFitsOneLine(
                measuredWidthPx = 10,
                availableWidthPx = 320,
                allowDateWrap = true
            )
        )
    }

    @Test
    fun `an unmeasured card stacks rather than clipping a single line`() {
        assertFalse(
            documentMetaFitsOneLine(
                measuredWidthPx = 10,
                availableWidthPx = 0,
                allowDateWrap = false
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
