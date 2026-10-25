package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomBarSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.EditorToolIndicatorDark
import com.rafaelpaula.beamdocs.core.ui.theme.SurfaceLight

/**
 * The editor's tools on the dock's own shell: one labelled row that never reflows. Each
 * tool takes an equal share of the row while its label fits, and grows past it when the
 * label needs more - a long translation or a large font scale - and the row then
 * scrolls sideways instead of cutting or wrapping a label.
 *
 * It is the flat Grafit bar of plan 2.4 (K1): the raised surface instead of the reading
 * dock's, no tile under a tool, and the armed tool on a neutral pill with a bold label.
 * Green is left to Done and Save. The row is the single-row dock height; the dock's own
 * reserve keeps the page above the same size as while reading.
 *
 * Beside the page the bar is a card in the column ([detailEditorCardInsets]): its surface,
 * unlike the reading dock's, stands out from the screen, and full-bleed it ran square into
 * the page's rounded tray and ended below it (A065 QA 2026-10-25).
 */
@Composable
internal fun DetailEditorToolbar(
    tools: List<DetailRailActionEntry>,
    modifier: Modifier = Modifier
) {
    val besideThePage = rememberDetailWorkspaceLayout().isSideBySide
    DetailRailShell(
        height = detailBottomRailShellHeight(LocalDensity.current.fontScale),
        surface = BeamBottomBarSurface(color = BeamColors.current.surfaceRaised, line = null),
        modifier = modifier
            .then(
                if (besideThePage) {
                    Modifier
                        .detailEditorCardInsets()
                        .padding(bottom = DetailEditorCardBottomInset)
                        .clip(RoundedCornerShape(DetailEditorCardRadius))
                } else {
                    Modifier
                }
            )
            .testTag(DetailEditorToolbarTag)
            .semantics {
                isTraversalGroup = true
                traversalIndex = DetailEditorToolbarTraversalIndex
            }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f)) {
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

/** One tool: its icon, on the neutral pill while armed, over its label. */
@Composable
private fun DetailEditorTool(
    spec: DetailRailActionSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stateLayer = BeamStateLayer.current
    val selected = spec.isSelected == true
    val content = when {
        !spec.enabled -> stateLayer.disabledContent
        selected -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(BeamRadius.md))
            .clickable(enabled = spec.enabled, onClick = onClick)
            .detailRailActionSemantics(spec, spec.enabled)
            .padding(horizontal = BeamUi.space4, vertical = BeamUi.space4),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .background(if (selected) editorToolIndicator() else Color.Transparent, RoundedCornerShape(BeamRadius.pill))
                .padding(horizontal = DetailEditorToolIndicatorSidePadding, vertical = BeamUi.space4),
            contentAlignment = Alignment.Center
        ) {
            Icon(spec.icon, contentDescription = null, tint = content, modifier = Modifier.size(BeamUi.iconMd))
        }
        Spacer(Modifier.size(BeamUi.space4))
        Text(
            text = spec.label,
            style = MaterialTheme.typography.labelMedium,
            color = content,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center
        )
    }
}

/** White on the light Grafit bar, a lighter slate on the dark one. */
@Composable
private fun editorToolIndicator(): Color =
    if (BeamColors.current.isDark) EditorToolIndicatorDark else SurfaceLight

/**
 * The side margins of what the editor puts in the column beside the page: clear of the page's
 * tray by the gap the stacked layout keeps under it, and as far from the window's edge as the
 * page is on its other side.
 */
internal fun Modifier.detailEditorCardInsets(): Modifier =
    padding(start = BeamUi.space12, end = BeamUi.space20)

/** Level with the bottom of the page's tray, which keeps this much above the column's end. */
private val DetailEditorCardBottomInset = BeamUi.space12

/** The page's tray corner (`PdfWorkspaceMetrics.trayCornerRadius`), so the two read as a pair. */
private val DetailEditorCardRadius = BeamRadius.md

internal const val DetailEditorToolbarTag = "detail_editor_toolbar"
private const val DetailEditorToolbarTraversalIndex = 2f
private val DetailEditorToolIndicatorSidePadding = BeamUi.space16
