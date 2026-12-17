package com.rafaelpaula.beamdocs.documents.ui.list.folders.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamFolderSquircle
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamFolderTone
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.folders.FolderHubItemUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.folders.folderVisualsOf

/**
 * A folder's tile on the `Foldery` hub (S3-B3b, sheet R8 b). Tap opens the folder; the options
 * button (three dots) and the tile's accessibility action of the same label are the hub's only
 * ways to the folder options (D5). There is no long click and no swipe.
 */
@Composable
internal fun FolderHubFolderTile(
    item: FolderHubItemUiModel,
    highlighted: Boolean,
    onClick: () -> Unit,
    onOptionsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val folderId = item.folder?.id
    val visuals = remember(folderId, item.name) { folderVisualsOf(folderId, item.name) }
    val countText = pluralStringResource(R.plurals.folder_document_count, item.documentCount, item.documentCount)
    val pinnedText = stringResource(R.string.folder_pinned)
    val optionsLabel = stringResource(R.string.cd_folder_options)
    val description = if (item.isPinned) "${item.name}, $countText, $pinnedText" else "${item.name}, $countText"
    FolderHubTileFrame(
        tone = visuals.tone,
        description = description,
        onClick = onClick,
        modifier = modifier
            .testTag(FolderHubTestTags.tile(folderId ?: 0L))
            .semantics {
                customActions = listOf(CustomAccessibilityAction(optionsLabel) { onOptionsClick(); true })
            },
        highlighted = highlighted,
        trailing = {
            IconButton(
                onClick = onOptionsClick,
                modifier = Modifier
                    .size(BeamUi.minTouchTarget)
                    .testTag(FolderHubTestTags.options(folderId ?: 0L))
            ) {
                Icon(
                    imageVector = BeamIcons.MoreVertical,
                    contentDescription = optionsLabel,
                    tint = visuals.tone.content,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
            }
        }
    ) {
        BeamFolderSquircle(
            tone = visuals.tone,
            glyph = visuals.glyph,
            size = FolderTileSquircleSize,
            glyphSize = FolderTileGlyphSize
        )
        FolderHubTileNameGap()
        FolderHubTileName(name = item.name, tone = visuals.tone)
        FolderHubTileCount(countText = countText, tone = visuals.tone, isPinned = item.isPinned)
    }
}

/** The neutral `Bez folderu` tile: archive glyph, no options button, no pin. */
@Composable
internal fun FolderHubUnfiledTile(
    documentCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visuals = remember { folderVisualsOf(folderId = null, folderName = null) }
    val label = stringResource(R.string.folders_shortcut_unfiled_title)
    val countText = pluralStringResource(R.plurals.folder_document_count, documentCount, documentCount)
    FolderHubTileFrame(
        tone = visuals.tone,
        description = "$label, $countText",
        onClick = onClick,
        modifier = modifier.testTag(FolderHubTestTags.Unfiled)
    ) {
        BeamFolderSquircle(
            tone = visuals.tone,
            glyph = visuals.glyph,
            size = FolderTileSquircleSize,
            glyphSize = FolderTileGlyphSize
        )
        FolderHubTileNameGap()
        FolderHubTileName(name = label, tone = visuals.tone)
        FolderHubTileCount(countText = countText, tone = visuals.tone, isPinned = false)
    }
}

/** The dashed `Nowy folder` tile, last in the grid: opens the create sheet. */
@Composable
internal fun FolderHubNewFolderTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ink = BeamColors.current.textSub
    Column(
        modifier = modifier
            .heightIn(min = FolderTileMinHeight)
            .clip(FolderTileShape)
            .drawBehind {
                val stroke = FolderTileDashWidth.toPx()
                drawRoundRect(
                    color = ink,
                    topLeft = androidx.compose.ui.geometry.Offset(stroke / 2, stroke / 2),
                    size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(FolderTileRadius.toPx() - stroke / 2),
                    style = Stroke(
                        width = stroke,
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(FolderTileDashOn.toPx(), FolderTileDashOff.toPx())
                        )
                    )
                )
            }
            .noClickAfterLongPressOrDrag()
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(FolderHubTestTags.NewFolder)
            .padding(BeamUi.space12)
    ) {
        Icon(
            imageVector = BeamIcons.Add,
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(BeamUi.iconLg)
        )
        FolderHubTileNameGap()
        Text(
            text = stringResource(R.string.new_folder_title),
            style = MaterialTheme.typography.titleMedium,
            color = ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * The shared frame of a coloured tile: one button node that reads [description], filled with the
 * tone's container, an optional [trailing] control at the top end (a node of its own) and the
 * created-folder outline (P3) while [highlighted].
 */
@Composable
private fun FolderHubTileFrame(
    tone: BeamFolderTone,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .heightIn(min = FolderTileMinHeight)
            .clip(FolderTileShape)
            .background(tone.container)
            .noClickAfterLongPressOrDrag()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
    ) {
        // Sheet R8 b: the squircle at the top, name and count as one block at the bottom (the
        // count directly under the name), the free space between the squircle and the name, at
        // least the sheet's 12 dp. The column carries the minimum and the line's height itself, so
        // the block sits at the bottom of every tile of a line (B2: tiles of one line have one
        // height); the tile is never under 104 dp.
        Column(
            modifier = Modifier
                .heightIn(min = FolderTileMinHeight)
                .fillMaxHeight()
                .padding(BeamUi.space12),
            content = content
        )
        if (trailing != null) {
            Box(modifier = Modifier.align(Alignment.TopEnd)) { trailing() }
        }
        if (highlighted) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .border(FolderTileHighlightWidth, BeamColors.current.primary, FolderTileShape)
                    .testTag(FolderHubTestTags.Outline)
            )
        }
    }
}

