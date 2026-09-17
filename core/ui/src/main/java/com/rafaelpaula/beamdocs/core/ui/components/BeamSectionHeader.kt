package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
fun BeamSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null,
    titleStyle: TextStyle = BeamType.sectionHeader,
    titleColor: Color = BeamColors.current.primary,
    titleFontWeight: FontWeight? = null,
    showActionChevron: Boolean = false
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val policy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        val action = actionText?.takeIf { onActionClick != null }
        val measurer = rememberTextMeasurer()
        val density = LocalDensity.current
        val titleWidthPx = measurer.measure(
            text = title,
            style = titleStyle.merge(TextStyle(fontWeight = titleFontWeight)),
            maxLines = 1,
            softWrap = false
        ).size.width
        val actionWidthPx = if (action == null) {
            0
        } else {
            val labelWidthPx = measurer.measure(
                text = action,
                style = BeamType.buttonLabel,
                maxLines = 1,
                softWrap = false
            ).size.width
            with(density) {
                val chevronPx = if (showActionChevron) (BeamUi.space4 + BeamUi.iconSm).roundToPx() else 0
                maxOf(
                    labelWidthPx + chevronPx + (BeamUi.space8 * 2).roundToPx(),
                    BeamUi.minTouchTarget.roundToPx()
                )
            }
        }
        val fitsOneRow = sectionHeaderFitsOneRow(
            titleWidthPx = titleWidthPx,
            actionWidthPx = actionWidthPx,
            availableWidthPx = constraints.maxWidth
        )
        val shouldStack = (action != null && policy.useLargeTextRows) || !fitsOneRow

        if (shouldStack) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                BeamSectionTitle(
                    title = title,
                    // The title moved to its own line because it did not fit, so it may wrap once.
                    maxLines = policy.titleMaxLines.coerceAtLeast(2),
                    style = titleStyle,
                    color = titleColor,
                    fontWeight = titleFontWeight
                )
                BeamSectionAction(
                    actionText = actionText,
                    onActionClick = onActionClick,
                    showChevron = showActionChevron
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BeamSectionTitle(
                    title = title,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    style = titleStyle,
                    color = titleColor,
                    fontWeight = titleFontWeight
                )
                BeamSectionAction(
                    actionText = actionText,
                    onActionClick = onActionClick,
                    showChevron = showActionChevron
                )
            }
        }
    }
}

@Composable
private fun BeamSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    maxLines: Int,
    style: TextStyle,
    color: Color,
    fontWeight: FontWeight?
) {
    Text(
        text = title,
        modifier = modifier,
        style = style,
        fontWeight = fontWeight,
        color = color,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis
    )
}

/**
 * Title and action share one row only when both fit at their single-line widths; otherwise the
 * header stacks them, so the title is never cut to its first word beside the action.
 */
internal fun sectionHeaderFitsOneRow(
    titleWidthPx: Int,
    actionWidthPx: Int,
    availableWidthPx: Int
): Boolean = titleWidthPx + actionWidthPx <= availableWidthPx

@Composable
private fun BeamSectionAction(
    actionText: String?,
    onActionClick: (() -> Unit)?,
    showChevron: Boolean
) {
    if (actionText == null || onActionClick == null) return
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = BeamUi.minTouchTarget, minWidth = BeamUi.minTouchTarget)
            .clickable { onActionClick() }
            .padding(horizontal = BeamUi.space8),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = actionText,
                style = BeamType.buttonLabel,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Clip
            )
            if (showChevron) {
                Spacer(Modifier.width(BeamUi.space4))
                Icon(
                    imageVector = BeamIcons.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
            }
        }
    }
}
