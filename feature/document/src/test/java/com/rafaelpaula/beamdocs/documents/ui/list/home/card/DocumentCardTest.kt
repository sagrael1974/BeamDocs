package com.rafaelpaula.beamdocs.documents.ui.list.home.card

import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentCardTest {
    @Test
    fun `document card keeps shared 80dp thumbnail contract`() {
        assertEquals(80.dp, DocumentCardMetrics().stableThumbnailSize)
        assertEquals(80.dp, DocumentCardMetrics(thumbnailSize = 96.dp).stableThumbnailSize)
    }

    @Test
    fun `document card keeps shared 96dp outer rhythm`() {
        assertEquals(96.dp, DocumentCardMetrics().outerMinHeight)
        assertEquals(96.dp, DocumentCardMetrics(thumbnailSize = 64.dp).outerMinHeight)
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
        assertEquals(16.dp, documentCardMenuTopInset(thumbnailSize = DocumentCardMetrics().stableThumbnailSize))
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
    fun `statuses read favorite, deadline, then signed copy, and a card without any has no region`() {
        assertEquals(
            listOf(DocumentCardStatus.Favorite, DocumentCardStatus.Deadline, DocumentCardStatus.SignedCopy),
            documentCardStatuses(isFavorite = true, hasDeadline = true, isSignedCopy = true)
        )
        assertEquals(
            listOf(DocumentCardStatus.Favorite),
            documentCardStatuses(isFavorite = true, hasDeadline = false, isSignedCopy = false)
        )
        assertEquals(
            listOf(DocumentCardStatus.Deadline),
            documentCardStatuses(isFavorite = false, hasDeadline = true, isSignedCopy = false)
        )
        assertEquals(
            listOf(DocumentCardStatus.SignedCopy),
            documentCardStatuses(isFavorite = false, hasDeadline = false, isSignedCopy = true)
        )
        assertEquals(
            emptyList<DocumentCardStatus>(),
            documentCardStatuses(isFavorite = false, hasDeadline = false, isSignedCopy = false)
        )
    }
}
