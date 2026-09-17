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
    fun `document card keeps shared 72dp thumbnail contract`() {
        assertEquals(72.dp, DocumentCardMetrics().stableThumbnailSize)
        assertEquals(72.dp, DocumentCardMetrics(thumbnailSize = 96.dp).stableThumbnailSize)
    }

    @Test
    fun `document card keeps shared 88dp outer rhythm`() {
        assertEquals(88.dp, DocumentCardMetrics().outerMinHeight)
        assertEquals(88.dp, DocumentCardMetrics(thumbnailSize = 64.dp).outerMinHeight)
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
    fun `folder and page count share one line while they fit`() {
        assertTrue(documentMetaFitsOneLine(measuredWidthPx = 300, availableWidthPx = 320))
    }

    @Test
    fun `an exactly fitting metadata line stays on one line`() {
        assertTrue(documentMetaFitsOneLine(measuredWidthPx = 320, availableWidthPx = 320))
    }

    @Test
    fun `the page count drops to a second line instead of truncating the folder`() {
        assertFalse(documentMetaFitsOneLine(measuredWidthPx = 321, availableWidthPx = 320))
    }

    @Test
    fun `an unmeasured card stacks rather than clipping a single line`() {
        assertFalse(documentMetaFitsOneLine(measuredWidthPx = 10, availableWidthPx = 0))
    }

    @Test
    fun `the name may take two lines, three from 130 percent and four at 200 percent`() {
        assertEquals(2, documentCardTitleMaxLines(fontScale = 1f))
        assertEquals(2, documentCardTitleMaxLines(fontScale = 1.15f))
        assertEquals(3, documentCardTitleMaxLines(fontScale = 1.3f))
        assertEquals(3, documentCardTitleMaxLines(fontScale = 1.5f))
        assertEquals(3, documentCardTitleMaxLines(fontScale = 1.7f))
        assertEquals(4, documentCardTitleMaxLines(fontScale = 2f))
    }

    @Test
    fun `the menu slot is centred on the standard thumbnail`() {
        assertEquals(12.dp, documentCardMenuTopInset(thumbnailSize = 72.dp, touchTarget = 48.dp))
        assertEquals(12.dp, documentCardMenuTopInset(thumbnailSize = DocumentCardMetrics().stableThumbnailSize))
    }

    @Test
    fun `the space before every name separator does not break`() {
        val dot = Char(0xB7)
        val keep = Char(0xA0)

        assertEquals(
            "Nordwind Versorgung$keep$dot Rechnung$keep$dot 2026",
            documentCardTitleForDisplay("Nordwind Versorgung $dot Rechnung $dot 2026")
        )
    }

    @Test
    fun `a name without a spaced separator is shown as stored`() {
        val dot = Char(0xB7)

        assertEquals("invoice", documentCardTitleForDisplay("invoice"))
        assertEquals("A${dot}B", documentCardTitleForDisplay("A${dot}B"))
        assertEquals("A ${dot}B", documentCardTitleForDisplay("A ${dot}B"))
    }

    @Test
    fun `a thumbnail smaller than the menu slot gets no gap above the slot`() {
        assertEquals(0.dp, documentCardMenuTopInset(thumbnailSize = 40.dp, touchTarget = 48.dp))
        assertEquals(0.dp, documentCardMenuTopInset(thumbnailSize = 48.dp, touchTarget = 48.dp))
    }

    @Test
    fun `statuses read deadline first, then signed copy, and a card without either has no region`() {
        assertEquals(
            listOf(DocumentCardStatus.Deadline, DocumentCardStatus.SignedCopy),
            documentCardStatuses(hasDeadline = true, isSignedCopy = true)
        )
        assertEquals(listOf(DocumentCardStatus.Deadline), documentCardStatuses(hasDeadline = true, isSignedCopy = false))
        assertEquals(listOf(DocumentCardStatus.SignedCopy), documentCardStatuses(hasDeadline = false, isSignedCopy = true))
        assertEquals(emptyList<DocumentCardStatus>(), documentCardStatuses(hasDeadline = false, isSignedCopy = false))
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
