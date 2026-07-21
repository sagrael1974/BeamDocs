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

    @Test
    fun `newest sort keeps pinned folders above regular folders`() {
        val regularNewest = folderItem(
            id = 1L,
            name = "Regular",
            latestDocumentCreatedAt = 400L,
            isPinned = false
        )
        val pinnedOlder = folderItem(
            id = 2L,
            name = "Pinned",
            latestDocumentCreatedAt = 50L,
            isPinned = true
        )

        val actual = sortFolderCards(
            customItems = listOf(regularNewest, pinnedOlder),
            sort = FolderUiSort.NEWEST
        )

        assertEquals(listOf(2L, 1L), actual.map { it.folder?.id })
    }

    @Test
    fun `name sort keeps pinned folders above regular folders`() {
        val regularAlphabeticalFirst = folderItem(
            id = 1L,
            name = "Archive",
            isPinned = false
        )
        val pinnedAlphabeticalLater = folderItem(
            id = 2L,
            name = "Work",
            isPinned = true
        )

        val actual = sortFolderCards(
            customItems = listOf(regularAlphabeticalFirst, pinnedAlphabeticalLater),
            sort = FolderUiSort.NAME_ASC
        )

        assertEquals(listOf(2L, 1L), actual.map { it.folder?.id })
    }

    @Test
    fun `document count sort keeps pinned folders above regular folders`() {
        val regularWithMoreDocuments = folderItem(
            id = 1L,
            name = "Regular",
            documentCount = 10,
            isPinned = false
        )
        val pinnedWithFewerDocuments = folderItem(
            id = 2L,
            name = "Pinned",
            documentCount = 1,
            isPinned = true
        )

        val actual = sortFolderCards(
            customItems = listOf(regularWithMoreDocuments, pinnedWithFewerDocuments),
            sort = FolderUiSort.DOCUMENT_COUNT_DESC
        )

        assertEquals(listOf(2L, 1L), actual.map { it.folder?.id })
    }

    @Test
    fun `show filter returns only pinned folders`() {
        val actual = applyFolderShowFilter(
            customItems = listOf(
                folderItem(id = 1L, name = "Archive", isPinned = false),
                folderItem(id = 2L, name = "Pinned", isPinned = true)
            ),
            filters = setOf(FolderHubShowFilter.PINNED_ONLY)
        )

        assertEquals(listOf(2L), actual.map { it.folder?.id })
    }

    @Test
    fun `show filter returns only folders with reminders`() {
        val actual = applyFolderShowFilter(
            customItems = listOf(
                folderItem(id = 1L, name = "Archive", hasReminder = false),
                folderItem(id = 2L, name = "Taxes", hasReminder = true)
            ),
            filters = setOf(FolderHubShowFilter.WITH_REMINDERS)
        )

        assertEquals(listOf(2L), actual.map { it.folder?.id })
    }

    @Test
    fun `show filter returns only empty folders`() {
        val actual = applyFolderShowFilter(
            customItems = listOf(
                folderItem(id = 1L, name = "Archive", documentCount = 2),
                folderItem(id = 2L, name = "Empty", documentCount = 0)
            ),
            filters = setOf(FolderHubShowFilter.EMPTY_FOLDERS)
        )

        assertEquals(listOf(2L), actual.map { it.folder?.id })
    }

    @Test
    fun `show filters can be combined`() {
        val actual = applyFolderShowFilter(
            customItems = listOf(
                folderItem(id = 1L, name = "Pinned not empty", documentCount = 2, isPinned = true),
                folderItem(id = 2L, name = "Empty not pinned", documentCount = 0, isPinned = false),
                folderItem(id = 3L, name = "Pinned empty", documentCount = 0, isPinned = true)
            ),
            filters = setOf(FolderHubShowFilter.PINNED_ONLY, FolderHubShowFilter.EMPTY_FOLDERS)
        )

        assertEquals(listOf(3L), actual.map { it.folder?.id })
    }

    @Test
    fun `selecting active show filter toggles it while preserving other filters`() {
        assertEquals(
            emptySet<FolderHubShowFilter>(),
            nextFolderShowFilters(
                current = setOf(FolderHubShowFilter.PINNED_ONLY),
                selected = FolderHubShowFilter.PINNED_ONLY
            )
        )
        assertEquals(
            setOf(FolderHubShowFilter.PINNED_ONLY, FolderHubShowFilter.WITH_REMINDERS),
            nextFolderShowFilters(
                current = setOf(FolderHubShowFilter.PINNED_ONLY),
                selected = FolderHubShowFilter.WITH_REMINDERS
            )
        )
    }

    @Test
    fun `search mode can use unfiltered folders while root keeps active show filter`() {
        val items = listOf(
            folderItem(id = 1L, name = "Archive", isPinned = false),
            folderItem(id = 2L, name = "Pinned", isPinned = true)
        )

        val rootItems = customFolderItemsForMode(
            customItems = items,
            showFilters = setOf(FolderHubShowFilter.PINNED_ONLY),
            isSearchActive = false
        )
        val searchItems = customFolderItemsForMode(
            customItems = items,
            showFilters = setOf(FolderHubShowFilter.PINNED_ONLY),
            isSearchActive = true
        )

        assertEquals(listOf(2L), rootItems.map { it.folder?.id })
        assertEquals(listOf(1L, 2L), searchItems.map { it.folder?.id })
    }

    private fun folderItem(
        id: Long,
        name: String,
        folderCreatedAt: Long = id,
        latestDocumentCreatedAt: Long? = null,
        documentCount: Int = if (latestDocumentCreatedAt == null) 0 else 1,
        isPinned: Boolean = false,
        hasReminder: Boolean = false
    ): FolderHubItemUiModel =
        FolderHubItemUiModel(
            kind = FolderHubItemKind.CUSTOM_FOLDER,
            folder = FolderItem(id = id, name = name, createdAt = folderCreatedAt),
            name = name,
            documentCount = documentCount,
            pendingSignatureCount = 0,
            isPinned = isPinned,
            hasReminder = hasReminder,
            createdAt = folderCreatedAt,
            latestDocumentCreatedAt = latestDocumentCreatedAt
        )
}
