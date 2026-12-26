package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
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
import com.rafaelpaula.beamdocs.core.ui.components.BeamNavigationBarContrastOff
import com.rafaelpaula.beamdocs.core.ui.components.beamTabPillSurface
import com.rafaelpaula.beamdocs.core.ui.layout.BeamLabelledBarLayout
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateAlpha
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The reading dock (`podglad-b-screen`, board `B-Podglad`): a capsule floating [DetailDockSideMargin]
 * from the sides and [DetailDockBottomMargin] above the navigation-bar inset, on the shell tab pill's
 * surface (`beamTabPillSurface`: `bottom-nav-container`, lifted). Around and below it the screen's own
 * background shows, down through the navigation-bar inset. The reading dock, the opening placeholder,
 * the Original dock and the editor's tool bar ([DetailEditorToolbar]) all draw it, so its geometry is
 * decided once here; the rows' height comes from [rememberDetailBottomChrome] (or the Original dock's
 * own measurement). [margins] is the floating room around it; the editor passes its own beside a
 * landscape page, and its own lower [minHeight].
 */
@Composable
internal fun DetailDockCapsule(
    rowsHeight: Dp,
    twoRows: Boolean,
    modifier: Modifier = Modifier,
    margins: PaddingValues = DetailDockMargins,
    minHeight: Dp = DetailDockMinHeight,
    content: @Composable ColumnScope.() -> Unit
) {
    BeamNavigationBarContrastOff(enabled = BeamColors.current.isDark)
    val shape = RoundedCornerShape(if (twoRows) DetailDockTwoRowRadius else DetailDockRadius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(margins),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .testTag(DetailDockCapsuleTag)
                .widthIn(max = DetailBottomRailMaxWidth)
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .beamTabPillSurface(shape)
                .padding(DetailDockPadding),
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(rowsHeight),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4),
                content = content
            )
        }
    }
}

/** The capsule's floating room: the sides and above the navigation-bar inset. */
internal val DetailDockMargins =
    PaddingValues(start = DetailDockSideMargin, end = DetailDockSideMargin, bottom = DetailDockBottomMargin)

/** What TalkBack hears from a dock action, the reading dock's and the editor's tools alike. */
internal fun Modifier.detailRailActionSemantics(spec: DetailRailActionSpec, enabled: Boolean): Modifier =
    semantics(mergeDescendants = true) {
        contentDescription = spec.contentDescription
        role = Role.Button
        spec.isSelected?.let { selected = it }
        if (!enabled) {
            disabled()
        }
    }

/**
 * The dock's ink on the capsule (scope rows 11-12): light `selection-bar-content` (the board's pale blue on
 * navy), dark `bottom-nav-content` (the dark board's ink was 1.32:1); the one emphasised action on light
 * `primary` with `on-primary`, dark on `bottom-nav-selected-container` with its content - both above 4.5:1.
 */
@Immutable
internal data class DetailDockColors(
    val content: Color,
    val emphasisContainer: Color,
    val emphasisContent: Color
)

@Composable
@ReadOnlyComposable
internal fun detailDockColors(): DetailDockColors {
    val palette = BeamColors.current
    return if (palette.isDark) {
        DetailDockColors(palette.bottomNavContent, palette.bottomNavSelectedContainer, palette.bottomNavSelectedContent)
    } else {
        DetailDockColors(palette.selectionBarContent, palette.primary, palette.onPrimary)
    }
}

/**
 * The actions, laid out in the rows [layout] allows. Every row takes an equal
 * share of the capsule, which is why the capsule's height and this layout must come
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

/**
 * One dock action: icon over label in the dock's ink, no fill of its own; the emphasised action
 * ([DetailRailActionSpec.emphasized]) on its own pill. A due date shows as a dot, the icon keeps the ink.
 */
@Composable
internal fun DetailRailAction(
    spec: DetailRailActionSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onPress: (() -> Unit)? = null,
    labelMaxLines: Int = 1
) {
    val colors = detailDockColors()
    val actionEnabled = spec.enabled && !spec.isLoading
    // A share in preparation is busy, not disabled: its pill and spinner keep full strength.
    val alpha = if (spec.enabled) 1f else BeamStateAlpha.DisabledContent
    val containerColor = if (spec.emphasized) colors.emphasisContainer.copy(alpha = alpha) else Color.Transparent
    val contentColor = (if (spec.emphasized) colors.emphasisContent else colors.content).copy(alpha = alpha)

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
        shape = RoundedCornerShape(BeamRadius.pill),
        color = containerColor,
        contentColor = contentColor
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
                    color = contentColor
                )
            } else {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = spec.icon,
                        contentDescription = null,
                        modifier = Modifier.size(DetailRailIconSize),
                        tint = contentColor
                    )
                    if (spec.showAttentionMarker && actionEnabled) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = BeamUi.space4, y = (-BeamUi.space4))
                                .size(DetailRailAttentionDotSize),
                            shape = RoundedCornerShape(BeamRadius.pill),
                            color = BeamColors.current.warning,
                            contentColor = BeamColors.current.warning
                        ) {}
                    }
                }
            }
            Spacer(Modifier.size(BeamUi.space4))
            Text(
                text = spec.label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                fontWeight = if (spec.emphasized) DetailEmphasizedLabelWeight else FontWeight.Medium,
                maxLines = labelMaxLines,
                softWrap = labelMaxLines > 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

internal const val DetailDockCapsuleTag = "detail_dock_capsule"

/** The emphasised label's weight; the dock's fit rule measures that label in it (`DetailLayoutMetrics`). */
internal val DetailEmphasizedLabelWeight = FontWeight.Bold
private const val DetailRailTwoRowChunk = 2
private val DetailRailIconSize = BeamUi.iconMd
private val DetailRailAttentionDotSize = 7.dp
