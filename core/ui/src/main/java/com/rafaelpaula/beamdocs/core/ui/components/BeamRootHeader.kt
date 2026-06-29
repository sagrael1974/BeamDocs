package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamBrandTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamSurface
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BeamRootHeader(
    summary: String?,
    modifier: Modifier = Modifier,
    sectionTitle: String? = null,
    sectionSummary: String? = null,
    actions: @Composable () -> Unit = {}
) {
    val palette = BeamColors.current
    val dividerColor = palette.borderSoft
    Column(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                drawLine(
                    color = dividerColor,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = BeamUi.borderHairline.toPx()
                )
            }
            .padding(bottom = BeamUi.space12),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        Row(
            modifier = Modifier.heightIn(min = BeamUi.minTouchTarget),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space8),
                    verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
                ) {
                    Text(
                        text = buildAnnotatedString {
                            append("Beam")
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                                append("Docs")
                            }
                        },
                        style = BeamBrandTitleStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    AnimatedVisibility(
                        visible = summary != null,
                        enter = fadeIn(tween(250)) + expandVertically(tween(250)),
                        exit = fadeOut(tween(150)) + shrinkVertically(tween(150))
                    ) {
                        HomeCountBadge(label = summary.orEmpty())
                    }
                }
            }
            actions()
        }

        if (sectionTitle != null) {
            Column {
                Text(
                    text = sectionTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (sectionSummary != null) {
                    Text(
                        text = sectionSummary,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeCountBadge(label: String) {
    Surface(
        shape = RoundedCornerShape(BeamRadius.pill),
        color = BeamSurface.surfaceRaised,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(BeamUi.borderThin, BeamColors.current.borderSoft)
    ) {
        Text(
            text = label,
            modifier = Modifier
                .heightIn(min = BeamUi.space24)
                .padding(horizontal = BeamUi.space12, vertical = BeamUi.space4),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun BeamTopLevelHeader(
    title: String,
    summary: String?,
    modifier: Modifier = Modifier,
    actionsTopPadding: Dp = 0.dp,
    actions: @Composable () -> Unit = {}
) {
    val palette = BeamColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = BeamUi.minTouchTarget),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = BeamScreenTitleStyle.copy(fontWeight = FontWeight.Bold),
                color = palette.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (summary != null) {
                Spacer(Modifier.size(BeamUi.space4))
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Clip
                )
            }
        }
        Row(modifier = Modifier.padding(top = actionsTopPadding)) {
            actions()
        }
    }
}
