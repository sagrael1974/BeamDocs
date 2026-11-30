package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.layout.BeamLabelledBarLayout
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/** Test tag of the selection indicator behind a tab's icon. */
internal const val BottomNavIndicatorTag = "bottom_nav_indicator"

/** Test tag of the bottom navigation pill. */
internal const val ShellNavPillTag = "shell_nav_pill"

/**
 * The four destination tabs in their pill (Redesign B, step 2 slice 2.3a): the `bottom-nav-container`
 * fill, fully rounded, lifted like Scan, four equal tabs. In [ShellBarVariant.ScanAboveTwoRows] the
 * pill grows into a rounded rectangle holding a 2 x 2 grid. The variant comes from the shell's one
 * measurement ([shellBarLayoutFor]); the tabs never decide it themselves.
 */
@Composable
internal fun BottomNavTabs(
    selectedDestination: BottomDestination?,
    onDestinationClick: (String) -> Unit,
    variant: ShellBarVariant,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val visuals = bottomNavVisuals(palette = palette)
    val twoRows = variant == ShellBarVariant.ScanAboveTwoRows
    val pillShape = if (twoRows) RoundedCornerShape(BeamUi.shellNavCompactRadius) else RoundedCornerShape(percent = 50)
    val layout = if (twoRows) BeamLabelledBarLayout.TwoRows else BeamLabelledBarLayout.SingleRow
    val rows = if (twoRows) bottomDestinations.chunked(2) else listOf(bottomDestinations)
    Column(
        modifier = modifier
            .testTag(ShellNavPillTag)
            .heightIn(min = BeamUi.shellNavBarMinHeight)
            .shadow(elevation = BeamUi.fabElevation, shape = pillShape, clip = false)
            .background(palette.bottomNavContainer, pillShape)
            .padding(BeamUi.shellNavBarPadding),
        verticalArrangement = Arrangement.spacedBy(BeamUi.shellNavTabGap, Alignment.CenterVertically)
    ) {
        rows.forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                row.forEach { destination ->
                    BeamDocsBottomNavigationItem(
                        destination = destination,
                        state = BottomNavItemState(
                            selected = selectedDestination == destination,
                            layout = layout,
                            enabled = enabled,
                            geometry = BottomNavItemGeometry.Pill
                        ),
                        visuals = visuals,
                        onClick = { onDestinationClick(destination.route) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/** The rail's tab (Quiet Professional geometry) or the bottom pill's (Redesign B, slice 2.3a). */
internal enum class BottomNavItemGeometry { Rail, Pill }

internal data class BottomNavItemState(
    val selected: Boolean,
    val layout: BeamLabelledBarLayout,
    val enabled: Boolean,
    val geometry: BottomNavItemGeometry = BottomNavItemGeometry.Rail
)

/**
 * One tab, in the bottom pill or down the navigation rail: a single touch target and `Role.Tab`
 * over the whole item, the tonal indicator around the icon only and the label outside it. The
 * label keeps the selection colour, so the selected tab is carried by colour, weight and the
 * indicator together. The pill's tab has the B geometry (52 x 30 indicator, 22 dp icon, the capped
 * label of [shellNavLabelStyle]); the rail's keeps its own.
 */
@Composable
internal fun BeamDocsBottomNavigationItem(
    destination: BottomDestination,
    state: BottomNavItemState,
    visuals: BottomNavVisuals,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    verticalPadding: Dp = BeamUi.space4
) {
    val pill = state.geometry == BottomNavItemGeometry.Pill
    val contentColor = if (state.selected) visuals.selectedContentColor else visuals.inactiveContentColor
    val indicatorColor by animateColorAsState(
        targetValue = if (state.selected) visuals.selectedContainerColor else Color.Transparent,
        animationSpec = BeamMotion.fast(),
        label = "bottomNavIndicator"
    )
    val label = stringResource(destination.labelRes)
    val itemModifier = modifier
        .heightIn(min = BeamUi.minTouchTarget)
        .clip(RoundedCornerShape(BeamRadius.md))
        .selectable(
            selected = state.selected,
            onClick = onClick,
            enabled = state.enabled,
            role = Role.Tab
        )
        // A pill tab gives its label the whole tab width, as the bar's measurement assumes.
        .padding(horizontal = if (pill) Dp.Hairline else BeamUi.space4, vertical = verticalPadding)
    val indicator: @Composable () -> Unit = {
        BottomNavIndicator(
            destination = destination,
            selected = state.selected,
            color = indicatorColor,
            iconTint = contentColor,
            pill = pill
        )
    }
    val labelText: @Composable () -> Unit = {
        if (pill) {
            ShellNavLabel(label, contentColor, state.selected)
        } else {
            BottomNavDestinationLabel(label, contentColor, state.selected)
        }
    }
    if (state.layout == BeamLabelledBarLayout.RowPerItem) {
        Row(
            modifier = itemModifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            indicator()
            labelText()
        }
    } else {
        Column(
            modifier = itemModifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BeamUi.shellNavTabGap, Alignment.CenterVertically)
        ) {
            indicator()
            labelText()
        }
    }
}

/** The capsule behind the icon; transparent on an unselected tab so every tab keeps its geometry. */
@Composable
private fun BottomNavIndicator(
    destination: BottomDestination,
    selected: Boolean,
    color: Color,
    iconTint: Color,
    pill: Boolean
) {
    val size = if (pill) {
        Modifier.size(width = BeamUi.shellNavIndicatorWidth, height = BeamUi.shellNavIndicatorHeight)
    } else {
        // A fixed width, narrowed only by a tab that is narrower still.
        Modifier
            .width(BeamUi.bottomNavSelectedItemWidth)
            .padding(vertical = BeamUi.space4)
    }
    Box(
        modifier = Modifier
            .then(if (selected) Modifier.testTag(BottomNavIndicatorTag) else Modifier)
            .clip(RoundedCornerShape(percent = 50))
            .background(color)
            .then(size),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (selected) destination.activeIcon else destination.icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(if (pill) BeamUi.shellNavIconSize else BeamUi.bottomNavIconSize)
        )
    }
}

@Composable
private fun BottomNavDestinationLabel(
    label: String,
    contentColor: Color,
    selected: Boolean
) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        color = contentColor,
        maxLines = 2
    )
}

/** Test tag of a pill tab's label. */
internal const val ShellNavLabelTag = "shell_nav_label"

@Composable
private fun ShellNavLabel(label: String, contentColor: Color, selected: Boolean) {
    Text(
        text = label,
        style = shellNavLabelStyle(),
        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
        color = contentColor,
        textAlign = TextAlign.Center,
        maxLines = 2,
        modifier = Modifier.testTag(ShellNavLabelTag)
    )
}

/**
 * The pill's tab label: the provided `label-small` (12/16 in Redesign B), growing with the font scale
 * up to [BeamUi.shellNavLabelMaxScale] of its size at 100% and no further (`docs/design.md` -> Large
 * font). Capped in pixels, so non-linear font scaling (Android 14+) is capped the same way.
 */
@Composable
internal fun shellNavLabelStyle(): TextStyle {
    val base = MaterialTheme.typography.labelSmall
    val density = LocalDensity.current
    return remember(base, density) {
        base.copy(fontSize = density.cappedNavLabel(base.fontSize), lineHeight = density.cappedNavLabel(base.lineHeight))
    }
}

private fun Density.cappedNavLabel(size: TextUnit): TextUnit {
    if (!size.isSp) return size
    val natural = size.toDp()
    val cap = (size.value * BeamUi.shellNavLabelMaxScale).dp
    return minOf(natural, cap).toSp()
}

/**
 * Every tab label measured as the pill draws it at its widest (selected, bold) in dp, so selecting a
 * tab never changes the bar's layout.
 */
@Composable
internal fun rememberShellNavLabelWidths(): List<Float> {
    val density = LocalDensity.current
    val style = shellNavLabelStyle().copy(fontWeight = FontWeight.Bold)
    val labels = bottomDestinations.map { stringResource(it.labelRes) }
    val textMeasurer = rememberTextMeasurer()
    return remember(labels, style, density) {
        labels.map { label ->
            with(density) {
                textMeasurer.measure(
                    text = AnnotatedString(label),
                    style = style,
                    maxLines = 1,
                    softWrap = false
                ).size.width.toDp().value
            }
        }
    }
}
