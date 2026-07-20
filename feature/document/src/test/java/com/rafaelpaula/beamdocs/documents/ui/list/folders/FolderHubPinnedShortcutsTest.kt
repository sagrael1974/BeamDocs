package com.rafaelpaula.beamdocs.documents.ui.list.folders

import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import org.junit.Assert.assertEquals
import org.junit.Test

class FolderHubPinnedShortcutsTest {
    @Test
    fun `visible pinned shortcuts cap existing pinned folders at four with stable oldest order`() {
        val items = buildFolderItems(
            FolderItem(id = 6, name = "Later", createdAt = 30, isPinned = true),
            FolderItem(id = 5, name = "Bravo", createdAt = 20, isPinned = true),
            FolderItem(id = 4, name = "Alpha", createdAt = 20, isPinned = true),
            FolderItem(id = 3, name = "Zeta", createdAt = 10, isPinned = true),
            FolderItem(id = 2, name = "Beta", createdAt = 10, isPinned = true),
            FolderItem(id = 1, name = "Unpinned", createdAt = 1, isPinned = false)
        )

        val actual = visiblePinnedFolderShortcuts(items)

        assertEquals(MaxPinnedFolderShortcuts, actual.size)
        assertEquals(listOf(2L, 3L, 4L, 5L), actual.map { it.folder?.id })
    }

    @Test
    fun `visible pinned shortcuts return every pinned folder when count is under limit`() {
        val items = buildFolderItems(
            FolderItem(id = 4, name = "Later", createdAt = 30, isPinned = false),
            FolderItem(id = 2, name = "Pinned B", createdAt = 20, isPinned = true),
            FolderItem(id = 1, name = "Pinned A", createdAt = 10, isPinned = true)
        )

        val actual = visiblePinnedFolderShortcuts(items)

        assertEquals(listOf(1L, 2L), actual.map { it.folder?.id })
    }

    private fun buildFolderItems(vararg folders: FolderItem): List<FolderHubItemUiModel> =
        folders.map { folder ->
            FolderHubItemUiModel(
                kind = FolderHubItemKind.CUSTOM_FOLDER,
                folder = folder,
                name = folder.name,
                documentCount = 0,
                pendingSignatureCount = 0,
                isPinned = folder.isPinned,
                hasReminder = false,
                createdAt = folder.createdAt,
                latestDocumentCreatedAt = null
            )
        }
}
