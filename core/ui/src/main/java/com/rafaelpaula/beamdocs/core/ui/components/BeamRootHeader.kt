package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.graphics.Color
import com.rafaelpaula.beamdocs.core.ui.theme.BeamBrandTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
fun BeamDocsWordmark(
    modifier: Modifier = Modifier,
    style: TextStyle = BeamBrandTitleStyle,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    Text(
        modifier = modifier,
        text = buildAnnotatedString {
            append("Beam")
            withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
                append("Docs")
            }
        },
        style = style,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

/**
 * The frame of every top-level destination header (Start, Foldery, Favorites,
 * Settings): below the status bar, [BeamUi.space8] from it, on the page
 * background. One owner, so switching tabs never moves the header. The status bar is read
 * ignoring its visibility ([stableStatusBarsPadding]), so a bar hidden by an activity on top never
 * resizes the header.
 */
@Composable
fun BeamTopLevelHeaderFrame(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = modifier
            .stableStatusBarsPadding()
            .padding(top = BeamUi.space8),
        color = MaterialTheme.colorScheme.background,
        content = content
    )
}

@Composable
fun BeamTopLevelHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleContent: (@Composable () -> Unit)? = null,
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
        subtitleContent = subtitleContent,
        scrolled = scrolled,
        action = action
    )
}

@Composable
fun BeamTopLevelHeader(
    titleContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleContent: (@Composable () -> Unit)? = null,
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
    val hasSubtitle = subtitle != null || subtitleContent != null
    val headerHeight = if (hasSubtitle) {
        BeamUi.topLevelHeaderWithSubtitleMinHeight
    } else {
        BeamUi.topLevelHeaderMinHeight
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = headerHeight)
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
                .heightIn(min = headerHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = (if (action == null) {
                    Modifier.weight(1f)
                } else {
                    Modifier
                        .weight(1f)
                        .padding(end = BeamUi.space12)
                })
                    .semantics(mergeDescendants = true) { heading() }
            ) {
                titleContent()
                if (hasSubtitle) {
                    Spacer(Modifier.size(BeamUi.space4))
                    if (subtitleContent != null) {
                        subtitleContent()
                    } else if (subtitle != null) {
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
