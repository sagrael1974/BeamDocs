package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamMotion
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.rememberBeamReducedMotionEnabled
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartPresentation

internal const val DetailSmartTrayTestTag = "detail_smart_tray"

/**
 * Waits out the Detail entry (a 180 ms fade in the app's navigation) plus a
 * short settle, so the tray rises over a page that has already arrived.
 */
internal const val DetailSmartTrayRiseDelayMillis = 300

/**
 * The Smart suggestion as a tray that rises out of the action rail's top edge.
 *
 * Its room is reserved from the first frame, so the page never changes size
 * while it moves: only the tray travels, clipped at the rail. It starts where
 * the shell's corner arc ends, so it meets a straight edge. It rises once per
 * opening; a rotation shows it in place, and reduced motion skips the rise.
 *
 * Every presentation opens the same review sheet. Applying a name or folder is
 * never a direct tray action, so the whole tray is one button and `Review` is
 * drawn, not a second target.
 */
@Composable
internal fun DetailSmartSuggestionTray(
    documentId: Long,
    presentation: SmartPresentation,
    onReview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val content = smartTrayContent(presentation) ?: return
    val reducedMotion = rememberBeamReducedMotionEnabled()
    var risen by rememberSaveable(documentId) { mutableStateOf(false) }
    val rise = remember(documentId) { Animatable(if (risen) 1f else 0f) }
    LaunchedEffect(documentId, reducedMotion) {
        if (rise.value < 1f) {
            if (reducedMotion) {
                rise.snapTo(1f)
            } else {
                // The wait is part of the animation, not a coroutine delay: it runs
                // on frames, so anything that waits for the UI to settle waits for it.
                rise.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = BeamMotion.durationStandard,
                        delayMillis = DetailSmartTrayRiseDelayMillis,
                        easing = BeamMotion.easingEmphasized
                    )
                )
            }
        }
        risen = true
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = DetailRailSideMargin + BeamUi.bottomNavShellRadius)
            // Down onto the shell itself: the rail's top margin is empty room.
            .offset(y = DetailRailTopMargin)
            .clipToBounds(),
        contentAlignment = Alignment.BottomCenter
    ) {
        SmartTrayCard(
            content = content,
            onReview = onReview,
            modifier = Modifier
                .widthIn(max = DetailBottomRailMaxWidth - BeamUi.bottomNavShellRadius * 2)
                .graphicsLayer { translationY = size.height * (1f - rise.value) }
        )
    }
}

@Composable
private fun SmartTrayCard(
    content: SmartTrayContent,
    onReview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val stacked = LocalDensity.current.fontScale >= SmartTrayStackedFontScale
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(DetailSmartTrayTestTag)
            .clip(SmartTrayShape)
            .background(palette.secondaryCont)
            .clickable(
                onClickLabel = stringResource(R.string.smart_row_open_review),
                role = Role.Button,
                onClick = onReview
            )
            .padding(horizontal = BeamUi.space12, vertical = BeamUi.space10),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = BeamUi.minTouchTarget),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            SmartTrayMark()
            SmartTrayText(content = content, modifier = Modifier.weight(1f))
            if (!stacked) SmartTrayReviewLabel()
        }
        if (stacked) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                SmartTrayReviewLabel()
            }
        }
    }
}

/** Above this font scale `Review` drops under the text instead of squeezing it. */
private const val SmartTrayStackedFontScale = 1.5f

private val SmartTrayShape = RoundedCornerShape(topStart = BeamRadius.lg, topEnd = BeamRadius.lg)

@Composable
private fun SmartTrayMark() {
    val palette = BeamColors.current
    Box(
        modifier = Modifier
            .size(BeamUi.smartIconContainer)
            .background(palette.surface, RoundedCornerShape(BeamRadius.sm)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = BeamIcons.Sparkle,
            contentDescription = null,
            tint = palette.secondary,
            modifier = Modifier.size(BeamUi.iconSm)
        )
    }
}

@Composable
private fun SmartTrayText(content: SmartTrayContent, modifier: Modifier = Modifier) {
    val palette = BeamColors.current
    Column(modifier = modifier) {
        if (content.label != null) {
            Text(
                text = content.label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.onSecondaryCont,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space4)
        ) {
            if (content.valueIcon != null) {
                Icon(
                    imageVector = content.valueIcon,
                    contentDescription = null,
                    tint = palette.onSecondaryCont,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
            }
            Text(
                text = content.value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.onSecondaryCont,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Drawn, never ellipsized: the tray itself is the button. */
@Composable
private fun SmartTrayReviewLabel() {
    val palette = BeamColors.current
    Text(
        text = stringResource(R.string.smart_row_action_review),
        style = MaterialTheme.typography.labelLarge,
        color = palette.onSecondary,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .background(palette.secondary, CircleShape)
            .padding(horizontal = BeamUi.space12, vertical = BeamUi.space6)
    )
}

private class SmartTrayContent(
    val label: String?,
    val value: String,
    val valueIcon: ImageVector?
)

@Composable
private fun smartTrayContent(presentation: SmartPresentation): SmartTrayContent? = when (presentation) {
    is SmartPresentation.ApplyName -> SmartTrayContent(
        label = stringResource(R.string.smart_row_suggested_name),
        value = presentation.name,
        valueIcon = null
    )

    is SmartPresentation.ApplyFolder -> SmartTrayContent(
        label = stringResource(R.string.smart_row_suggested_folder),
        value = presentation.folderName,
        valueIcon = BeamIcons.Folder
    )

    SmartPresentation.ReviewCombined -> SmartTrayContent(
        label = null,
        value = stringResource(R.string.smart_row_suggestions_found),
        valueIcon = null
    )

    SmartPresentation.ReviewMedium -> SmartTrayContent(
        label = null,
        value = stringResource(R.string.smart_row_suggestion_to_review),
        valueIcon = null
    )

    SmartPresentation.None -> null
}
