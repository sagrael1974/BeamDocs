package com.rafaelpaula.beamdocs.documents.ui.list.folders

import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi.WidthClass
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** S3-B3b: order of the hub grid (B1), its states (P1, P2, P4), the lookup (B13) and columns (B16). */
class FolderHubGridEntriesTest {

    private val pinnedZeta = folder(1L, "Zeta", pinned = true)
    private val pinnedAlpha = folder(2L, "Alpha", pinned = true)
    private val delta = folder(3L, "Delta")
    private val bravo = folder(4L, "Bravo")
    private val echo = folder(5L, "Echo")
    private val charlie = folder(6L, "Charlie")
    private val sixFolders = listOf(delta, pinnedZeta, bravo, echo, pinnedAlpha, charlie)

    @Test
    fun `B1 unfiled first then pinned A-Z then the rest A-Z then Nowy folder`() {
        val entries = entries(sorted(sixFolders), unfiled = 7)

        assertEquals(
            listOf("unfiled", "Alpha", "Zeta", "Bravo", "Charlie", "Delta", "Echo", "new"),
            entries.map(::label)
        )
    }

    @Test
    fun `B1 no unfiled document means no Bez folderu tile and no heading of any kind`() {
        val entries = entries(sorted(sixFolders), unfiled = 0)

        assertEquals(listOf("Alpha", "Zeta", "Bravo", "Charlie", "Delta", "Echo", "new"), entries.map(::label))
    }

    @Test
    fun `P4 a filter that hides every folder keeps Bez folderu and Nowy folder and shows no empty state`() {
        val entries = folderHubGridEntries(
            folders = emptyList(),
            unfiledDocumentCount = 2,
            activeFilterCount = 1,
            customFolderCount = 6,
            isLoading = false
        )

        assertEquals(listOf("status", "unfiled", "new"), entries.map(::label))
    }

    @Test
    fun `P1 the empty hub replaces Nowy folder and keeps Bez folderu above it`() {
        assertEquals(listOf("unfiled", "empty"), entries(emptyList(), unfiled = 3, custom = 0).map(::label))
        assertEquals(listOf("empty"), entries(emptyList(), unfiled = 0, custom = 0).map(::label))
    }

    @Test
    fun `P2 loading shows four skeleton tiles and nothing else`() {
        val entries = folderHubGridEntries(sorted(sixFolders), 7, 1, 6, isLoading = true)

        assertEquals(List(4) { "skeleton" }, entries.map(::label))
    }

    @Test
    fun `lines keep full-width entries alone and fill the rest by columns`() {
        val entries = folderHubGridEntries(sorted(listOf(delta, bravo, echo)), 2, 1, 3, isLoading = false)

        val lines = folderHubGridLines(entries, columns = 2)

        assertEquals(
            listOf(listOf("status"), listOf("unfiled", "Bravo"), listOf("Delta", "Echo"), listOf("new")),
            lines.map { line -> line.entries.map(::label) }
        )
        assertEquals(listOf(true, false, false, false), lines.map { it.isFullWidth })
    }

    @Test
    fun `B13 lookup with Bez folderu and the target in the second column`() {
        val entries = entries(sorted(listOf(delta, bravo, echo)), unfiled = 2)
        // Lines: [unfiled, Bravo] [Delta, Echo] [new]

        val target = folderHubGridTarget(entries, columns = 2, folderId = echo.folder!!.id)

        assertEquals(FolderHubGridTarget(itemKey = lineKey(delta, echo), itemIndex = 1, column = 1), target)
    }

    @Test
    fun `B13 lookup without Bez folderu`() {
        val entries = entries(sorted(listOf(delta, bravo, echo)), unfiled = 0)
        // Lines: [Bravo, Delta] [Echo, new]

        val target = folderHubGridTarget(entries, columns = 2, folderId = delta.folder!!.id)

        assertEquals(FolderHubGridTarget(itemKey = lineKey(bravo, delta), itemIndex = 0, column = 1), target)
    }

    @Test
    fun `B13 lookup counts the full-width status item`() {
        val entries = folderHubGridEntries(sorted(listOf(delta, bravo, echo)), 0, 1, 3, isLoading = false)
        // Lines: [status] [Bravo, Delta] [Echo, new]

        val target = folderHubGridTarget(entries, columns = 2, folderId = echo.folder!!.id)

        assertEquals(2, target?.itemIndex)
        assertEquals(0, target?.column)
        assertEquals("${folderHubTileKey(5L)}|folder_hub_new_folder", target?.itemKey)
    }

    @Test
    fun `B13 lookup with one column and a folder the grid does not show`() {
        val entries = entries(sorted(listOf(delta, bravo, echo)), unfiled = 2)

        assertEquals(3, folderHubGridTarget(entries, columns = 1, folderId = echo.folder!!.id)?.itemIndex)
        assertNull(folderHubGridTarget(entries, columns = 2, folderId = 99L))
    }

    @Test
    fun `B16 columns by width class and font scale`() {
        val widths = listOf(WidthClass.Compact, WidthClass.Medium, WidthClass.Medium, WidthClass.Expanded)
        assertEquals(listOf(2, 3, 3, 4), widths.map { folderHubGridColumns(it, 1.0f) })
        assertEquals(listOf(2, 3, 3, 4), widths.map { folderHubGridColumns(it, 1.3f) })
        assertEquals(listOf(1, 2, 2, 2), widths.map { folderHubGridColumns(it, 1.5f) })
        assertEquals(listOf(1, 2, 2, 2), widths.map { folderHubGridColumns(it, 2.0f) })
    }

    private fun sorted(items: List<FolderHubItemUiModel>) =
        sortFolderCards(items, FolderUiSort.NAME_ASC, Locale.ROOT)

    private fun entries(folders: List<FolderHubItemUiModel>, unfiled: Int, custom: Int = folders.size) =
        folderHubGridEntries(folders, unfiled, activeFilterCount = 0, customFolderCount = custom, isLoading = false)

    private fun lineKey(vararg items: FolderHubItemUiModel) =
        items.joinToString("|") { folderHubTileKey(it.folder!!.id) }

    private fun label(entry: FolderHubGridEntry): String = when (entry) {
        is FolderHubGridEntry.Status -> "status"
        is FolderHubGridEntry.Unfiled -> "unfiled"
        is FolderHubGridEntry.Folder -> entry.item.name
        FolderHubGridEntry.NewFolder -> "new"
        FolderHubGridEntry.Empty -> "empty"
        is FolderHubGridEntry.Skeleton -> "skeleton"
    }

    private fun folder(id: Long, name: String, pinned: Boolean = false) = FolderHubItemUiModel(
        kind = FolderHubItemKind.CUSTOM_FOLDER,
        folder = FolderItem(id = id, name = name, createdAt = id, isPinned = pinned),
        name = name,
        documentCount = 1,
        isPinned = pinned,
        hasReminder = false,
        createdAt = id,
        latestDocumentCreatedAt = id
    )
}
