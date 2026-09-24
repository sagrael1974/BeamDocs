package com.rafaelpaula.beamdocs.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.layout.BeamLabelledBarLayout
import com.rafaelpaula.beamdocs.core.ui.layout.beamLabelledBarLayoutFor
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/** Test tag of the selection indicator behind a tab's icon. */
internal const val BottomNavIndicatorTag = "bottom_nav_indicator"

/**
 * The four destination tabs. They own the label measurement because the fit decision depends on
 * the room the row actually has, which only exists inside it. There is no container of their own:
 * the tabs sit directly on the shell surface.
 */
@Composable
internal fun BottomNavTabs(
    selectedDestination: BottomDestination?,
    onDestinationClick: (String) -> Unit,
    visuals: BottomNavVisuals,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val navLabelStyle = MaterialTheme.typography.labelSmall
    val navLabels = bottomDestinations.map { stringResource(it.labelRes) }
    val textMeasurer = rememberTextMeasurer()
    val navLabelWidths = remember(navLabels, density, navLabelStyle) {
        navLabels.map { label ->
            with(density) {
                textMeasurer.measure(
                    text = AnnotatedString(label),
                    style = navLabelStyle,
                    maxLines = 1,
                    softWrap = false
                ).size.width.toDp()
            }
        }
    }
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val layout = beamLabelledBarLayoutFor(
            barInnerWidth = maxWidth,
            labelWidths = navLabelWidths
        )
        BottomNavDestinationGrid(
            layout = layout,
            selectedDestination = selectedDestination,
            onDestinationClick = onDestinationClick,
            visuals = visuals,
            enabled = enabled
        )
    }
}

internal data class BottomNavItemState(
    val selected: Boolean,
    val layout: BeamLabelledBarLayout,
    val enabled: Boolean
)

@Composable
private fun BottomNavDestinationGrid(
    layout: BeamLabelledBarLayout,
    selectedDestination: BottomDestination?,
    onDestinationClick: (String) -> Unit,
    visuals: BottomNavVisuals,
    enabled: Boolean
) {
    val rows = when (layout) {
        BeamLabelledBarLayout.SingleRow -> listOf(bottomDestinations)
        BeamLabelledBarLayout.TwoRows -> bottomDestinations.chunked(2)
        BeamLabelledBarLayout.RowPerItem -> bottomDestinations.map(::listOf)
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space4),
                verticalAlignment = Alignment.CenterVertically
            ) {
                row.forEach { destination ->
                    BeamDocsBottomNavigationItem(
                        destination = destination,
                        state = BottomNavItemState(
                            selected = selectedDestination == destination,
                            layout = layout,
                            enabled = enabled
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

/**
 * One tab, in the bottom row or down the navigation rail: a single touch target and `Role.Tab`
 * over the whole item, the tonal indicator around the icon only and the label outside it. The
 * label keeps the selection colour, so the selected tab is carried by colour, weight and the
 * indicator together.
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
        .padding(horizontal = BeamUi.space4, vertical = verticalPadding)
    val indicator: @Composable () -> Unit = {
        BottomNavIndicator(
            destination = destination,
            selected = state.selected,
            color = indicatorColor,
            iconTint = contentColor
        )
    }
    if (state.layout == BeamLabelledBarLayout.RowPerItem) {
        Row(
            modifier = itemModifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            indicator()
            BottomNavDestinationLabel(label, contentColor, state.selected)
        }
    } else {
        Column(
            modifier = itemModifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4, Alignment.CenterVertically)
        ) {
            indicator()
            BottomNavDestinationLabel(label, contentColor, state.selected)
        }
    }
}

/** The capsule behind the icon; transparent on an unselected tab so every tab keeps its geometry. */
@Composable
private fun BottomNavIndicator(
    destination: BottomDestination,
    selected: Boolean,
    color: Color,
    iconTint: Color
) {
    Box(
        modifier = Modifier
            // A fixed width, narrowed only by a tab that is narrower still.
            .width(BeamUi.bottomNavSelectedItemWidth)
            .then(if (selected) Modifier.testTag(BottomNavIndicatorTag) else Modifier)
            .clip(RoundedCornerShape(percent = 50))
            .background(color)
            .padding(vertical = BeamUi.space4),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (selected) destination.activeIcon else destination.icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(BeamUi.bottomNavIconSize)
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
