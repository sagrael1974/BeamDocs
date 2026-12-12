package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamReviewMetrics
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateAlpha
import com.rafaelpaula.beamdocs.core.ui.theme.BeamType
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * Save and Discard of the post-scan review (`postscan-b-screen`, board rows 10-11, B1, B4): Discard
 * an outlined pill at its own width, Save a filled pill taking the rest of the row. They share one
 * row while both whole buttons fit and the font-scale policy does not stack them
 * ([postScanBarLayoutFor]); otherwise a full-width stack, Save above Discard.
 */
@Composable
internal fun SaveActions(
    isNameValid: Boolean,
    isSaving: Boolean = false,
    onSave: () -> Unit,
    onDiscard: () -> Unit
) {
    val widths = rememberPostScanBarWidths()
    val density = LocalDensity.current
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val policy = BeamUi.adaptivePolicyFor(width = maxWidth, fontScale = density.fontScale)
        val layout = postScanBarLayoutFor(
            discardWidth = widths.discard,
            saveWidth = widths.save,
            saveBusyWidth = widths.saveBusy,
            rowWidth = constraints.maxWidth,
            gap = with(density) { PostScanBarRowGap.roundToPx() },
            policyStacksActions = policy.useStackedActionCta
        )
        when (layout) {
            PostScanBarLayout.Stack -> Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(PostScanBarStackGap)
            ) {
                SaveButton(isNameValid, isSaving, onSave, Modifier.fillMaxWidth())
                DiscardButton(isSaving, onDiscard, Modifier.fillMaxWidth())
            }

            is PostScanBarLayout.Row -> Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PostScanBarRowGap),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DiscardButton(
                    isSaving = isSaving,
                    onDiscard = onDiscard,
                    modifier = Modifier.width(with(density) { layout.discardWidth.toDp() })
                )
                SaveButton(isNameValid, isSaving, onSave, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DiscardButton(
    isSaving: Boolean,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val enabled = !isSaving
    OutlinedButton(
        onClick = onDiscard,
        enabled = enabled,
        shape = PostScanBarPillShape,
        // B1: the board's own border is under 3:1, so the outline is `outline-strong`.
        border = BorderStroke(
            width = BeamUi.borderThin,
            color = if (enabled) palette.outlineStrong else palette.outlineStrong.copy(alpha = BeamStateAlpha.DisabledContent)
        ),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.error),
        contentPadding = PostScanBarPillPadding,
        modifier = modifier
            .heightIn(min = BeamReviewMetrics.actionMinHeight)
            .testTag(PostScanReviewTestTags.DiscardAction)
    ) {
        PostScanBarActionContent(
            icon = BeamIcons.Delete,
            label = stringResource(R.string.post_scan_action_discard),
            style = MaterialTheme.typography.titleSmall
        )
    }
}

@Composable
private fun SaveButton(
    isNameValid: Boolean,
    isSaving: Boolean,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    Button(
        onClick = onSave,
        enabled = isNameValid && !isSaving,
        shape = PostScanBarPillShape,
        colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = palette.onPrimary),
        contentPadding = PostScanBarPillPadding,
        modifier = modifier
            .heightIn(min = BeamReviewMetrics.actionMinHeight)
            .testTag(PostScanReviewTestTags.SaveAction)
    ) {
        PostScanBarActionContent(
            icon = BeamIcons.Check,
            label = stringResource(if (isSaving) R.string.saving else R.string.post_scan_save),
            style = BeamType.primaryActionLabel
        )
    }
}

/** Icon, gap, label: the parts [rememberPostScanBarWidths] adds up, in the same order. */
@Composable
private fun PostScanBarActionContent(icon: ImageVector, label: String, style: TextStyle) {
    Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(PostScanBarIcon))
    Spacer(Modifier.width(BeamReviewMetrics.actionIconGap))
    Text(
        text = label,
        style = style,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center
    )
}

/** Where the post-scan bar's two actions go (B4). */
internal sealed interface PostScanBarLayout {
    /** One row: Discard at its whole width [discardWidth] (px), Save takes the rest. */
    data class Row(val discardWidth: Int) : PostScanBarLayout

    /** A full-width stack, Save above Discard. */
    data object Stack : PostScanBarLayout
}

/**
 * B4: one row while the whole measured buttons - label, icon and padding, Save also with its busy
 * label so the row does not flip to a stack while saving - fit [rowWidth] with [gap] between them,
 * and today's font-scale policy ([policyStacksActions], `BeamUi.adaptivePolicyFor`) does not force
 * a stack. All widths in px. Detail keeps its own equal-column rule (`beamLabelledBarLayoutFor`).
 */
internal fun postScanBarLayoutFor(
    discardWidth: Int,
    saveWidth: Int,
    saveBusyWidth: Int,
    rowWidth: Int,
    gap: Int,
    policyStacksActions: Boolean
): PostScanBarLayout {
    if (policyStacksActions) return PostScanBarLayout.Stack
    val save = maxOf(saveWidth, saveBusyWidth)
    return if (discardWidth + gap + save <= rowWidth) PostScanBarLayout.Row(discardWidth) else PostScanBarLayout.Stack
}

private data class PostScanBarWidths(val discard: Int, val save: Int, val saveBusy: Int)

/**
 * The whole buttons' widths in px, as they draw: padding on both sides, icon, gap and the label on
 * one line. Each part is rounded the way layout rounds it, so a row the rule accepts fits exactly.
 */
@Composable
private fun rememberPostScanBarWidths(): PostScanBarWidths {
    val density = LocalDensity.current
    val discardStyle = MaterialTheme.typography.titleSmall
    val saveStyle = BeamType.primaryActionLabel
    val discard = stringResource(R.string.post_scan_action_discard)
    val save = stringResource(R.string.post_scan_save)
    val saving = stringResource(R.string.saving)
    val textMeasurer = rememberTextMeasurer()
    return remember(discard, save, saving, density, discardStyle, saveStyle) {
        val chrome = with(density) {
            BeamReviewMetrics.actionHorizontalPadding.roundToPx() * 2 +
                PostScanBarIcon.roundToPx() + BeamReviewMetrics.actionIconGap.roundToPx()
        }
        fun widthOf(label: String, style: TextStyle): Int = chrome + textMeasurer.measure(
            text = AnnotatedString(label),
            style = style,
            maxLines = 1,
            softWrap = false
        ).size.width
        PostScanBarWidths(
            discard = widthOf(discard, discardStyle),
            save = widthOf(save, saveStyle),
            saveBusy = widthOf(saving, saveStyle)
        )
    }
}

private val PostScanBarIcon = BeamUi.iconMd
private val PostScanBarRowGap = BeamUi.space10
private val PostScanBarStackGap = BeamUi.space12
private val PostScanBarPillShape = RoundedCornerShape(BeamRadius.pill)
private val PostScanBarPillPadding = PaddingValues(
    horizontal = BeamReviewMetrics.actionHorizontalPadding,
    vertical = BeamUi.space8
)
