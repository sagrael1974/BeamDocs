package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.components.BeamBottomBarSurface
import com.rafaelpaula.beamdocs.core.ui.components.BeamNavigationBarContrastOff
import com.rafaelpaula.beamdocs.core.ui.components.beamBottomBarSurface
import com.rafaelpaula.beamdocs.core.ui.components.drawBeamBottomBarSurface
import com.rafaelpaula.beamdocs.core.ui.layout.BeamLabelledBarLayout
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The dock's shell: a bar docked to the bottom edge on the same surface as the shell's
 * tabs, so Detail and the list share one bottom frame. Its actions are buttons, each
 * on its own tonal fill - what tells them apart from the tabs.
 *
 * The bar is laid out above the navigation-bar inset, like the rest of Detail, and
 * paints its surface down through the inset to the screen edge.
 *
 * The live rail and the opening placeholder both draw it, so its geometry and
 * colours are decided once here. Only the height differs between them, and that
 * comes from [rememberDetailBottomChrome] on both sides. The editor's tool bar keeps
 * the geometry on its own [surface] (plan 2.4, K1 Grafit).
 */
@Composable
internal fun DetailRailShell(
    height: Dp,
    modifier: Modifier = Modifier,
    surface: BeamBottomBarSurface = beamBottomBarSurface(),
    content: @Composable ColumnScope.() -> Unit
) {
    BeamNavigationBarContrastOff(enabled = BeamColors.current.isDark)
    val navigationBarInsetPx = WindowInsets.navigationBars.getBottom(LocalDensity.current).toFloat()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind { drawBeamBottomBarSurface(surface, extendBottomPx = navigationBarInsetPx) }
            .padding(
                start = DetailRailSideMargin,
                top = DetailRailTopMargin,
                end = DetailRailSideMargin,
                bottom = BeamUi.space12
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = DetailBottomRailMaxWidth)
                .height(height),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space4),
            content = content
        )
    }
}

/**
 * The actions, laid out in the rows [layout] allows. Every row takes an equal
 * share of the shell, which is why the shell's height and this layout must come
 * from the same chrome value.
 */
@Composable
internal fun ColumnScope.DetailRailRows(
    entries: List<DetailRailActionEntry>,
    layout: BeamLabelledBarLayout
) {
    val rows = when (layout) {
        BeamLabelledBarLayout.SingleRow -> listOf(entries)
        BeamLabelledBarLayout.TwoRows -> entries.chunked(DetailRailTwoRowChunk)
        BeamLabelledBarLayout.RowPerItem -> entries.map(::listOf)
    }
    val labelMaxLines = if (layout == BeamLabelledBarLayout.SingleRow) 1 else 2
    rows.forEach { row ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space6),
            verticalAlignment = Alignment.CenterVertically
        ) {
            row.forEach { entry ->
                DetailRailAction(
                    spec = entry.spec,
                    onClick = entry.onClick,
                    onPress = entry.onPress,
                    labelMaxLines = labelMaxLines,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
internal fun DetailRailAction(
    spec: DetailRailActionSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onPress: (() -> Unit)? = null,
    labelMaxLines: Int = 1
) {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    val actionEnabled = spec.enabled && !spec.isLoading
    val isSelected = spec.isSelected == true
    // An armed tool takes the Sage selection; nothing else on the rail does.
    val containerColor = if (isSelected) stateLayer.selectedContainer else palette.actionDefaultContainer
    val iconColor = when {
        !actionEnabled -> stateLayer.disabledContent
        isSelected -> MaterialTheme.colorScheme.primary
        spec.showAttentionMarker -> palette.warning
        else -> palette.text
    }
    val textColor = when {
        !actionEnabled -> stateLayer.disabledContent
        else -> palette.text
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxHeight()
            .then(
                if (onPress != null && actionEnabled) {
                    Modifier.pointerInput(onPress) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            onPress()
                        }
                    }
                } else {
                    Modifier
                }
            )
            .detailRailActionSemantics(spec, actionEnabled),
        enabled = actionEnabled,
        shape = RoundedCornerShape(BeamRadius.md),
        color = containerColor,
        contentColor = textColor,
        border = if (isSelected) BorderStroke(BeamUi.borderThin, stateLayer.selectedBorder) else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = BeamUi.space4, vertical = BeamUi.space8),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (spec.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(DetailRailIconSize),
                    strokeWidth = BeamUi.borderThin * 2,
                    color = iconColor
                )
            } else {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = spec.icon,
                        contentDescription = null,
                        modifier = Modifier.size(DetailRailIconSize),
                        tint = iconColor
                    )
                    if (spec.showAttentionMarker && actionEnabled) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = BeamUi.space4, y = (-BeamUi.space4))
                                .size(DetailRailAttentionDotSize),
                            shape = RoundedCornerShape(BeamRadius.pill),
                            color = palette.warning,
                            contentColor = palette.warning
                        ) {}
                    }
                }
            }
            Spacer(Modifier.size(BeamUi.space4))
            Text(
                text = spec.label,
                style = MaterialTheme.typography.labelMedium,
                color = textColor,
                fontWeight = FontWeight.Medium,
                maxLines = labelMaxLines,
                softWrap = labelMaxLines > 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** What TalkBack hears from a rail action, the dock's and the editor's tools alike. */
internal fun Modifier.detailRailActionSemantics(spec: DetailRailActionSpec, enabled: Boolean): Modifier =
    semantics(mergeDescendants = true) {
        contentDescription = spec.contentDescription
        role = Role.Button
        spec.isSelected?.let { selected = it }
        if (!enabled) {
            disabled()
        }
    }

private const val DetailRailTwoRowChunk = 2
private val DetailRailIconSize = BeamUi.iconMd
private val DetailRailAttentionDotSize = 7.dp
