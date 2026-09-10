package com.rafaelpaula.beamdocs.documents.ui.reminders

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DocumentReminderUiModelTest {

    private val today = LocalDate.of(2026, 6, 7)
    private val documents = listOf(
        document(id = 1, name = "Invoice A"),
        document(id = 2, name = "Notice B"),
        document(id = 3, name = "Contract C"),
        document(id = 4, name = "Letter D"),
        document(id = 5, name = "Later E")
    )

    @Test
    fun `maps status relative to local calendar date`() {
        val reminders = buildReminderUiModels(
            reminders = listOf(
                reminder("overdue", 1, "2026-06-06"),
                reminder("today", 2, "2026-06-07"),
                reminder("tomorrow", 3, "2026-06-08"),
                reminder("upcoming", 4, "2026-06-14"),
                reminder("later", 5, "2026-06-15")
            ),
            documents = documents,
            today = today
        )

        assertEquals(
            listOf(
                ReminderStatus.OVERDUE,
                ReminderStatus.TODAY,
                ReminderStatus.TOMORROW,
                ReminderStatus.UPCOMING,
                ReminderStatus.LATER
            ),
            reminders.map { it.status }
        )
    }

    /** No reminders: nothing to summarize, so Start renders no bar. */
    @Test
    fun `summary is absent without reminders`() {
        assertNull(reminderSummary(emptyList()))
    }

    /**
     * Later due dates are reminders the full list shows, so the bar shows too. Before
     * Slice 12 this state rendered no bar at all while Foldery counted the entries.
     */
    @Test
    fun `summary counts later only reminders and names the earliest`() {
        val reminders = buildReminderUiModels(
            reminders = listOf(
                reminder("later-2", 5, "2026-07-20"),
                reminder("later-1", 4, "2026-06-15")
            ),
            documents = documents,
            today = today
        )

        val summary = reminderSummary(reminders)

        assertEquals(2, summary?.count)
        assertEquals("later-1", summary?.mostUrgent?.reminderId)
    }

    @Test
    fun `summary count is every reminder beyond three and the earliest overdue leads`() {
        val sevenDocuments = (1L..7L).map { id -> document(id = id, name = "Doc $id") }
        val reminders = buildReminderUiModels(
            reminders = listOf(
                reminder("upcoming-3", 7, "2026-06-14"),
                reminder("later", 6, "2026-06-30"),
                reminder("today", 3, "2026-06-07"),
                reminder("overdue-2", 2, "2026-06-05"),
                reminder("tomorrow", 4, "2026-06-08"),
                reminder("overdue-1", 1, "2026-06-01"),
                reminder("upcoming-1", 5, "2026-06-10")
            ),
            documents = sevenDocuments,
            today = today
        )

        val summary = reminderSummary(reminders)

        assertEquals(7, summary?.count)
        assertEquals("overdue-1", summary?.mostUrgent?.reminderId)
    }

    @Test
    fun `summary over mixed overdue and future reminders keeps the overdue first`() {
        val reminders = buildReminderUiModels(
            reminders = listOf(
                reminder("later", 5, "2026-06-20"),
                reminder("tomorrow", 3, "2026-06-08"),
                reminder("overdue", 1, "2026-06-06")
            ),
            documents = documents,
            today = today
        )

        val summary = reminderSummary(reminders)

        assertEquals(3, summary?.count)
        assertEquals("overdue", summary?.mostUrgent?.reminderId)
        assertEquals(ReminderStatus.OVERDUE, summary?.mostUrgent?.status)
    }

    /** The number on Start is the number of entries the full list it opens shows. */
    @Test
    fun `summary count equals the entries of the grouped full list`() {
        val reminders = buildReminderUiModels(
            reminders = listOf(
                reminder("overdue", 1, "2026-06-01"),
                reminder("today", 2, "2026-06-07"),
                reminder("upcoming", 4, "2026-06-12"),
                reminder("later", 5, "2026-06-20")
            ),
            documents = documents,
            today = today
        )

        assertEquals(
            groupedReminders(reminders).sumOf { it.reminders.size },
            reminderSummary(reminders)?.count
        )
    }

    @Test
    fun `home mapping can keep reminder when document is outside recent slice`() {
        val reminders = buildReminderUiModels(
            reminders = listOf(reminder("older-document", 12, "2026-06-07")),
            documents = documents,
            today = today,
            includeMissingDocuments = true
        )

        assertEquals(1, reminders.size)
        assertEquals("", reminders.single().documentName)
    }

    @Test
    fun `grouped reminders include overdue upcoming and later in plan order`() {
        val reminders = buildReminderUiModels(
            reminders = listOf(
                reminder("later", 5, "2026-06-20"),
                reminder("today", 2, "2026-06-07"),
                reminder("overdue", 1, "2026-06-01")
            ),
            documents = documents,
            today = today
        )

        val groups = groupedReminders(reminders)

        assertEquals(
            listOf(ReminderGroup.OVERDUE, ReminderGroup.UPCOMING, ReminderGroup.LATER),
            groups.map { it.group }
        )
        assertEquals(listOf("overdue"), groups[0].reminders.map { it.reminderId })
        assertEquals(listOf("today"), groups[1].reminders.map { it.reminderId })
        assertEquals(listOf("later"), groups[2].reminders.map { it.reminderId })
    }

    @Test
    fun `compact due date drops the current year and keeps a two digit year otherwise`() {
        val reminders = buildReminderUiModels(
            reminders = listOf(
                reminder("this-year", 1, "2026-08-30"),
                reminder("next-year", 2, "2027-08-30"),
                reminder("last-year", 3, "2025-01-05")
            ),
            documents = documents,
            today = today
        )

        assertEquals(
            listOf("30.08", "30.08.27", "05.01.25"),
            reminders.map { it.compactDueDate }
        )
    }

    private fun reminder(id: String, documentId: Long, dueDate: String) = DocumentReminder(
        reminderId = id,
        documentId = documentId,
        title = id,
        dueDate = dueDate,
        reminderOption = DocumentReminderOption.ONE_DAY,
        source = DocumentReminderSource.MANUAL,
        isPending = false,
        createdAt = 1L,
        updatedAt = 1L
    )

    private fun document(id: Long, name: String) = DocumentUiModel(
        id = id,
        fileName = "$name.pdf",
        displayName = name,
        formattedDate = "7 Jun 2026",
        pageCount = 1,
        thumbnailUri = null,
        fileUri = "/tmp/$name.pdf",
        formattedSize = "1 KB",
        ocrStatus = OcrStatus.DONE,
        extractedText = null
    )
}
