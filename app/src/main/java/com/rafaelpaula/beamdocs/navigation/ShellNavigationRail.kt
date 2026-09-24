package com.rafaelpaula.beamdocs.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import com.rafaelpaula.beamdocs.core.ui.R as CoreUiR
import com.rafaelpaula.beamdocs.core.ui.layout.BeamLabelledBarLayout
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.rememberBeamReducedMotionEnabled
import com.rafaelpaula.beamdocs.documents.ui.contract.BulkActionRail
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentSelectionChrome

/** Scan at the head of the rail: the same visibility and gating as the floating action. */
internal data class RailScanState(
    val visible: Boolean,
    val enabled: Boolean,
    val actions: BottomNavActions,
    val importMenuDismissKey: Any?
)

/**
 * The shell's tabs in a wide window of compact height (Rafael, 2026-09-24, plan section 16): a
 * navigation rail at the start edge instead of the bottom slot, so the content keeps the whole
 * height. Scan heads it; the four tabs follow with the same indicator and labels as the bottom
 * row. Like [BottomShellSlot] it swaps two layers - the tabs, and the selection actions - that
 * are both measured at the rail's size, so selection never moves the content, and a faded-out
 * layer is left unplaced. It sits on the page background with one hairline along its end edge,
 * painted only while a layer is live.
 *
 * The tabs stand as a column of icon-over-label items while they fit the rail's height. When
 * very large text makes that column taller than the window, each tab puts its label beside the
 * icon - the rail widens rather than hide a tab below the fold - and the rail only scrolls if
 * even that does not fit.
 */
@Composable
internal fun ShellNavigationRail(
    selectedDestination: BottomDestination?,
    selectionChrome: DocumentSelectionChrome?,
    normalShellVisible: Boolean,
    enabled: Boolean,
    scan: RailScanState,
    onDestinationClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectionActive = selectionChrome != null && enabled
    val navigationActive = normalShellVisible && !selectionActive && enabled
    val reducedMotion = rememberBeamReducedMotionEnabled()
    val navigationLayer = shellLayerMotion(active = navigationActive, reducedMotion = reducedMotion)
    val selectionLayer = shellLayerMotion(active = selectionActive, reducedMotion = reducedMotion)
    val surfaceColor = MaterialTheme.colorScheme.background
    val lineColor = BeamColors.current.bottomNavBorder
    val showScanLabel = !BeamUi.adaptivePolicyFor(
        width = Dp.Unspecified,
        fontScale = LocalDensity.current.fontScale
    ).isVeryLargeFontScale
    val labels = rememberRailLabelWidths(showScanLabel)
    // Whether the stacked column is the one on screen; written by the measure pass below.
    val stackedInUse = remember { mutableStateOf(true) }
    val navigation: @Composable (RailTabArrangement) -> Unit = { arrangement ->
        val inUse = arrangement == RailTabArrangement.Beside || stackedInUse.value
        Box(
            Modifier
                .shellLayer(navigationLayer, ShellLayerAxis.Horizontal)
                // A stacked column kept only to be measured is not placed and must not be heard.
                .then(if (inUse) Modifier else Modifier.semantics { hideFromAccessibility() })
                .verticalScroll(rememberScrollState())
        ) {
            RailNavigationLayer(
                arrangement = arrangement,
                selectedDestination = selectedDestination,
                onDestinationClick = onDestinationClick,
                scan = scan,
                showScanLabel = showScanLabel,
                enabled = navigationActive && inUse
            )
        }
    }
    SubcomposeLayout(
        modifier = modifier
            .fillMaxHeight()
            .testTag(NavigationRailTag)
            // Before the inset padding, so the surface also fills the cutout and system-bar area.
            .drawBehind {
                val alpha = shellSurfaceAlpha(navigationLayer, selectionLayer)
                if (alpha > 0f) {
                    drawRect(color = surfaceColor, alpha = alpha)
                    val line = BeamUi.borderHairline.toPx()
                    val x = if (layoutDirection == LayoutDirection.Ltr) size.width - line / 2 else line / 2
                    drawLine(lineColor, Offset(x, 0f), Offset(x, size.height), line, alpha = alpha)
                }
            }
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
    ) { constraints ->
        val available = constraints.maxHeight
        // The stacked column's natural height decides; only when it does not fit is the column
        // with labels beside the icons composed at all.
        val stacked = subcompose(RailTabArrangement.Stacked) { navigation(RailTabArrangement.Stacked) }.first()
        val stackedWidth = labels.widthFor(RailTabArrangement.Stacked).roundToPx()
        val arrangement = if (stacked.maxIntrinsicHeight(stackedWidth) <= available) {
            RailTabArrangement.Stacked
        } else {
            RailTabArrangement.Beside
        }
        val stackedFits = arrangement == RailTabArrangement.Stacked
        if (stackedInUse.value != stackedFits) stackedInUse.value = stackedFits
        val navigationMeasurable = if (stackedFits) {
            stacked
        } else {
            subcompose(RailTabArrangement.Beside) { navigation(RailTabArrangement.Beside) }.first()
        }
        val width = labels.widthFor(arrangement).roundToPx().coerceAtMost(constraints.maxWidth)
        val layerConstraints = Constraints(minWidth = width, maxWidth = width, minHeight = 0, maxHeight = available)
        val navigationPlaceable = navigationMeasurable.measure(layerConstraints)
        val selectionPlaceable = subcompose(RailSlot.Selection) {
            BulkActionRail(
                onMoveClick = selectionChrome?.onMove ?: {},
                onShareClick = selectionChrome?.onShare ?: {},
                onDeleteClick = selectionChrome?.onDelete ?: {},
                enabled = selectionActive,
                modifier = Modifier
                    .shellLayer(selectionLayer, ShellLayerAxis.Horizontal)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = BeamUi.space4, vertical = BeamUi.space12)
            )
        }.first().measure(layerConstraints)
        layout(width, available) {
            if (navigationLayer.placed) navigationPlaceable.placeRelative(0, 0)
            if (selectionLayer.placed) selectionPlaceable.placeRelative(0, 0)
        }
    }
}

