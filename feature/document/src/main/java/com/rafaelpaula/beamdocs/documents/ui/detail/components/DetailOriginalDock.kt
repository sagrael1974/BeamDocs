package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.layout.BeamLabelledBarLayout
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The dock while Detail shows the original: share the original, or go back to the current
 * version - nothing that would act on the current file under the Original title. The two
 * actions share a row while both labels fit it on one line and stack otherwise, so no label
 * is cut. Stacked under the page it keeps the reading dock's height, so the page does not
 * resize when the original opens.
 */
@Composable
internal fun DetailOriginalDock(
    onShareOriginal: () -> Unit,
    onBackToCurrent: () -> Unit
) {
    val share = stringResource(R.string.detail_action_share_original)
    val back = stringResource(R.string.detail_action_back_to_current)
    val stacked = rememberOriginalActionsStacked(listOf(share, back))
    val workspace = rememberDetailWorkspaceLayout()
    val chrome = rememberDetailBottomChrome()
    val fontScale = LocalDensity.current.fontScale
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (workspace.isSideBySide) Modifier else Modifier.heightIn(min = chrome.signingChromeHeight)),
        verticalArrangement = Arrangement.Bottom
    ) {
        DetailDockCapsule(
            rowsHeight = detailBottomRailShellHeight(
                fontScale,
                if (stacked) BeamLabelledBarLayout.TwoRows else BeamLabelledBarLayout.SingleRow
            ),
            twoRows = stacked,
            modifier = Modifier
                .testTag(DetailOriginalDockTag)
                .semantics {
                    isTraversalGroup = true
                    traversalIndex = DetailOriginalDockTraversalIndex
                }
        ) {
            DetailRailRows(
                entries = listOf(
                    DetailRailActionEntry(DetailRailActionSpec(BeamIcons.Share, share, share), onShareOriginal),
                    DetailRailActionEntry(DetailRailActionSpec(BeamIcons.Back, back, back), onBackToCurrent)
                ),
                layout = if (stacked) BeamLabelledBarLayout.RowPerItem else BeamLabelledBarLayout.SingleRow
            )
        }
    }
}

/** Whether [labels] cannot share one row of the dock on a single line each. */
@Composable
private fun rememberOriginalActionsStacked(labels: List<String>): Boolean {
    val density = LocalDensity.current
    val style = MaterialTheme.typography.labelMedium
    val measurer = rememberTextMeasurer()
    val workspace = rememberDetailWorkspaceLayout()
    val windowWidth = LocalConfiguration.current.screenWidthDp.dp
    val railRoom = if (workspace.isSideBySide) workspace.sideColumnWidth else windowWidth
    return remember(labels, density, style, measurer, railRoom) {
        val widths: List<Dp> = labels.map { label ->
            with(density) {
                measurer.measure(AnnotatedString(label), style, maxLines = 1, softWrap = false)
                    .size.width.toDp() + BeamUi.space8
            }
        }
        detailDockLayoutFor(detailRailInnerWidth(railRoom), widths) != BeamLabelledBarLayout.SingleRow
    }
}

internal const val DetailOriginalDockTag = "detail_original_dock"
private const val DetailOriginalDockTraversalIndex = 2f
