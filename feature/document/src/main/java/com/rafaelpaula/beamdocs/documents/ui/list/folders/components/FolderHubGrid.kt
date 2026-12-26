package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubGridEntry
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubGridLine
import com.rafaelpaula.beamdocs.folders.domain.model.FolderItem

/** What the hub grid reports back; every callback is an existing hub action. */
@Stable
internal data class FolderHubGridActions(
    val onFolderClick: (FolderItem) -> Unit,
    val onFolderOptionsClick: (FolderItem) -> Unit,
    val onUnfiledClick: () -> Unit,
    val onCreateFolderClick: () -> Unit,
    val onResetFilters: () -> Unit
)

/**
 * The hub grid (S3-B3b): one lazy item per line of [lines], so the scroll to a created folder
 * and the tab reselect address the same items the hub draws. Tiles of one line share one height;
 * a line with fewer tiles than [columns] keeps the column width. [centerEmpty] centres the empty
 * hub in the viewport when nothing stands above it.
 */
internal fun LazyListScope.folderHubGrid(
    lines: List<FolderHubGridLine>,
    columns: Int,
    highlightedFolderId: Long?,
    centerEmpty: Boolean,
    actions: FolderHubGridActions
) {
    items(items = lines, key = { it.key }) { line ->
        val entry = if (line.isFullWidth) line.entries.single() else null
        when (entry) {
            is FolderHubGridEntry.Status -> FolderHubStatusLine(entry.activeFilterCount, actions.onResetFilters)
            FolderHubGridEntry.Empty -> FolderHubEmptyItem(centerEmpty, actions.onCreateFolderClick)
            else -> FolderHubTileLine(line, columns, highlightedFolderId, actions)
        }
    }
}

@Composable
private fun FolderHubTileLine(
    line: FolderHubGridLine,
    columns: Int,
    highlightedFolderId: Long?,
    actions: FolderHubGridActions
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(bottom = BeamUi.space10)
            .testTag(FolderHubTestTags.Line),
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space10)
    ) {
        val cell = Modifier.weight(1f).fillMaxHeight()
        line.entries.forEach { entry ->
            when (entry) {
                is FolderHubGridEntry.Folder -> {
                    val folder = requireNotNull(entry.item.folder)
                    FolderHubFolderTile(
                        item = entry.item,
                        highlighted = folder.id == highlightedFolderId,
                        onClick = { actions.onFolderClick(folder) },
                        onOptionsClick = { actions.onFolderOptionsClick(folder) },
                        modifier = cell
                    )
                }
                is FolderHubGridEntry.Unfiled ->
                    FolderHubUnfiledTile(entry.documentCount, actions.onUnfiledClick, cell)
                FolderHubGridEntry.NewFolder -> FolderHubNewFolderTile(actions.onCreateFolderClick, cell)
                is FolderHubGridEntry.Skeleton -> FolderHubSkeletonTile(cell)
                is FolderHubGridEntry.Status, FolderHubGridEntry.Empty -> Unit
            }
        }
        repeat(columns - line.entries.size) { Spacer(Modifier.weight(1f)) }
    }
}

/**
 * P2: a loading tile, one static block in the tile's shape and minimum height, no shimmer, no
 * text, no semantics. Filled with the `surface-low` role (Rafael 2026-12-10, B12 variant b): the
 * shared list skeleton composites to 1.04:1 on the dark page, under the 1.07:1 floor; Start keeps
 * the shared block.
 */
@Composable
private fun FolderHubSkeletonTile(modifier: Modifier) {
    Box(
        modifier = modifier
            .heightIn(min = FolderTileMinHeight)
            .clip(FolderTileShape)
            .background(BeamColors.current.surfaceLow)
            .testTag(FolderHubTestTags.Skeleton)
    )
}

/** P4: the active show-filter count, one full-width line above the grid; a tap resets. */
@Composable
private fun FolderHubStatusLine(activeFilterCount: Int, onResetFilters: () -> Unit) {
    Box(modifier = Modifier.fillMaxWidth().padding(bottom = BeamUi.space4)) {
        TextButton(
            onClick = onResetFilters,
            modifier = Modifier
                .heightIn(min = BeamUi.minTouchTarget)
                .testTag(FolderHubTestTags.Status)
        ) {
            Text(
                text = pluralStringResource(
                    R.plurals.folders_active_filters_status,
                    activeFilterCount,
                    activeFilterCount
                ),
                style = BeamType.caption,
                color = BeamColors.current.textSub
            )
        }
    }
}

/**
 * P1: the empty hub; centred in the viewport when no `Bez folderu` tile stands above it. The spacer
 * makes the viewport a minimum: at large text the block grows past it and the hub scrolls.
 */
@Composable
private fun LazyItemScope.FolderHubEmptyItem(center: Boolean, onCreateFolderClick: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxWidth().testTag(FolderHubTestTags.Empty),
        contentAlignment = Alignment.Center
    ) {
        if (center) Spacer(Modifier.fillParentMaxHeight())
        FolderHubNoCustomFoldersEmpty(onCreateFolderClick = onCreateFolderClick)
    }
}
