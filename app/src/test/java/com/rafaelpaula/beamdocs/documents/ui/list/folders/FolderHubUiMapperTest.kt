package com.rafaelpaula.beamdocs.documents.ui.list.folders

import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.DocumentReminderUiModel
import com.rafaelpaula.beamdocs.documents.ui.reminders.ReminderStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderHubUiMapperTest {
    @Test
    fun `maps unfiled as first system item and preserves custom folder models`() {
        val folders = listOf(
            FolderItem(id = 20, name = "Later", createdAt = 20, isPinned = false),
            FolderItem(id = 10, name = "Pinned B", createdAt = 10, isPinned = true),
            FolderItem(id = 11, name = "Pinned A", createdAt = 10, isPinned = true),
            FolderItem(id = 21, name = "Earlier", createdAt = 5, isPinned = false)
        )

        val actual = FolderHubUiMapper.map(
            documents = listOf(
                buildDocument(id = 1, folderId = null),
                buildDocument(id = 2, folderId = 10),
                buildDocument(id = 3, folderId = 20)
            ),
            folders = folders,
            reminders = emptyList(),
            unfiledName = "Unfiled"
        )

        assertEquals(
            listOf(
                FolderHubItemKind.SYSTEM_UNFILED,
                FolderHubItemKind.CUSTOM_FOLDER,
                FolderHubItemKind.CUSTOM_FOLDER,
                FolderHubItemKind.CUSTOM_FOLDER,
                FolderHubItemKind.CUSTOM_FOLDER
            ),
            actual.items.map { it.kind }
        )
        assertNull(actual.items.first().folder)
        assertFalse(actual.items.first().isPinned)
        assertEquals(listOf("Unfiled", "Later", "Pinned B", "Pinned A", "Earlier"), actual.items.map { it.name })
    }

    @Test
    fun `sortFolderCards keeps pinned folders first and sorts newest with deterministic ties`() {
        val items = buildFolderItems(
            FolderItem(id = 5, name = "Beta", createdAt = 10, isPinned = false),
            FolderItem(id = 3, name = "alpha", createdAt = 20, isPinned = false),
            FolderItem(id = 2, name = "Alpha", createdAt = 20, isPinned = false),
            FolderItem(id = 1, name = "Pinned", createdAt = 1, isPinned = true)
        )

        val actual = sortFolderCards(items, FolderUiSort.NEWEST)

        assertEquals(listOf(1L, 2L, 3L, 5L), actual.map { it.folder?.id })
    }

    @Test
    fun `sortFolderCards sorts oldest inside pinned groups`() {
        val items = buildFolderItems(
            FolderItem(id = 1, name = "Pinned newer", createdAt = 30, isPinned = true),
            FolderItem(id = 2, name = "Pinned older", createdAt = 10, isPinned = true),
            FolderItem(id = 3, name = "Later", createdAt = 40, isPinned = false),
            FolderItem(id = 4, name = "Earlier", createdAt = 20, isPinned = false)
        )

        val actual = sortFolderCards(items, FolderUiSort.OLDEST)

        assertEquals(listOf(2L, 1L, 4L, 3L), actual.map { it.folder?.id })
    }

    @Test
    fun `sortFolderCards sorts name ascending case-insensitively with deterministic ties`() {
        val items = buildFolderItems(
            FolderItem(id = 4, name = "zeta", createdAt = 40, isPinned = false),
            FolderItem(id = 3, name = "alpha", createdAt = 10, isPinned = false),
            FolderItem(id = 2, name = "Alpha", createdAt = 20, isPinned = false),
            FolderItem(id = 1, name = "Pinned", createdAt = 1, isPinned = true)
        )

        val actual = sortFolderCards(items, FolderUiSort.NAME_ASC)

        assertEquals(listOf(1L, 2L, 3L, 4L), actual.map { it.folder?.id })
    }

    @Test
    fun `counts existing folder hub signals without inventing folder statuses`() {
        val actual = FolderHubUiMapper.map(
            documents = listOf(
                buildDocument(id = 1, folderId = null, requiresSignature = true),
                buildDocument(id = 2, folderId = 4, requiresSignature = true, isSignedCopy = true),
                buildDocument(id = 3, folderId = 4, requiresSignature = true)
            ),
            folders = listOf(FolderItem(id = 4, name = "Contracts", createdAt = 1, isPinned = true)),
            reminders = listOf(
                buildReminder(documentId = 1, status = ReminderStatus.TODAY),
                buildReminder(documentId = 3, status = ReminderStatus.TOMORROW),
                buildReminder(documentId = 3, status = ReminderStatus.UPCOMING),
                buildReminder(documentId = 3, status = ReminderStatus.LATER)
            ),
            unfiledName = "Unfiled"
        )

        assertEquals(3, actual.summary.totalDocuments)
        assertEquals(1, actual.summary.unfiledDocuments)
        assertEquals(2, actual.summary.pendingSignatureDocuments)
        assertEquals(1, actual.summary.dueTodayReminders)
        assertEquals(2, actual.summary.upcomingReminders)
        assertEquals(1, actual.summary.customFolderCount)

        val customFolder = actual.items.first { it.kind == FolderHubItemKind.CUSTOM_FOLDER }
        assertTrue(customFolder.isPinned)
        assertEquals(2, customFolder.documentCount)
        assertEquals(1, customFolder.pendingSignatureCount)
    }

    private fun buildDocument(
        id: Long,
        folderId: Long?,
        requiresSignature: Boolean = false,
        isSignedCopy: Boolean = false
    ): DocumentUiModel =
        DocumentUiModel(
            id = id,
            fileName = "Document $id.pdf",
            displayName = "Document $id",
            createdAtMillis = 1_746_900_000_000L,
            formattedDate = "today",
            pageCount = 1,
            thumbnailUri = null,
            fileUri = "/tmp/document_$id.pdf",
            formattedSize = "1 KB",
            ocrStatus = OcrStatus.DONE,
            extractedText = null,
            folderId = folderId,
            requiresSignature = requiresSignature,
            isSignedCopy = isSignedCopy
        )

    private fun buildReminder(
        documentId: Long,
        status: ReminderStatus
    ): DocumentReminderUiModel =
        DocumentReminderUiModel(
            reminderId = "reminder-$documentId-$status",
            documentId = documentId,
            title = "Reminder",
            documentName = "Document $documentId",
            dueDateIso = "2026-06-09",
            formattedDueDate = "Jun 9, 2026",
            status = status
        )

    private fun buildFolderItems(vararg folders: FolderItem): List<FolderHubItemUiModel> =
        folders.map { folder ->
            FolderHubItemUiModel(
                kind = FolderHubItemKind.CUSTOM_FOLDER,
                folder = folder,
                name = folder.name,
                documentCount = 0,
                pendingSignatureCount = 0,
                isPinned = folder.isPinned,
                createdAt = folder.createdAt
            )
        }
}
