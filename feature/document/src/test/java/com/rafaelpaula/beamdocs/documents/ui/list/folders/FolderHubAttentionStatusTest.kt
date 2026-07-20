package com.rafaelpaula.beamdocs.documents.ui.list.folders

import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class FolderHubAttentionStatusTest {

    @Test
    fun `reminder microstatus calls out due tomorrow`() {
        val status = attentionReminderStatus(
            reminders = listOf(reminder(dueDateIso = "2026-07-21", status = ReminderStatus.LATER)),
            today = LocalDate.parse("2026-07-20")
        )

        assertEquals(R.string.folders_attention_status_due_tomorrow, status.stringRes)
    }

    @Test
    fun `unfiled microstatus uses oldest unfiled age`() {
        val zoneId = ZoneId.of("Europe/Berlin")
        val status = attentionUnfiledStatus(
            unfiledDocuments = listOf(
                document(createdAtMillis = LocalDate.parse("2026-07-17").atStartOfDay(zoneId).toInstant().toEpochMilli()),
                document(createdAtMillis = LocalDate.parse("2026-07-19").atStartOfDay(zoneId).toInstant().toEpochMilli())
            ),
            today = LocalDate.parse("2026-07-20"),
            zoneId = zoneId
        )

        assertEquals(R.plurals.folders_attention_status_unfiled_age_days, status.pluralRes)
        assertEquals(2, status.quantity)
        assertEquals(3, status.secondaryQuantity)
    }

    private fun reminder(
        dueDateIso: String,
        status: ReminderStatus
    ): DocumentReminderUiModel =
        DocumentReminderUiModel(
            reminderId = "reminder-$dueDateIso",
            documentId = 1L,
            title = "Reminder",
            documentName = "Document",
            dueDateIso = dueDateIso,
            formattedDueDate = dueDateIso,
            status = status
        )

    private fun document(createdAtMillis: Long): DocumentUiModel =
        DocumentUiModel(
            id = createdAtMillis,
            fileName = "scan.pdf",
            displayName = "Scan",
            createdAtMillis = createdAtMillis,
            formattedDate = "17 Jul 2026",
            pageCount = 1,
            thumbnailUri = null,
            fileUri = "file://scan.pdf",
            formattedSize = "",
            ocrStatus = com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus.DONE,
            extractedText = null,
            folderId = null
        )
}
