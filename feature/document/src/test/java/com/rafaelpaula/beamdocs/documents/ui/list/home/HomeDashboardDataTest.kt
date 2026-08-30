package com.rafaelpaula.beamdocs.documents.ui.list.home

import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import org.junit.Assert.assertEquals
import org.junit.Test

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

    private fun dashboardData(documentIds: List<Long>): HomeDashboardData =
        HomeDashboardData(
            documents = documentIds.map(::document),
            remindersByDocumentId = emptyMap(),
            selectedIds = setOf(documentIds.first()),
            totalDocumentCount = documentIds.size,
            activeReminderCount = 0,
            nextReminder = null
        )

    private fun document(id: Long): DocumentUiModel =
        DocumentUiModel(
            id = id,
            fileName = "scan-$id.pdf",
            displayName = "Scan $id",
            createdAtMillis = id,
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
}
