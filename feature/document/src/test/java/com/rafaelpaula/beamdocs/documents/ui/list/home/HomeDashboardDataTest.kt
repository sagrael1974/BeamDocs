package com.rafaelpaula.beamdocs.documents.ui.list.home

import com.rafaelpaula.beamdocs.documents.domain.ocr.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListDateContext
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListGrouping
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListItem
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.list.buildDocumentListItems
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

class HomeDashboardDataTest {

    @Test
    fun `recent preview keeps the newest documents in order`() {
        val data = dashboardData(documentIds = listOf(5L, 4L, 3L, 2L, 1L))

        val recent = data.recentDocuments(limit = 3)

        assertEquals(listOf(5L, 4L, 3L), recent.documents.map { it.id })
    }

    @Test
    fun `recent preview carries reminders and selection through`() {
        val data = dashboardData(documentIds = listOf(1L, 2L))

        val recent = data.recentDocuments(limit = 1)

        assertEquals(data.remindersByDocumentId, recent.remindersByDocumentId)
        assertEquals(data.selectedIds, recent.selectedIds)
    }

    @Test
    fun `recent preview never exceeds the available documents`() {
        val data = dashboardData(documentIds = listOf(1L))

        assertEquals(1, data.recentDocuments(limit = 7).documents.size)
    }

    @Test
    fun `recent preview drops a day heading whose documents fall past the limit`() {
        // Ids 5 and 4 were added today, 3 to 1 on earlier days.
        val data = dashboardData(documentIds = listOf(5L, 4L, 3L, 2L, 1L))

        val recent = data.recentDocuments(limit = 2)

        assertEquals(listOf("date-added-2026-09-15", "document-5", "document-4"), recent.items.map(DocumentListItem::key))
        assertEquals(listOf(5L, 4L), recent.documents.map { it.id })
    }

    private fun dashboardData(documentIds: List<Long>): HomeDashboardData {
        val documents = documentIds.map(::document)
        return HomeDashboardData(
            documents = documents,
            listItems = buildDocumentListItems(
                documents = documents,
                grouping = DocumentListGrouping.DateAdded,
                dateContext = DocumentListDateContext.at(Today, ZoneOffset.UTC)
            ),
            remindersByDocumentId = emptyMap(),
            selectedIds = setOf(documentIds.first()),
            totalDocumentCount = documentIds.size,
            reminderSummary = null,
            unfiledCount = 0,
            latestScan = null
        )
    }

    private fun document(id: Long): DocumentUiModel =
        DocumentUiModel(
            id = id,
            fileName = "scan-$id.pdf",
            displayName = "Scan $id",
            // Ids 4 and above land on the reference day, lower ids one day earlier each.
            createdAtMillis = Today.minus(Duration.ofDays((4L - id).coerceAtLeast(0L))).toEpochMilli(),
            formattedDate = "21 Jul 2026",
            pageCount = 1,
            thumbnailUri = null,
            fileUri = "local",
            formattedSize = "",
            ocrStatus = OcrStatus.DONE,
            extractedText = null,
            folderId = null,
            folderName = null
        )

    private companion object {
        val Today: Instant = Instant.parse("2026-09-15T10:00:00Z")
    }
}
