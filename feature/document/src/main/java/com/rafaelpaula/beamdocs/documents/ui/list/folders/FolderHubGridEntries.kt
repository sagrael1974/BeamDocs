package com.rafaelpaula.beamdocs.documents.ui.list.folders

import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * One entry of the `Foldery` hub grid (S3-B3b, decision D2). The grid renders these entries and
 * nothing else, and the scroll to a folder created from Search looks its tile up in the same list
 * ([folderHubGridTarget]), so the order is written down once.
 */
internal sealed interface FolderHubGridEntry {
    val key: String

    /** Whether the entry takes a whole line instead of one cell. */
    val fullWidth: Boolean get() = false

    /** The active show-filter line (P4); a tap resets the filters. */
    data class Status(val activeFilterCount: Int) : FolderHubGridEntry {
        override val key: String get() = "folder_hub_status"
        override val fullWidth: Boolean get() = true
    }

    /** The neutral `Bez folderu` tile; it exists only while unfiled documents exist. */
    data class Unfiled(val documentCount: Int) : FolderHubGridEntry {
        override val key: String get() = "folder_hub_unfiled"
    }

    data class Folder(val item: FolderHubItemUiModel) : FolderHubGridEntry {
        val folderId: Long get() = requireNotNull(item.folder).id
        override val key: String get() = folderHubTileKey(folderId)
    }

    /** The dashed `Nowy folder` tile, always last. */
    data object NewFolder : FolderHubGridEntry {
        override val key: String get() = "folder_hub_new_folder"
    }

    /** The empty hub (P1): no custom folder and no show filter; it replaces `Nowy folder`. */
    data object Empty : FolderHubGridEntry {
        override val key: String get() = "folder_hub_empty"
        override val fullWidth: Boolean get() = true
    }

    /** One of the loading tiles (P2). */
    data class Skeleton(val index: Int) : FolderHubGridEntry {
        override val key: String get() = "folder_hub_skeleton_$index"
    }
}

internal fun folderHubTileKey(folderId: Long): String = "folder_hub_folder_$folderId"

/**
 * The hub's entries, top to bottom: the status line while a show filter is active, `Bez folderu`
 * (hidden at zero), the folders as [folders] orders them (pinned first, then the chosen sort:
 * [sortFolderCards]), then `Nowy folder`. With no custom folder and no filter the empty state takes
 * the place of `Nowy folder`, so the hub has one create action. A filter that hides every folder
 * keeps `Bez folderu` and `Nowy folder` and shows no empty state (P4). While loading: four skeleton
 * tiles and nothing else.
 */
internal fun folderHubGridEntries(
    folders: List<FolderHubItemUiModel>,
    unfiledDocumentCount: Int,
    activeFilterCount: Int,
    customFolderCount: Int,
    isLoading: Boolean
): List<FolderHubGridEntry> {
    if (isLoading) return List(FolderHubSkeletonTileCount) { FolderHubGridEntry.Skeleton(it) }
    return buildList {
        if (activeFilterCount > 0) add(FolderHubGridEntry.Status(activeFilterCount))
        if (unfiledDocumentCount > 0) add(FolderHubGridEntry.Unfiled(unfiledDocumentCount))
        folders
            .filter { it.kind == FolderHubItemKind.CUSTOM_FOLDER && it.folder != null }
            .forEach { add(FolderHubGridEntry.Folder(it)) }
        if (customFolderCount == 0 && activeFilterCount == 0) {
            add(FolderHubGridEntry.Empty)
        } else {
            add(FolderHubGridEntry.NewFolder)
        }
    }
}

/** One lazy item of the hub: a full-width entry, or one line of up to `columns` tiles. */
internal data class FolderHubGridLine(val entries: List<FolderHubGridEntry>) {
    val key: String get() = entries.joinToString(separator = "|") { it.key }
    val isFullWidth: Boolean get() = entries.singleOrNull()?.fullWidth == true
}

/** Breaks [entries] into lines: a full-width entry stands alone, tiles fill lines of [columns]. */
internal fun folderHubGridLines(
    entries: List<FolderHubGridEntry>,
    columns: Int
): List<FolderHubGridLine> {
    val safeColumns = columns.coerceAtLeast(1)
    val lines = mutableListOf<FolderHubGridLine>()
    val pending = mutableListOf<FolderHubGridEntry>()
    fun flush() {
        if (pending.isNotEmpty()) {
            pending.chunked(safeColumns).forEach { lines += FolderHubGridLine(it) }
            pending.clear()
        }
    }
    entries.forEach { entry ->
        if (entry.fullWidth) {
            flush()
            lines += FolderHubGridLine(listOf(entry))
        } else {
            pending += entry
        }
    }
    flush()
    return lines
}

/** Where a folder's tile is in the hub: the lazy item (line) that holds it, and its column. */
internal data class FolderHubGridTarget(
    val itemKey: String,
    val itemIndex: Int,
    val column: Int
)

/** The line that holds [folderId]'s tile, or null when the grid does not show that folder. */
internal fun folderHubGridTarget(
    entries: List<FolderHubGridEntry>,
    columns: Int,
    folderId: Long
): FolderHubGridTarget? {
    folderHubGridLines(entries, columns).forEachIndexed { index, line ->
        val column = line.entries.indexOfFirst { it is FolderHubGridEntry.Folder && it.folderId == folderId }
        if (column >= 0) return FolderHubGridTarget(itemKey = line.key, itemIndex = index, column = column)
    }
    return null
}

/**
 * Columns of the hub grid (P5, B16): 2 below 600 dp, 3 from 600 dp, 4 from 840 dp; from font
 * scale 1.5 on: 1, 2, 2.
 */
internal fun folderHubGridColumns(widthClass: BeamUi.WidthClass, fontScale: Float): Int {
    val large = fontScale >= FolderHubSingleColumnFontScale
    return when (widthClass) {
        BeamUi.WidthClass.Compact -> if (large) 1 else 2
        BeamUi.WidthClass.Medium -> if (large) 2 else 3
        BeamUi.WidthClass.Expanded -> if (large) 2 else 4
    }
}

internal const val FolderHubSkeletonTileCount = 4
private const val FolderHubSingleColumnFontScale = 1.5f
