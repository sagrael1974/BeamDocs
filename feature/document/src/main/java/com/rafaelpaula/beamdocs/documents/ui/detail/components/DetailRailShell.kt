package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.layout.BeamLabelledBarLayout
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The dock's shell: the bordered surface the detail actions sit in, raised by a
 * shadow in the dark theme only.
 *
 * The live rail and the opening placeholder both draw it, so its geometry and
 * colours are decided once here. Only the height differs between them, and that
 * comes from [rememberDetailBottomChrome] on both sides.
 */
@Composable
internal fun DetailRailShell(
    height: Dp,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = BeamColors.current
    val shellShape = RoundedCornerShape(BeamUi.bottomNavShellRadius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = BeamUi.space16,
                top = BeamUi.space8,
                end = BeamUi.space16,
                bottom = BeamUi.space12
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = DetailBottomRailMaxWidth)
                .height(height)
                // Light: the surface and its hairline carry the edge on their own; a cast
                // shadow read as a second frame under the tools. Dark keeps its finish.
                .then(
                    if (palette.isDark) {
                        Modifier.shadow(BeamElevation.raised, shellShape, clip = false)
                    } else {
                        Modifier
                    }
                )
                .background(
                    if (palette.isDark) {
                        palette.bottomNavContainer.copy(alpha = 0.86f)
                    } else {
                        palette.bottomNavContainer
                    },
                    shellShape
                )
                .border(
                    width = BeamUi.borderHairline,
                    color = palette.bottomNavBorder.copy(alpha = if (palette.isDark) 0.56f else 0.86f),
                    shape = shellShape
                )
                .padding(horizontal = BeamUi.space6),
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
    val containerColor = Color.Transparent
    val iconColor = when {
        !actionEnabled -> stateLayer.disabledContent
        spec.showAttentionMarker -> palette.warning
        else -> palette.bottomNavContent
    }
    val textColor = when {
        !actionEnabled -> stateLayer.disabledContent
        else -> palette.bottomNavContent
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
            .semantics(mergeDescendants = true) {
                this.contentDescription = spec.contentDescription
                role = Role.Button
                if (!actionEnabled) {
                    disabled()
                }
        },
        enabled = actionEnabled,
        shape = RoundedCornerShape(BeamRadius.md),
        color = containerColor,
        contentColor = textColor,
        border = null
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

/** The four rail labels, in rail order. */
@Composable
internal fun detailRailActionLabels(): List<String> = listOf(
    stringResource(R.string.post_scan_action_share),
    stringResource(R.string.sign_document_action_short),
    stringResource(R.string.post_scan_action_add_reminder),
    stringResource(R.string.post_scan_action_more)
)

/**
 * Measured label widths the fit policy compares against the room a column has,
 * so a long translation reflows the dock instead of truncating it.
 */
@Composable
internal fun rememberDetailRailLabelWidths(actionLabels: List<String>): List<Dp> {
    val density = LocalDensity.current
    val actionLabelStyle = MaterialTheme.typography.labelMedium
    val textMeasurer = rememberTextMeasurer()
    return remember(actionLabels, density, actionLabelStyle) {
        actionLabels.map { label ->
            with(density) {
                textMeasurer.measure(
                    text = AnnotatedString(label),
                    style = actionLabelStyle,
                    maxLines = 1,
                    softWrap = false
                ).size.width.toDp() + BeamUi.space8
            }
        }
    }
}

private const val DetailRailTwoRowChunk = 2
private val DetailRailIconSize = BeamUi.iconMd
private val DetailRailAttentionDotSize = 7.dp
