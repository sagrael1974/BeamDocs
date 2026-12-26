package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateAlpha
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The editor's tools in the reading dock's own capsule ([DetailDockCapsule], board `B-Wypelnij`): one
 * labelled row that never reflows. Each tool takes an equal share of the row while its label fits, and
 * grows past it when the label needs more - a long translation or a large font scale - and the row then
 * scrolls sideways instead of cutting or wrapping a label, inside the capsule's round ends.
 *
 * The ink is the dock's ([detailDockColors]). The armed tool has its icon on the shell tabs' selected
 * pill (`bottom-nav-selected-container`) and a bold label, as a selected tab does. The capsule is
 * as high as the shell's tab pill (`shellNavBarMinHeight`; Rafael 2026-12-26), lower than the reading
 * dock, whose reserve still keeps the page above the same size as while reading.
 *
 * Beside the page the capsule is a card in the column ([DetailEditorCardMargins]), clear of the page
 * and level with the end of its room.
 */
@Composable
internal fun DetailEditorToolbar(
    tools: List<DetailRailActionEntry>,
    modifier: Modifier = Modifier
) {
    val besideThePage = rememberDetailWorkspaceLayout().isSideBySide
    val labelHeight = with(LocalDensity.current) { MaterialTheme.typography.labelSmall.lineHeight.toDp() }
    DetailDockCapsule(
        rowsHeight = detailEditorCapsuleHeight(labelHeight) - DetailDockPadding * 2,
        twoRows = false,
        margins = NoMargins,
        minHeight = BeamUi.shellNavBarMinHeight,
        modifier = modifier
            // Outside the tag, so the bar's bounds are the capsule's own.
            .padding(if (besideThePage) DetailEditorCardMargins else DetailDockMargins)
            .testTag(DetailEditorToolbarTag)
            .semantics {
                isTraversalGroup = true
                traversalIndex = DetailEditorToolbarTraversalIndex
            }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f).clip(DetailEditorToolsShape)) {
            val gaps = BeamUi.space6 * (tools.size - 1).coerceAtLeast(0)
            val share = ((maxWidth - gaps) / tools.size.coerceAtLeast(1)).coerceAtLeast(BeamUi.minTouchTarget)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space6),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tools.forEach { tool ->
                    DetailEditorTool(
                        spec = tool.spec,
                        onClick = tool.onClick,
                        modifier = Modifier.widthIn(min = share)
                    )
                }
            }
        }
    }
}

/**
 * The capsule's height for a tool label of [labelHeight]: the shell tab pill's, which holds a tool at
 * 100% text (`label-small`, as on the tabs); larger text adds what its label grows by.
 */
private fun detailEditorCapsuleHeight(labelHeight: Dp): Dp =
    (BeamUi.iconMd + BeamUi.space4 * 5 + labelHeight + DetailDockPadding * 2).coerceAtLeast(BeamUi.shellNavBarMinHeight)

/** One tool: its icon, on the selected pill while armed, over its label. */
@Composable
private fun DetailEditorTool(
    spec: DetailRailActionSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val selected = spec.isSelected == true
    val ink = detailDockColors().content
    val content = when {
        !spec.enabled -> ink.copy(alpha = BeamStateAlpha.DisabledContent)
        selected -> palette.bottomNavSelectedContent
        else -> ink
    }
    Column(
        modifier = modifier
            .fillMaxHeight()
            // Not a pill: at 200% its round ends would cut the label's first and last letter.
            .clip(RoundedCornerShape(BeamRadius.md))
            .clickable(enabled = spec.enabled, onClick = onClick)
            .detailRailActionSemantics(spec, spec.enabled)
            .padding(horizontal = BeamUi.space4, vertical = BeamUi.space4),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .background(
                    if (selected) palette.bottomNavSelectedContainer else Color.Transparent,
                    RoundedCornerShape(BeamRadius.pill)
                )
                .padding(horizontal = DetailEditorToolIndicatorSidePadding, vertical = BeamUi.space4),
            contentAlignment = Alignment.Center
        ) {
            Icon(spec.icon, contentDescription = null, tint = content, modifier = Modifier.size(BeamUi.iconMd))
        }
        Spacer(Modifier.size(BeamUi.space4))
        Text(
            text = spec.label,
            style = MaterialTheme.typography.labelSmall,
            color = content,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * The side margins of what the editor puts in the column beside the page: clear of the page's
 * room by the gap the stacked layout keeps under it, and as far from the window's edge as the
 * page is on its other side.
 */
internal fun Modifier.detailEditorCardInsets(): Modifier =
    padding(start = DetailEditorCardStart, end = DetailEditorCardEnd)

private val DetailEditorCardStart = BeamUi.space12
private val DetailEditorCardEnd = BeamUi.space20

/** The tool bar's: the same sides, and level with the page's room, which ends this much above the column. */
private val DetailEditorCardMargins =
    PaddingValues(start = DetailEditorCardStart, end = DetailEditorCardEnd, bottom = BeamUi.space12)

private val NoMargins = PaddingValues()

/** The capsule's round ends inside its padding: tools scrolled to its edge stay inside them. */
private val DetailEditorToolsShape = RoundedCornerShape(DetailDockRadius - DetailDockPadding)

internal const val DetailEditorToolbarTag = "detail_editor_toolbar"
private const val DetailEditorToolbarTraversalIndex = 2f
private val DetailEditorToolIndicatorSidePadding = BeamUi.space16
