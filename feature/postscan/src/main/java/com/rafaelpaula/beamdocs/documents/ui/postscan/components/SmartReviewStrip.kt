package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.intelligence.AnalysisSummaryUiModel
import com.rafaelpaula.beamdocs.documents.ui.intelligence.SmartNamePrivacyUiState

/**
 * One trailing action a [SmartStrip] can carry: a label plus its click.
 */
internal data class SmartStripAction(
    val label: String,
    val onClick: () -> Unit
)

/**
 * Shared low strip for the PostScan Smart family.
 *
 * One icon slot, a label + value column capped at two lines total, and at most
 * one trailing action. The whole strip is optionally tappable (e.g. to open the
 * details sheet); the trailing action is a separate, safe control. At very large
 * font scale the action drops below the text instead of squeezing it.
 */
@Composable
internal fun SmartStrip(
    icon: ImageVector,
    label: String,
    value: String,
    action: SmartStripAction?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val palette = postScanPalette()
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val policy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        val stackAction = policy.useStackedActionCta

        Surface(
            modifier = Modifier.fillMaxWidth(),
            onClick = onClick ?: {},
            enabled = onClick != null,
            color = palette.secondaryCont,
            shape = RoundedCornerShape(BeamRadius.lg),
            border = BorderStroke(BeamUi.borderThin, palette.smartSuggestionBorder)
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = BeamUi.space12,
                    vertical = BeamUi.space8
                ),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = if (stackAction) 0.dp else BeamUi.minTouchTarget),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
                ) {
                    Surface(
                        color = palette.secondary,
                        shape = RoundedCornerShape(BeamRadius.sm),
                        modifier = Modifier.size(BeamUi.smartIconContainer)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = palette.onSecondary,
                                modifier = Modifier.size(BeamUi.iconSm)
                            )
                        }
                    }

                    SmartStripText(
                        label = label,
                        value = value,
                        labelColor = palette.onSecondaryCont,
                        valueColor = palette.text,
                        modifier = Modifier.weight(1f)
                    )

                    if (!stackAction && action != null) {
                        SmartStripActionButton(action = action, fillWidth = false)
                    }
                }

                if (stackAction && action != null) {
                    SmartStripActionButton(action = action, fillWidth = true)
                }
            }
        }
    }
}

@Composable
private fun SmartStripText(
    label: String,
    value: String,
    labelColor: androidx.compose.ui.graphics.Color,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SmartStripActionButton(
    action: SmartStripAction,
    fillWidth: Boolean
) {
    val palette = postScanPalette()
    Surface(
        onClick = action.onClick,
        color = palette.secondary,
        shape = RoundedCornerShape(BeamRadius.pill),
        modifier = Modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .heightIn(min = BeamUi.minTouchTarget)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = BeamUi.space12,
                vertical = BeamUi.space8
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = action.label,
                style = MaterialTheme.typography.labelLarge,
                color = palette.onSecondary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Compact review strip: replaces the tall Smart hint card. Shows the strongest
 * available suggestion in two lines and offers a single, safe action.
 */
@Composable
internal fun SmartReviewStrip(
    ocrStatus: OcrStatus,
    suggestedName: String?,
    learnedTitleProposal: String?,
    proposedFolderName: String?,
    categoryLabelRes: Int?,
    analysisSummary: AnalysisSummaryUiModel?,
    namePrivacyState: SmartNamePrivacyUiState?,
    canCreateSuggestedFolder: Boolean,
    onApplyName: () -> Unit,
    onApplyLearnedTitle: () -> Unit,
    onCreateSuggestedFolder: () -> Unit
) {
    val ocrReady = ocrStatus == OcrStatus.DONE
    val ocrInProgress = ocrStatus == OcrStatus.PENDING || ocrStatus == OcrStatus.PROCESSING
    val recognizedText = analysisSummary?.parts?.joinToString(" · ")
        ?: categoryLabelRes?.takeIf { ocrReady }?.let { stringResource(it) }
    val keptPrivate = namePrivacyState == SmartNamePrivacyUiState.KeptPrivate
    val folderText = proposedFolderName
        ?: categoryLabelRes?.takeIf { ocrReady }?.let { stringResource(it) }

    val action: SmartStripAction? = when {
        ocrReady && learnedTitleProposal != null -> SmartStripAction(
            label = stringResource(R.string.learned_title_use_name),
            onClick = onApplyLearnedTitle
        )
        ocrReady && suggestedName != null -> SmartStripAction(
            label = stringResource(R.string.smart_apply),
            onClick = onApplyName
        )
        ocrReady && canCreateSuggestedFolder && proposedFolderName != null -> SmartStripAction(
            label = stringResource(R.string.smart_create_folder),
            onClick = onCreateSuggestedFolder
        )
        else -> null
    }

    val shouldShow = ocrInProgress ||
        keptPrivate ||
        recognizedText != null ||
        suggestedName != null ||
        learnedTitleProposal != null ||
        folderText != null
    if (!shouldShow) return

    val label = if (ocrInProgress) {
        stringResource(R.string.smart_analyzing_title)
    } else {
        stringResource(R.string.smart_postscan_title)
    }
    val value = when {
        ocrInProgress -> stringResource(R.string.smart_analyzing_body)
        keptPrivate -> stringResource(R.string.smart_name_kept_private)
        else -> learnedTitleProposal ?: suggestedName ?: recognizedText ?: folderText ?: return
    }

    SmartStrip(
        icon = BeamIcons.Sparkle,
        label = label,
        value = value,
        action = action
    )
}

/**
 * Undo strip shown after a Smart auto-prefill. Tapping the strip opens the
 * details sheet; the trailing action reverts the auto-filled fields.
 */
@Composable
internal fun SmartAutoPrefillStrip(
    summary: String,
    onClick: () -> Unit,
    onUndo: () -> Unit
) {
    SmartStrip(
        icon = BeamIcons.Sparkle,
        label = stringResource(R.string.smart_auto_prefill_title),
        value = summary,
        action = SmartStripAction(
            label = stringResource(R.string.smart_prefill_undo),
            onClick = onUndo
        ),
        onClick = onClick
    )
}
