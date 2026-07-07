package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamBrandTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BeamRootHeader(
    documentCountLabel: String?,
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
                        visible = documentCountLabel != null,
                        enter = fadeIn(BeamMotion.standard()) + expandVertically(BeamMotion.standard()),
                        exit = fadeOut(BeamMotion.fast()) + shrinkVertically(BeamMotion.fast())
                    ) {
                        HomeCountBadge(label = documentCountLabel.orEmpty())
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
fun BeamDocsWordmark(modifier: Modifier = Modifier) {
    Text(
        modifier = modifier,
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
}

@Composable
private fun HomeCountBadge(label: String) {
    val palette = BeamColors.current
    val shape = RoundedCornerShape(BeamRadius.pill)
    Surface(
        modifier = Modifier.heightIn(min = BeamUi.space24),
        shape = shape,
        color = palette.surfaceRaised,
        contentColor = palette.textSub,
        border = BorderStroke(BeamUi.borderThin, palette.borderSoft)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space4),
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
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    scrolled: Boolean = false,
    action: (@Composable () -> Unit)? = null
) {
    BeamTopLevelHeader(
        titleContent = {
            Text(
                text = title,
                style = BeamScreenTitleStyle.copy(fontWeight = FontWeight.Bold),
                color = BeamColors.current.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        modifier = modifier,
        subtitle = subtitle,
        scrolled = scrolled,
        action = action
    )
}

@Composable
fun BeamTopLevelHeader(
    titleContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    scrolled: Boolean = false,
    action: (@Composable () -> Unit)? = null
) {
    val palette = BeamColors.current
    val containerColor by animateColorAsState(
        targetValue = if (scrolled) palette.surface else MaterialTheme.colorScheme.background,
        animationSpec = tween(durationMillis = BeamMotion.durationColor),
        label = "beam_top_level_header_container"
    )
    val dividerColor = palette.borderSoft.copy(alpha = if (scrolled) 1f else 0f)
    val headerHeight = if (subtitle == null) 72.dp else 92.dp

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(headerHeight)
            .drawBehind {
                drawLine(
                    color = dividerColor,
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = BeamUi.borderHairline.toPx()
                )
            },
        color = containerColor,
        contentColor = palette.text,
        shadowElevation = if (scrolled) BeamElevation.raised else BeamElevation.none
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(headerHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = if (action == null) 0.dp else BeamUi.space12)
                    .semantics(mergeDescendants = true) { heading() }
            ) {
                titleContent()
                if (subtitle != null) {
                    Spacer(Modifier.size(BeamUi.space4))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = palette.textSub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (action != null) {
                Row(
                    modifier = Modifier.widthIn(min = BeamUi.minTouchTarget),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    action()
                }
            }
        }
    }
}
