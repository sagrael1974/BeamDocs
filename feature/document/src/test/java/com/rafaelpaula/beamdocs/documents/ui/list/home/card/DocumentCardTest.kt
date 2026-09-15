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
    fun `the name keeps two lines and grows to three at 150 percent and four at 200 percent`() {
        assertEquals(2, DOCUMENT_CARD_TITLE_MIN_LINES)
        assertEquals(2, documentCardTitleMaxLines(fontScale = 1f))
        assertEquals(2, documentCardTitleMaxLines(fontScale = 1.3f))
        assertEquals(3, documentCardTitleMaxLines(fontScale = 1.5f))
        assertEquals(3, documentCardTitleMaxLines(fontScale = 1.7f))
        assertEquals(4, documentCardTitleMaxLines(fontScale = 2f))
    }

    @Test
    fun `the star follows the last line of a fitting name that has room`() {
        assertEquals(
            DocumentCardStarPlacement.AfterLine(1),
            documentCardStarPlacement(nameOverflows = false, lineRightsPx = listOf(290f, 200f), availableWidthPx = 300, starSlotPx = 60)
        )
        assertEquals(
            DocumentCardStarPlacement.AfterLine(0),
            documentCardStarPlacement(nameOverflows = false, lineRightsPx = listOf(240f), availableWidthPx = 300, starSlotPx = 60)
        )
    }

    @Test
    fun `a full last line moves the star to an earlier line instead of shortening the name`() {
        assertEquals(
            DocumentCardStarPlacement.AfterLine(0),
            documentCardStarPlacement(nameOverflows = false, lineRightsPx = listOf(220f, 295f), availableWidthPx = 300, starSlotPx = 60)
        )
    }

    @Test
    fun `the star takes a slot only from a name that ends in an ellipsis or fills every line`() {
        assertEquals(
            DocumentCardStarPlacement.BesideName,
            documentCardStarPlacement(nameOverflows = true, lineRightsPx = listOf(100f, 100f), availableWidthPx = 300, starSlotPx = 60)
        )
        assertEquals(
            DocumentCardStarPlacement.BesideName,
            documentCardStarPlacement(nameOverflows = false, lineRightsPx = listOf(241f, 290f), availableWidthPx = 300, starSlotPx = 60)
        )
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
