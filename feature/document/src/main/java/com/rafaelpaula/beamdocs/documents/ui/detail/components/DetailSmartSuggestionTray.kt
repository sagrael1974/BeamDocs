package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
 * short settle, so the card appears over a page that has already arrived.
 */
internal const val DetailSmartTrayRiseDelayMillis = 300

/**
 * The Smart suggestion as a card above the docked action bar, `space12` clear of
 * its surface and exactly as wide as its buttons, so card and buttons share both
 * edges. It wears the
 * PostScan `SmartReviewStrip` look, so a suggestion reads the same everywhere.
 *
 * Its room is reserved from the first frame, so the page never changes size
 * while it appears: it fades in with a short rise, once per opening. A
 * rotation shows it in place, and reduced motion shows it at once.
 *
 * Every presentation opens the same review sheet. Applying a name or folder is
 * never a direct card action, so the whole card is one button and `Review` is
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
            // Clear of the docked bar's surface, not of its buttons: the card rests on the page.
            .padding(
                start = DetailRailSideMargin,
                end = DetailRailSideMargin,
                bottom = DetailSmartTrayRailGap
            ),
        contentAlignment = Alignment.Center
    ) {
        SmartTrayCard(
            content = content,
            onReview = onReview,
            modifier = Modifier
                .widthIn(max = DetailBottomRailMaxWidth)
                .graphicsLayer {
                    alpha = rise.value
                    translationY = DetailSmartTrayRiseDistance.toPx() * (1f - rise.value)
                }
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
            .background(palette.surface)
            .border(BeamUi.borderThin, palette.borderSoft, SmartTrayShape)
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

private val SmartTrayShape = RoundedCornerShape(BeamRadius.lg)

/** Between the card and the rail shell below it. */
internal val DetailSmartTrayRailGap = BeamUi.space12

/** How far the card travels up while it fades in. */
internal val DetailSmartTrayRiseDistance = BeamUi.space8

@Composable
private fun SmartTrayMark() {
    val palette = BeamColors.current
    Box(
        modifier = Modifier
            .size(BeamUi.smartIconContainer)
            .background(palette.smartCont, RoundedCornerShape(BeamRadius.sm)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = BeamIcons.Sparkle,
            contentDescription = null,
            tint = palette.smart,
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
                color = palette.smart,
                fontWeight = FontWeight.SemiBold,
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
                    tint = palette.iconSecondary,
                    modifier = Modifier.size(BeamUi.iconSm)
                )
            }
            Text(
                text = content.value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Drawn, never ellipsized: the card itself is the button. */
@Composable
private fun SmartTrayReviewLabel() {
    Text(
        text = stringResource(R.string.smart_row_action_review),
        style = MaterialTheme.typography.labelLarge,
        color = BeamColors.current.smart,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.padding(horizontal = BeamUi.space8)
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
