package com.rafaelpaula.beamdocs.documents.ui.reminders

import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminder
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderOption
import com.rafaelpaula.beamdocs.documents.domain.model.DocumentReminderSource
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import java.time.LocalDate
import org.junit.Assert.assertEquals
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

    @Test
    fun `home reminders show max three overdue and upcoming sorted by due date`() {
        val reminders = buildReminderUiModels(
            reminders = listOf(
                reminder("later", 5, "2026-06-20"),
                reminder("upcoming-2", 4, "2026-06-10"),
                reminder("overdue-2", 3, "2026-06-05"),
                reminder("today", 2, "2026-06-07"),
                reminder("overdue-1", 1, "2026-06-01")
            ),
            documents = documents,
            today = today
        )

        val home = upcomingHomeReminders(reminders)

        assertEquals(
            listOf("overdue-1", "overdue-2", "today"),
            home.map { it.reminderId }
        )
    }

    @Test
    fun `home active reminder count ignores later reminders`() {
        val reminders = buildReminderUiModels(
            reminders = listOf(
                reminder("overdue", 1, "2026-06-06"),
                reminder("today", 2, "2026-06-07"),
                reminder("later", 5, "2026-06-15")
            ),
            documents = documents,
            today = today
        )

        assertEquals(2, activeHomeReminderCount(reminders))
    }

    /**
     * The home summary bar reads its count here and its date from
     * [upcomingHomeReminders]. Both had to come from different helpers: the preview
     * list is capped, so a count taken off it would silently stop at three.
     */
    @Test
    fun `home active reminder count is not capped by the home preview limit`() {
        val sevenDocuments = (1L..7L).map { id -> document(id = id, name = "Doc $id") }
        val reminders = buildReminderUiModels(
            reminders = listOf(
                reminder("overdue-1", 1, "2026-06-01"),
                reminder("overdue-2", 2, "2026-06-05"),
                reminder("today", 3, "2026-06-07"),
                reminder("tomorrow", 4, "2026-06-08"),
                reminder("upcoming-1", 5, "2026-06-10"),
                reminder("upcoming-2", 6, "2026-06-12"),
                reminder("upcoming-3", 7, "2026-06-14")
            ),
            documents = sevenDocuments,
            today = today
        )

        assertEquals(3, upcomingHomeReminders(reminders).size)
        assertEquals(7, activeHomeReminderCount(reminders))
        assertEquals("overdue-1", upcomingHomeReminders(reminders).first().reminderId)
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
