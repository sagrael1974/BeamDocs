package com.rafaelpaula.beamdocs.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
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
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRootControls
import com.rafaelpaula.beamdocs.core.ui.theme.BeamScreenTitleStyle
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.isBDesignProvided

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
                // Redesign B reads its own 40 sp title; Quiet Professional keeps the bold style.
                style = if (isBDesignProvided()) {
                    BeamType.screenTitle
                } else {
                    BeamScreenTitleStyle.copy(fontWeight = FontWeight.Bold)
                },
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
        val titleColumn: @Composable (Modifier) -> Unit = { columnModifier ->
            Column(
                modifier = columnModifier.semantics(mergeDescendants = true) { heading() }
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
        }
        if (action != null && isBDesignProvided()) {
            BeamReflowHeaderRow(
                title = { titleColumn(Modifier) },
                action = action,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = headerHeight)
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = headerHeight),
                verticalAlignment = Alignment.CenterVertically
            ) {
                titleColumn(
                    if (action == null) {
                        // Redesign B starts the title where the reflow row does (Dokumenty); Quiet Professional is unchanged.
                        if (isBDesignProvided()) {
                            Modifier.weight(1f).padding(start = BeamRootControls.pageTextInset)
                        } else {
                            Modifier.weight(1f)
                        }
                    } else {
                        Modifier
                            .weight(1f)
                            .padding(end = BeamUi.space12)
                    }
                )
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
}

/**
 * The Redesign B header row: the title and the actions on one line when the title's natural
 * single-line width, [BeamRootControls.headerGap] and the actions fit the row, otherwise the title
 * takes the row and the actions sit start-aligned [BeamRootControls.headerReflowGap] under it. The
 * title stays one node: its natural width is read through intrinsics, not a hidden copy, and it
 * ellipsizes only when it is wider than the whole row. The row starts [BeamRootControls.pageTextInset]
 * inside the controls' edge.
 */
@Composable
private fun BeamReflowHeaderRow(
    title: @Composable () -> Unit,
    action: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    Layout(
        content = {
            Box { title() }
            Box { action() }
        },
        modifier = modifier.padding(start = BeamRootControls.pageTextInset)
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val actions = measurables[1].measure(Constraints(maxWidth = width))
        // No visible actions: no gap, no reflow, the title owns the row.
        val gap = if (actions.width == 0) 0 else BeamRootControls.headerGap.roundToPx()
        val below = BeamRootControls.headerReflowGap.roundToPx()
        val natural = measurables[0].maxIntrinsicWidth(Constraints.Infinity)
        val sameLine = actions.width == 0 || natural + gap + actions.width <= width
        val titleMax = if (sameLine) width - gap - actions.width else width
        val titlePlaceable = measurables[0].measure(Constraints(maxWidth = titleMax.coerceAtLeast(0)))
        val content = if (sameLine) {
            maxOf(titlePlaceable.height, actions.height)
        } else {
            titlePlaceable.height + below + actions.height
        }
        val height = maxOf(content, constraints.minHeight)
        layout(width, height) {
            if (sameLine) {
                titlePlaceable.placeRelative(0, (height - titlePlaceable.height) / 2)
                actions.placeRelative(width - actions.width, (height - actions.height) / 2)
            } else {
                val top = (height - content) / 2
                titlePlaceable.placeRelative(0, top)
                actions.placeRelative(0, top + titlePlaceable.height + below)
            }
        }
    }
}