internal const val NavigationRailTag = "navigation_rail"

/** How each tab stands in the rail: the icon over its label, or the label beside the icon. */
internal enum class RailTabArrangement {
    Stacked,
    Beside
}

private enum class RailSlot {
    Selection
}

/** The widest label the rail must hold, per arrangement, measured in the tabs' own style. */
private class RailLabelWidths(
    private val widestTab: Dp,
    private val scan: Dp
) {
    fun widthFor(arrangement: RailTabArrangement): Dp {
        // The rail's own side padding plus a tab's side padding.
        val padding = (BeamUi.space4 + BeamUi.space4) * 2
        return when (arrangement) {
            RailTabArrangement.Stacked ->
                maxOf(BeamUi.navigationRailMinWidth, maxOf(widestTab, scan) + padding)
            RailTabArrangement.Beside ->
                BeamUi.bottomNavSelectedItemWidth + BeamUi.space8 + widestTab + padding
        }
    }
}

@Composable
private fun rememberRailLabelWidths(showScanLabel: Boolean): RailLabelWidths {
    val density = LocalDensity.current
    // The selected weight is the wider one, and any tab may be selected.
    val style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
    val tabLabels = bottomDestinations.map { stringResource(it.labelRes) }
    val scanLabel = stringResource(CoreUiR.string.scan_action)
    val measurer = rememberTextMeasurer()
    return remember(tabLabels, scanLabel, showScanLabel, style, density) {
        fun widthOf(text: String): Dp = with(density) {
            measurer.measure(AnnotatedString(text), style, maxLines = 1, softWrap = false).size.width.toDp()
        }
        RailLabelWidths(
            widestTab = tabLabels.maxOf(::widthOf),
            scan = if (showScanLabel) widthOf(scanLabel) else Dp.Hairline
        )
    }
}

@Composable
private fun RailNavigationLayer(
    arrangement: RailTabArrangement,
    selectedDestination: BottomDestination?,
    onDestinationClick: (String) -> Unit,
    scan: RailScanState,
    showScanLabel: Boolean,
    enabled: Boolean
) {
    val visuals = bottomNavVisuals(palette = BeamColors.current)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space4, vertical = BeamUi.space8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
    ) {
        ShellRailScanAction(
            visible = scan.visible,
            enabled = scan.enabled && enabled,
            actions = scan.actions,
            showLabel = showScanLabel,
            importMenuDismissKey = scan.importMenuDismissKey
        )
        // With the column's gaps, Scan stands 12 dp clear of the first tab.
        Spacer(Modifier.height(BeamUi.space4))
        bottomDestinations.forEach { destination ->
            BeamDocsBottomNavigationItem(
                destination = destination,
                state = BottomNavItemState(
                    selected = selectedDestination == destination,
                    layout = when (arrangement) {
                        RailTabArrangement.Stacked -> BeamLabelledBarLayout.SingleRow
                        RailTabArrangement.Beside -> BeamLabelledBarLayout.RowPerItem
                    },
                    enabled = enabled
                ),
                visuals = visuals,
                onClick = { onDestinationClick(destination.route) },
                modifier = Modifier.fillMaxWidth(),
                // The column's gaps separate the tabs, so a phone's landscape height holds all four
                // under Scan at the standard text size; each tab stays taller than a touch target.
                verticalPadding = Dp.Hairline
            )
        }
    }
}
