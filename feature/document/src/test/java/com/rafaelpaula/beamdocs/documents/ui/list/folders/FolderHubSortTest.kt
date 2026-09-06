package com.rafaelpaula.beamdocs.documents.ui.list.folders

import com.rafaelpaula.beamdocs.core.navigation.DocumentListFilter
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.domain.model.FolderItem
import com.rafaelpaula.beamdocs.documents.ui.list.QuickFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
    fun `show filters survive a round trip through their saved keys`() {
        val filters = setOf(FolderHubShowFilter.EMPTY_FOLDERS, FolderHubShowFilter.PINNED_ONLY)

        val keys = folderShowFilterKeysOf(filters)

        // Declaration order, not insertion order, so the saved value stays stable.
        assertEquals(listOf("PINNED_ONLY", "EMPTY_FOLDERS"), keys)
        assertEquals(filters, folderShowFiltersFromKeys(keys))
    }

    @Test
    fun `unknown saved filter keys are dropped instead of crashing`() {
        assertEquals(
            setOf(FolderHubShowFilter.WITH_REMINDERS),
            folderShowFiltersFromKeys(listOf("WITH_REMINDERS", "REMOVED_IN_OLDER_BUILD"))
        )
        assertEquals(emptySet<FolderHubShowFilter>(), folderShowFiltersFromKeys(emptyList()))
    }

    @Test
    fun `resetting filters clears the status, the active dot and the folder filtering`() {
        val items = listOf(
            folderItem(id = 1L, name = "Archive", isPinned = false),
            folderItem(id = 2L, name = "Pinned", isPinned = true)
        )
        val active = folderShowFiltersFromKeys(
            folderShowFilterKeysOf(setOf(FolderHubShowFilter.PINNED_ONLY))
        )

        assertEquals(1, visibleActiveFolderFilterCount(active, isSearchActive = false))
        assertEquals(listOf(2L), applyFolderShowFilter(items, active).map { it.folder?.id })

        // Reset clears the saved keys; sort is a separate control and keeps its own state.
        val reset = folderShowFiltersFromKeys(emptyList())

        assertEquals(0, visibleActiveFolderFilterCount(reset, isSearchActive = false))
        assertEquals(listOf(1L, 2L), applyFolderShowFilter(items, reset).map { it.folder?.id })
        assertFalse(isFolderViewAdjusted(DefaultFolderUiSort, reset))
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

    @Test
    fun `group headings require both pinned and regular folders on unfiltered root`() {
        val pinned = folderItem(id = 1L, name = "Pinned", isPinned = true)
        val regular = folderItem(id = 2L, name = "Regular", isPinned = false)
        fun groups(items: List<FolderHubItemUiModel>, search: Boolean = false,
                   filters: Set<FolderHubShowFilter> = emptySet()): Boolean =
            shouldUsePinnedFolderSections(search, null, filters, items)

        assertFalse(groups(emptyList()))
        assertFalse(groups(listOf(pinned)))
        assertFalse(groups(listOf(regular)))
        assertTrue(groups(listOf(pinned, regular)))
        assertFalse(groups(listOf(pinned, regular), search = true))
        assertFalse(groups(listOf(pinned, regular), filters = setOf(FolderHubShowFilter.PINNED_ONLY)))
    }

    @Test
    fun `root folder sections split pinned folders from regular folders`() {
        val sections = splitPinnedFolderSections(
            listOf(
                folderItem(id = 1L, name = "Regular A", isPinned = false),
                folderItem(id = 2L, name = "Pinned A", isPinned = true),
                folderItem(id = 3L, name = "Regular B", isPinned = false),
                folderItem(id = 4L, name = "Pinned B", isPinned = true)
            )
        )

        assertEquals(listOf(2L, 4L), sections.pinnedItems.map { it.folder?.id })
        assertEquals(listOf(1L, 3L), sections.regularItems.map { it.folder?.id })
    }

    @Test
    fun `root folder sections preserve existing sorted order inside each group`() {
        val sorted = sortFolderCards(
            customItems = listOf(
                folderItem(id = 5L, name = "Zeta", isPinned = false),
                folderItem(id = 2L, name = "Beta", isPinned = true),
                folderItem(id = 1L, name = "Alpha", isPinned = true),
                folderItem(id = 4L, name = "Delta", isPinned = false),
                folderItem(id = 3L, name = "Charlie", isPinned = false)
            ),
            sort = FolderUiSort.NAME_ASC
        )

        val sections = splitPinnedFolderSections(sorted)

        assertEquals(listOf(1L, 2L), sections.pinnedItems.map { it.folder?.id })
        assertEquals(listOf(3L, 4L, 5L), sections.regularItems.map { it.folder?.id })
    }

    @Test
    fun `root folder list index accounts for pinned and other section headers`() {
        val items = listOf(
            folderItem(id = 1L, name = "Pinned A", isPinned = true),
            folderItem(id = 2L, name = "Pinned B", isPinned = true),
            folderItem(id = 3L, name = "Regular A", isPinned = false),
            folderItem(id = 4L, name = "Regular B", isPinned = false)
        )

        assertEquals(
            4,
            folderRootListIndexForFolder(
                folderId = 1L,
                visibleItems = items,
                hasShortcutRow = true,
                hasUtilityHeader = true,
                usePinnedSections = true
            )
        )
        assertEquals(
            7,
            folderRootListIndexForFolder(
                folderId = 3L,
                visibleItems = items,
                hasShortcutRow = true,
                hasUtilityHeader = true,
                usePinnedSections = true
            )
        )
    }

    @Test
    fun `root folder list index does not add any section header when only pinned folders exist`() {
        val items = listOf(
            folderItem(id = 1L, name = "Pinned A", isPinned = true),
            folderItem(id = 2L, name = "Pinned B", isPinned = true)
        )

        assertEquals(
            3,
            folderRootListIndexForFolder(
                folderId = 2L,
                visibleItems = items,
                hasShortcutRow = false,
                hasUtilityHeader = true,
                usePinnedSections = true
            )
        )
    }

    @Test
    fun `root folder list index drops one slot when the utility header is absent`() {
        val items = listOf(
            folderItem(id = 1L, name = "Archive"),
            folderItem(id = 2L, name = "Bills")
        )

        // shortcuts + selection bar + utility header, then the second folder row.
        assertEquals(
            4,
            folderRootListIndexForFolder(
                folderId = 2L,
                visibleItems = items,
                hasShortcutRow = true,
                hasUtilityHeader = true,
                usePinnedSections = false
            )
        )
        assertEquals(
            3,
            folderRootListIndexForFolder(
                folderId = 2L,
                visibleItems = items,
                hasShortcutRow = true,
                hasUtilityHeader = false,
                usePinnedSections = false
            )
        )
        assertEquals(
            2,
            folderRootListIndexForFolder(
                folderId = 2L,
                visibleItems = items,
                hasShortcutRow = false,
                hasUtilityHeader = false,
                usePinnedSections = false
            )
        )
    }

    @Test
    fun `folder shortcuts are hidden when there is nothing to route to`() {
        val shortcuts = folderHubShortcutItems(
            unfiledDocumentCount = 0,
            reminderCount = 0,
            isSearchActive = false
        )

        assertTrue(shortcuts.isEmpty())
    }

    @Test
    fun `folder shortcuts expose unfiled routing only when unfiled documents exist`() {
        val shortcuts = folderHubShortcutItems(
            unfiledDocumentCount = 2,
            reminderCount = 0,
            isSearchActive = false
        )

        assertEquals(listOf(FolderHubShortcutKind.UNFILED), shortcuts.map { it.kind })
        assertEquals(
            FolderHubShortcutTarget.DocumentList(DocumentListFilter.UNASSIGNED),
            shortcuts.single().target
        )
        assertEquals(2, shortcuts.single().count)
    }

    @Test
    fun `folder shortcuts expose reminders routing only when reminders exist`() {
        val shortcuts = folderHubShortcutItems(
            unfiledDocumentCount = 0,
            reminderCount = 1,
            isSearchActive = false
        )

        assertEquals(listOf(FolderHubShortcutKind.REMINDERS), shortcuts.map { it.kind })
        assertEquals(FolderHubShortcutTarget.Reminders, shortcuts.single().target)
        assertEquals(1, shortcuts.single().count)
    }

    @Test
    fun `folder shortcuts keep unfiled before reminders when both exist`() {
        val shortcuts = folderHubShortcutItems(
            unfiledDocumentCount = 3,
            reminderCount = 2,
            isSearchActive = false
        )

        assertEquals(
            listOf(FolderHubShortcutKind.UNFILED, FolderHubShortcutKind.REMINDERS),
            shortcuts.map { it.kind }
        )
        assertEquals(listOf(3, 2), shortcuts.map { it.count })
    }

    @Test
    fun `folder shortcut counts are visible and match accessibility counts`() {
        val unfiledPresentation = FolderHubShortcutItem(
            kind = FolderHubShortcutKind.UNFILED,
            target = FolderHubShortcutTarget.DocumentList(DocumentListFilter.UNASSIGNED),
            count = 24
        ).presentation()
        val remindersPresentation = FolderHubShortcutItem(
            kind = FolderHubShortcutKind.REMINDERS,
            target = FolderHubShortcutTarget.Reminders,
            count = 1
        ).presentation()

        assertEquals(24, unfiledPresentation.visibleCount)
        assertEquals(24, unfiledPresentation.semanticCount)
        assertEquals(1, remindersPresentation.visibleCount)
        assertEquals(1, remindersPresentation.semanticCount)
    }

    @Test
    fun `active filter status counts show filters only`() {
        assertEquals(
            2,
            activeFolderFilterCount(
                setOf(FolderHubShowFilter.PINNED_ONLY, FolderHubShowFilter.WITH_REMINDERS)
            )
        )
        assertEquals(0, activeFolderFilterCount(emptySet()))
    }

    @Test
    fun `active filter status is hidden while search ignores folder filters`() {
        val filters = setOf(FolderHubShowFilter.PINNED_ONLY, FolderHubShowFilter.EMPTY_FOLDERS)

        assertEquals(2, visibleActiveFolderFilterCount(filters, isSearchActive = false))
        assertEquals(0, visibleActiveFolderFilterCount(filters, isSearchActive = true))
    }

    @Test
    fun `folder shortcuts are hidden during search`() {
        val shortcuts = folderHubShortcutItems(
            unfiledDocumentCount = 2,
            reminderCount = 1,
            isSearchActive = true
        )

        assertTrue(shortcuts.isEmpty())
    }

    @Test
    fun `library title stays your folders for root organizer`() {
        assertEquals(
            R.string.folders_your_folders_section,
            folderLibraryTitleRes(isSearchActive = false, activeQuickFilter = null)
        )
        assertEquals(
            R.string.folders_search_results_title,
            folderLibraryTitleRes(isSearchActive = true, activeQuickFilter = null)
        )
        assertEquals(
            R.string.unfiled_documents,
            folderLibraryTitleRes(isSearchActive = false, activeQuickFilter = QuickFilter.Unfiled)
        )
        assertEquals(
            R.string.quick_filter_recent,
            folderLibraryTitleRes(isSearchActive = false, activeQuickFilter = QuickFilter.Recent)
        )
    }

    @Test
    fun `folder root utility header is hidden for first empty folder state`() {
        val shouldShow = shouldShowFolderRootUtilityHeader(
            isSearchActive = false,
            activeQuickFilter = null,
            showFilters = emptySet(),
            customFolderCount = 0,
            query = ""
        )

        assertFalse(shouldShow)
    }

    @Test
    fun `folder root utility header remains visible outside first empty folder state`() {
        assertTrue(
            shouldShowFolderRootUtilityHeader(
                isSearchActive = false,
                activeQuickFilter = null,
                showFilters = emptySet(),
                customFolderCount = 1,
                query = ""
            )
        )
        assertTrue(
            shouldShowFolderRootUtilityHeader(
                isSearchActive = true,
                activeQuickFilter = null,
                showFilters = emptySet(),
                customFolderCount = 0,
                query = ""
            )
        )
        assertTrue(
            shouldShowFolderRootUtilityHeader(
                isSearchActive = false,
                activeQuickFilter = null,
                showFilters = setOf(FolderHubShowFilter.EMPTY_FOLDERS),
                customFolderCount = 0,
                query = ""
            )
        )
        assertTrue(
            shouldShowFolderRootUtilityHeader(
                isSearchActive = false,
                activeQuickFilter = QuickFilter.Unfiled,
                showFilters = emptySet(),
                customFolderCount = 0,
                query = ""
            )
        )
    }

    @Test
    fun `top pill filter action is hidden in the empty root and during search`() {
        // Empty root: nothing to filter yet.
        assertFalse(
            shouldShowFolderFilterAction(
                isSearchActive = false,
                searchExpanded = false,
                activeQuickFilter = null,
                showFilters = emptySet(),
                customFolderCount = 0,
                query = ""
            )
        )
        // Inline search open but still empty, and inline search with a query.
        assertFalse(
            shouldShowFolderFilterAction(
                isSearchActive = false,
                searchExpanded = true,
                activeQuickFilter = null,
                showFilters = emptySet(),
                customFolderCount = 3,
                query = ""
            )
        )
        assertFalse(
            shouldShowFolderFilterAction(
                isSearchActive = true,
                searchExpanded = false,
                activeQuickFilter = null,
                showFilters = emptySet(),
                customFolderCount = 3,
                query = "faktura"
            )
        )
    }

    @Test
    fun `top pill filter action is visible once folders or filters exist`() {
        assertTrue(
            shouldShowFolderFilterAction(
                isSearchActive = false,
                searchExpanded = false,
                activeQuickFilter = null,
                showFilters = emptySet(),
                customFolderCount = 1,
                query = ""
            )
        )
        // An active filter can hide every folder; the action must survive so it can be undone.
        assertTrue(
            shouldShowFolderFilterAction(
                isSearchActive = false,
                searchExpanded = false,
                activeQuickFilter = null,
                showFilters = setOf(FolderHubShowFilter.EMPTY_FOLDERS),
                customFolderCount = 0,
                query = ""
            )
        )
        assertTrue(
            shouldShowFolderFilterAction(
                isSearchActive = false,
                searchExpanded = false,
                activeQuickFilter = QuickFilter.Unfiled,
                showFilters = emptySet(),
                customFolderCount = 0,
                query = ""
            )
        )
    }

    @Test
    fun `filter active dot follows non-default sort or any show filter`() {
        assertFalse(isFolderViewAdjusted(DefaultFolderUiSort, emptySet()))
        assertTrue(isFolderViewAdjusted(FolderUiSort.NAME_ASC, emptySet()))
        assertTrue(isFolderViewAdjusted(DefaultFolderUiSort, setOf(FolderHubShowFilter.PINNED_ONLY)))
    }

    @Test
    fun `folders root without custom folders flag is only true for root empty state`() {
        assertTrue(
            isFoldersRootWithoutCustomFoldersVisible(
                isLoading = false,
                isSearchActive = false,
                activeQuickFilter = null,
                showFilters = emptySet(),
                customFolderCount = 0
            )
        )
        assertFalse(
            isFoldersRootWithoutCustomFoldersVisible(
                isLoading = true,
                isSearchActive = false,
                activeQuickFilter = null,
                showFilters = emptySet(),
                customFolderCount = 0
            )
        )
        assertFalse(
            isFoldersRootWithoutCustomFoldersVisible(
                isLoading = false,
                isSearchActive = true,
                activeQuickFilter = null,
                showFilters = emptySet(),
                customFolderCount = 0
            )
        )
        assertFalse(
            isFoldersRootWithoutCustomFoldersVisible(
                isLoading = false,
                isSearchActive = false,
                activeQuickFilter = QuickFilter.Unfiled,
                showFilters = emptySet(),
                customFolderCount = 0
            )
        )
        assertFalse(
            isFoldersRootWithoutCustomFoldersVisible(
                isLoading = false,
                isSearchActive = false,
                activeQuickFilter = null,
                showFilters = setOf(FolderHubShowFilter.EMPTY_FOLDERS),
                customFolderCount = 0
            )
        )
        assertFalse(
            isFoldersRootWithoutCustomFoldersVisible(
                isLoading = false,
                isSearchActive = false,
                activeQuickFilter = null,
                showFilters = emptySet(),
                customFolderCount = 1
            )
        )
    }

    @Test
    fun `folder name empty error waits for submit or blur intent`() {
        assertNull(
            folderNameValidationIssue(
                folderName = "",
                revealEmptyError = false
            )
        )
        assertEquals(
            FolderNameValidationIssue.EMPTY,
            folderNameValidationIssue(
                folderName = "",
                revealEmptyError = true
            )
        )
    }

    @Test
    fun `folder name validation allows trimmed names and blocks too long names`() {
        assertNull(
            folderNameValidationIssue(
                folderName = "  Rechnungen  ",
                revealEmptyError = true
            )
        )
        assertTrue(canSubmitFolderName("  Rechnungen  "))
        assertFalse(canSubmitFolderName("   "))

        val tooLongName = "A".repeat(33)

        assertEquals(
            FolderNameValidationIssue.TOO_LONG,
            folderNameValidationIssue(
                folderName = tooLongName,
                revealEmptyError = false
            )
        )
        assertFalse(canSubmitFolderName(tooLongName))
    }

    @Test
    fun `root folder metadata is count or empty only`() {
        assertEquals(FolderRootMetaKind.DOCUMENT_COUNT, folderRootMetaKind(documentCount = 2))
        assertEquals(FolderRootMetaKind.EMPTY, folderRootMetaKind(documentCount = 0))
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
            isPinned = isPinned,
            hasReminder = hasReminder,
            createdAt = folderCreatedAt,
            latestDocumentCreatedAt = latestDocumentCreatedAt
        )
}