/**
 * Sheet R8 b's space above the name: at least [BeamUi.space12] (the probe's weighted spacer
 * with a 12 dp height), then the tile's free height, so a two-line name never
 * touches the squircle or the add icon.
 */
@Composable
private fun ColumnScope.FolderHubTileNameGap() {
    Spacer(Modifier.height(BeamUi.space12))
    Spacer(Modifier.weight(1f))
}

@Composable
private fun FolderHubTileName(name: String, tone: BeamFolderTone) {
    Text(
        text = name,
        style = MaterialTheme.typography.titleMedium,
        color = tone.content,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.testTag(FolderHubTestTags.Name)
    )
}

@Composable
private fun FolderHubTileCount(countText: String, tone: BeamFolderTone, isPinned: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BeamUi.space4)
    ) {
        if (isPinned) {
            Icon(
                imageVector = BeamIcons.Pin,
                contentDescription = null,
                tint = tone.content,
                modifier = Modifier
                    .size(FolderTilePinSize)
                    .testTag(FolderHubTestTags.Pin)
            )
        }
        Text(
            text = countText,
            style = MaterialTheme.typography.labelMedium,
            color = tone.content,
            modifier = Modifier.testTag(FolderHubTestTags.Count)
        )
    }
}

/**
 * D5: a long press and a drag across a tile do nothing. `clickable` alone would still open the
 * folder when the finger lifts after a long hold or a sideways swipe inside the tile, so this
 * modifier consumes such an up before `clickable` sees it and the click never fires. A plain tap,
 * the semantics click and the keyboard are untouched. Search's folder rows use it too (szukaj-b P3,
 * Rafael D3 2026-12-17), so a tile and a row answer a long press the same way.
 *
 * With [pass] [PointerEventPass.Initial] (the tile) it is placed before `clickable` and consumes the
 * up before any child sees it, a child button included. With [PointerEventPass.Main] (Search's row)
 * it is placed after `clickable`: the Main pass reaches a child button first, so a slow press on the
 * row's three dots still opens them, and then this modifier before `clickable`.
 */
internal fun Modifier.noClickAfterLongPressOrDrag(
    pass: PointerEventPass = PointerEventPass.Initial
): Modifier = pointerInput(pass) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = pass)
        var cancelled = false
        while (true) {
            val event = awaitPointerEvent(pass)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) cancelled = true
            if (change.uptimeMillis - down.uptimeMillis >= viewConfiguration.longPressTimeoutMillis) {
                cancelled = true
            }
            if (!change.pressed) {
                if (cancelled) change.consume()
                break
            }
        }
    }
}

/** Test tags of the hub grid; production code reads none of them. */
internal object FolderHubTestTags {
    const val Unfiled = "folder_hub_unfiled_tile"
    const val NewFolder = "folder_hub_new_folder_tile"
    const val Outline = "folder_hub_tile_outline"
    const val Name = "folder_hub_tile_name"
    const val Count = "folder_hub_tile_count"
    const val Pin = "folder_hub_tile_pin"
    const val Status = "folder_hub_status"
    const val Skeleton = "folder_hub_skeleton_tile"
    const val Empty = "folder_hub_empty"
    const val Line = "folder_hub_line"
    const val Grid = "folder_hub_grid"
    fun tile(folderId: Long): String = "folder_hub_tile_$folderId"
    fun options(folderId: Long): String = "folder_hub_tile_options_$folderId"
}

/** Sheet R8 b values; no `docs/design.md` token exists for them (difference list of S3-B3b). */
internal val FolderTileMinHeight = 104.dp
internal val FolderTileRadius = 24.dp
internal val FolderTileShape = RoundedCornerShape(FolderTileRadius)
private val FolderTileSquircleSize = 36.dp
private val FolderTileGlyphSize = 18.dp
private val FolderTilePinSize = 14.dp
private val FolderTileHighlightWidth = 2.dp
private val FolderTileDashWidth = 1.5.dp
private val FolderTileDashOn = 10.dp
private val FolderTileDashOff = 7.dp
