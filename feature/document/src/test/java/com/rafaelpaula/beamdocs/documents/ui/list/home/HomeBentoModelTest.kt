package com.rafaelpaula.beamdocs.documents.ui.list.home

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentNameSource
import com.rafaelpaula.beamdocs.documents.domain.model.LatestScanSummary
import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListDateContext
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListRelativeDay
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.HOME_RECENT_PREVIEW_LIMIT
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderSummary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which bento tiles Start shows and where (slice 2.2), and the latest-scan tile model. */
class HomeBentoModelTest {

    @Test
    fun `scan beside due dates and the total, unfiled row under both`() {
        val plan = homeBentoPlan(data(), fontScale = 1f)

        assertEquals(HomeBentoTile.LastScan, plan.lead)
        assertEquals(listOf(HomeBentoTile.DueDates, HomeBentoTile.OnThisPhone), plan.stack)
        assertTrue(plan.showUnfiled)
    }

    @Test
    fun `without due dates the total fills the right column`() {
        val plan = homeBentoPlan(data(dueDates = null), fontScale = 1f)

        assertEquals(HomeBentoTile.LastScan, plan.lead)
        assertEquals(listOf(HomeBentoTile.OnThisPhone), plan.stack)
    }

    @Test
    fun `without a scan the right column runs the full width`() {
        val plan = homeBentoPlan(data(latestScan = null), fontScale = 1f)

        assertNull(plan.lead)
        assertEquals(listOf(HomeBentoTile.DueDates, HomeBentoTile.OnThisPhone), plan.stack)
    }

    @Test
    fun `no document in no folder drops the third row`() {
        assertFalse(homeBentoPlan(data(unfiledCount = 0), fontScale = 1f).showUnfiled)
    }

    @Test
    fun `from font scale one and a half the bento is one column`() {
        val below = homeBentoPlan(data(), fontScale = 1.49f)
        val at = homeBentoPlan(data(), fontScale = HOME_BENTO_SINGLE_COLUMN_FONT_SCALE)

        assertEquals(HomeBentoTile.LastScan, below.lead)
        assertNull(at.lead)
        assertEquals(listOf(HomeBentoTile.LastScan, HomeBentoTile.DueDates, HomeBentoTile.OnThisPhone), at.stack)
    }

    @Test
    fun `nothing to show is an empty bento`() {
        val plan = homeBentoPlan(data(latestScan = null, dueDates = null, documentCount = 0, unfiledCount = 0), 1f)

        assertTrue(plan.isEmpty)
    }

    @Test
    fun `D5 the recent preview stays six documents`() {
        assertEquals(6, HOME_RECENT_PREVIEW_LIMIT)
        assertFalse(shouldShowViewAllDocuments(totalDocumentCount = 6, visibleDocumentCount = 6))
        assertTrue(shouldShowViewAllDocuments(totalDocumentCount = 7, visibleDocumentCount = 6))
        assertTrue(shouldShowViewAllDocuments(totalDocumentCount = 8, visibleDocumentCount = 6))
    }

    @Test
    fun `latest scan reuses the preview model and reads the list's day heading`() {
        val context = DocumentListDateContext.at(Instant.parse("2026-11-30T10:00:00Z"), ZoneOffset.UTC)
        val inPreview = document(id = 5L)
        val summary = LatestScanSummary(5L, "Scan.pdf", null, null, Instant.parse("2026-11-29T08:00:00Z").toEpochMilli(), 3, DocumentNameSource.USER)

        val scan = summary.toHomeLatestScan(preview = listOf(inPreview), dateContext = context)

        assertSame(inPreview, scan.document)
        assertEquals(LocalDate.of(2026, 11, 29), scan.day.day)
        assertEquals(DocumentListRelativeDay.Yesterday, scan.day.relativeDay)
    }

    @Test
    fun `latest scan outside the preview is built from the projection alone`() {
        val context = DocumentListDateContext.at(Instant.parse("2026-11-30T10:00:00Z"), ZoneOffset.UTC)
        val summary = LatestScanSummary(9L, "faktura prad.pdf", 4L, "Folder", 0L, 2, DocumentNameSource.GENERATED)

        val scan = summary.toHomeLatestScan(preview = emptyList(), dateContext = context)

        assertEquals(9L, scan.document.id)
        assertEquals("faktura prad", scan.document.displayName)
        // The card's casing rule, so the tile and the card never name one scan differently.
        assertEquals("Faktura prad", scan.document.listTitle)
        assertEquals("Folder", scan.document.folderName)
        assertEquals(2, scan.document.pageCount)
        assertNull(scan.document.extractedText)
        assertNull(scan.document.thumbnailUri)
        assertEquals("", scan.document.fileUri)
        assertEquals(DocumentListRelativeDay.FullDate, scan.day.relativeDay)
    }

    private fun data(
        latestScan: HomeLatestScan? = HomeLatestScan(
            document(1L),
            com.rafaelpaula.beamdocs.documents.ui.list.DocumentListItem.DateAddedHeader(
                LocalDate.of(2026, 11, 30),
                DocumentListRelativeDay.Today
            )
        ),
        dueDates: ReminderSummary? = ReminderSummary(count = 2, mostUrgent = reminder()),
        documentCount: Int = 12,
        unfiledCount: Int = 3
    ) = HomeBentoData(latestScan, dueDates, documentCount, unfiledCount)

    private fun document(id: Long) = DocumentUiModel(
        id = id,
        fileName = "document-$id.pdf",
        displayName = "Document $id",
        formattedDate = "",
        pageCount = 1,
        thumbnailUri = null,
        fileUri = "",
        formattedSize = "",
        ocrStatus = OcrStatus.NONE,
        extractedText = null
    )

    private fun reminder() = DocumentReminderUiModel(
        reminderId = "r",
        documentId = 1L,
        title = "r",
        documentName = "",
        dueDateIso = "2026-12-01",
        formattedDueDate = "1 Dec 2026",
        compactDueDate = "01.12",
        status = ReminderStatus.TOMORROW
    )
}
