package com.rafaelpaula.beamdocs.documents.ui.reminders

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderListRowTest {

    @Test
    fun `does not render document name when it matches reminder title ignoring case and whitespace`() {
        assertFalse(
            shouldShowReminderDocumentName(
                reminder(title = "  Invoice April  ", documentName = "invoice april")
            )
        )
    }

    @Test
    fun `renders document name when it differs from reminder title`() {
        assertTrue(
            shouldShowReminderDocumentName(
                reminder(title = "Pay invoice", documentName = "Invoice April")
            )
        )
    }

    @Test
    fun `does not render empty document name`() {
        assertFalse(
            shouldShowReminderDocumentName(
                reminder(title = "Pay invoice", documentName = "  ")
            )
        )
    }

    private fun reminder(
        title: String,
        documentName: String
    ) = DocumentReminderUiModel(
        reminderId = "reminder-1",
        documentId = 1L,
        title = title,
        documentName = documentName,
        dueDateIso = "2026-08-09",
        formattedDueDate = "9 Aug 2026",
        compactDueDate = "09.08",
        status = ReminderStatus.TODAY
    )
}
