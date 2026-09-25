package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.layout.BeamLabelledBarLayout
import com.rafaelpaula.beamdocs.core.ui.layout.isWideCompactHeightWindow
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/** Tags on the two panes, for tests that measure the arrangement. */
internal object DetailWorkspaceTestTags {
    const val Preview = "detail_workspace_preview"
    const val SideColumn = "detail_workspace_side_column"
}

/** Where Detail puts its dock: under the page, or in a column beside it. */
internal enum class DetailWorkspaceArrangement { Stacked, SideBySide }

/**
 * How the loaded Detail workspace, its opening placeholder, the rail and the
 * snackbar share the window. Every one of them reads the same value, so the
 * placeholder cannot arrive in one arrangement and the document in another.
 */
@Immutable
internal data class DetailWorkspaceLayout(
    val arrangement: DetailWorkspaceArrangement,
    /** The dock column's width beside the page; [Dp.Unspecified] while stacked. */
    val sideColumnWidth: Dp
) {
    val isSideBySide: Boolean
        get() = arrangement == DetailWorkspaceArrangement.SideBySide

    companion object {
        val Stacked = DetailWorkspaceLayout(DetailWorkspaceArrangement.Stacked, Dp.Unspecified)
    }
}

/**
 * A window of compact height - a phone in landscape - leaves a stacked page a
 * strip of a few dozen dp once the OCR row and the rail are under it, so the
 * dock moves beside the page. A window too narrow for two panes stays stacked.
 *
 * The column starts at [BeamUi.sidePanePreferredWidth] and widens with the text
 * scale. When the rail still needs a second row there, the column keeps widening
 * to the first width where [railFitsOneRow] holds - the dock's own fit rule, not
 * a copy of it. It never takes more than half the window, which leaves the page
 * the larger pane; a rail that cannot hold one row within that keeps the
 * starting width, because a wider column would only take room from the page.
 */
internal fun detailWorkspaceLayoutFor(
    windowWidth: Dp,
    windowHeight: Dp,
    fontScale: Float,
    railFitsOneRow: (columnWidth: Dp) -> Boolean = { true }
): DetailWorkspaceLayout {
    if (!isWideCompactHeightWindow(width = windowWidth, height = windowHeight)) {
        return DetailWorkspaceLayout.Stacked
    }
    val maxWidth = windowWidth * SideColumnMaxWindowFraction
    val textGrowth = 1f + (fontScale.coerceAtLeast(1f) - 1f) * SideColumnTextGrowth
    val startWidth = (BeamUi.sidePanePreferredWidth * textGrowth).coerceAtMost(maxWidth)
    val width = generateSequence(startWidth) { width -> width + BeamUi.space4 }
        .takeWhile { width -> width <= maxWidth }
        .firstOrNull(railFitsOneRow)
        ?: startWidth
    return DetailWorkspaceLayout(DetailWorkspaceArrangement.SideBySide, width)
}

/** Derived from ambient values only, like [rememberDetailBottomChrome], so every reader agrees. */
@Composable
internal fun rememberDetailWorkspaceLayout(): DetailWorkspaceLayout {
    val configuration = LocalConfiguration.current
    val labelWidths = rememberDetailRailLabelWidths(detailRailActionLabels())
    return detailWorkspaceLayoutFor(
        windowWidth = configuration.screenWidthDp.dp,
        windowHeight = configuration.screenHeightDp.dp,
        fontScale = LocalDensity.current.fontScale,
        railFitsOneRow = { columnWidth ->
            detailDockLayoutFor(detailRailInnerWidth(columnWidth), labelWidths) ==
                BeamLabelledBarLayout.SingleRow
        }
    )
}

/**
 * The one place [DetailWorkspaceLayout] becomes structure. [preview] receives the
 * modifier that sizes it; [dock] is the OCR row plus the rail, or the signing bar.
 *
 * Beside the page the column keeps its width whatever the dock holds and scrolls
 * when the dock is taller than the window, so neither signing nor a large text
 * scale can resize the page or push an action out of reach.
 */
@Composable
internal fun DetailWorkspaceFrame(
    layout: DetailWorkspaceLayout,
    preview: @Composable (Modifier) -> Unit,
    dock: @Composable ColumnScope.() -> Unit
) {
    if (!layout.isSideBySide) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            preview(
                Modifier
                    .testTag(DetailWorkspaceTestTags.Preview)
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = BeamUi.space20)
            )
            dock()
        }
        return
    }
    // A dock taller than the column is cut at the top, not at the bottom: the column
    // shows its end - the rail, or the signing bar's buttons - whenever its content
    // height changes, and the OCR row above is the part left for scrolling (Rafael,
    // 2026-09-14, after a run at the largest display size).
    val columnScroll = rememberScrollState()
    LaunchedEffect(columnScroll.maxValue) {
        columnScroll.scrollTo(columnScroll.maxValue)
    }
    Row(modifier = Modifier.fillMaxSize()) {
        preview(
            Modifier
                .testTag(DetailWorkspaceTestTags.Preview)
                .weight(1f)
                .fillMaxHeight()
                .padding(start = BeamUi.space20, bottom = BeamUi.space12)
        )
        Column(
            modifier = Modifier
                .testTag(DetailWorkspaceTestTags.SideColumn)
                .width(layout.sideColumnWidth)
                .fillMaxHeight()
                .verticalScroll(columnScroll),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12, Alignment.Bottom),
            content = dock
        )
    }
}

/**
 * The OCR dock above the action rail, at their own gap: the two read as one set of
 * tools, so they sit closer to each other than the set sits to the page.
 */
@Composable
internal fun DetailDockStack(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(DetailOcrDockToRailGap),
        content = content
    )
}

private const val SideColumnTextGrowth = 0.5f
private const val SideColumnMaxWindowFraction = 0.5f
