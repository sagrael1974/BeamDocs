package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The editor's tools on the dock's own shell: one labelled row that never reflows. Each
 * tool takes an equal share of the row while its label fits, and grows past it when the
 * label needs more - a long translation or a large font scale - and the row then
 * scrolls sideways instead of cutting or wrapping a label.
 *
 * The row is the single-row dock height; the dock's own reserve keeps the page above
 * the same size as while reading.
 */
@Composable
internal fun DetailEditorToolbar(
    tools: List<DetailRailActionEntry>,
    modifier: Modifier = Modifier
) {
    DetailRailShell(
        height = detailBottomRailShellHeight(LocalDensity.current.fontScale),
        modifier = modifier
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
                    DetailRailAction(
                        spec = tool.spec,
                        onClick = tool.onClick,
                        modifier = Modifier.widthIn(min = share)
                    )
                }
            }
        }
    }
}

internal const val DetailEditorToolbarTag = "detail_editor_toolbar"
private const val DetailEditorToolbarTraversalIndex = 2f
