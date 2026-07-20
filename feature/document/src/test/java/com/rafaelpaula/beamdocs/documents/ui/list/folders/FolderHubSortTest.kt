package com.rafaelpaula.beamdocs.documents.ui.list.folders

import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import org.junit.Assert.assertEquals
import org.junit.Test

class FolderHubSortTest {
    @Test
    fun `newest sort uses latest document date instead of folder creation date`() {
        val olderFolderWithNewestDocument = folderItem(
            id = 1L,
            name = "Archive",
            folderCreatedAt = 10L,
            latestDocumentCreatedAt = 300L
        )
        val newerFolderWithOlderDocument = folderItem(
            id = 2L,
            name = "Bills",
            folderCreatedAt = 200L,
            latestDocumentCreatedAt = 100L
        )

        val actual = sortFolderCards(
            customItems = listOf(newerFolderWithOlderDocument, olderFolderWithNewestDocument),
            sort = FolderUiSort.NEWEST
        )

        assertEquals(listOf(1L, 2L), actual.map { it.folder?.id })
    }

    @Test
    fun `newest sort puts folders without documents after folders with documents`() {
        val folderWithoutDocuments = folderItem(
            id = 1L,
            name = "Archive",
            folderCreatedAt = 300L,
            latestDocumentCreatedAt = null
        )
        val folderWithDocument = folderItem(
            id = 2L,
            name = "Bills",
            folderCreatedAt = 100L,
            latestDocumentCreatedAt = 50L
        )

        val actual = sortFolderCards(
            customItems = listOf(folderWithoutDocuments, folderWithDocument),
            sort = FolderUiSort.NEWEST
        )

        assertEquals(listOf(2L, 1L), actual.map { it.folder?.id })
    }

    private fun folderItem(
        id: Long,
        name: String,
        folderCreatedAt: Long,
        latestDocumentCreatedAt: Long?
    ): FolderHubItemUiModel =
        FolderHubItemUiModel(
            kind = FolderHubItemKind.CUSTOM_FOLDER,
            folder = FolderItem(id = id, name = name, createdAt = folderCreatedAt),
            name = name,
            documentCount = if (latestDocumentCreatedAt == null) 0 else 1,
            pendingSignatureCount = 0,
            isPinned = false,
            createdAt = folderCreatedAt,
            latestDocumentCreatedAt = latestDocumentCreatedAt
        )
}
