package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.intelligence.AnalysisSummaryUiModel

@Composable
internal fun SmartHintRow(
    isPro: Boolean,
    ocrStatus: OcrStatus,
    suggestedName: String?,
    proposedFolderName: String?,
    categoryLabelRes: Int?,
    analysisSummary: AnalysisSummaryUiModel?,
    canUndoAutoPrefill: Boolean,
    autoPrefilledFolder: Boolean,
    canCreateSuggestedFolder: Boolean,
    onUndoAutoPrefill: () -> Unit,
    onApplyManual: () -> Unit,
    onCreateSuggestedFolder: () -> Unit
) {
    val ocrReady = ocrStatus == OcrStatus.DONE
    val recognizedText = analysisSummary?.let { summary ->
        stringResource(summary.prefixRes) + ": " + summary.parts.joinToString(" / ")
    } ?: categoryLabelRes?.let { stringResource(it) }

    val folderText = proposedFolderName
        ?: categoryLabelRes?.takeIf { isPro && ocrReady }?.let { stringResource(it) }
    val shouldShowCard = recognizedText != null ||
        suggestedName != null ||
        folderText != null ||
        (!isPro && ocrReady && categoryLabelRes != null)

    if (!shouldShowCard) return

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f),
        shape = RoundedCornerShape(BeamRadius.lg)
    ) {
        Column(
            modifier = Modifier.padding(BeamUi.space16),
            verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(BeamUi.iconMd)
                )
                Spacer(Modifier.width(BeamUi.space8))
                Text(
                    text = stringResource(R.string.smart_postscan_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (canUndoAutoPrefill) {
                Text(
                    text = stringResource(
                        if (autoPrefilledFolder) {
                            R.string.smart_auto_prefill_body
                        } else {
                            R.string.smart_auto_prefill_name_body
                        }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (!isPro && ocrReady && categoryLabelRes != null) {
                Text(
                    text = stringResource(R.string.smart_free_hint, stringResource(categoryLabelRes)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            recognizedText?.let {
                SmartSuggestionRow(
                    label = stringResource(R.string.smart_recognized),
                    value = it
                )
            }
            suggestedName?.let {
                SmartSuggestionRow(
                    label = stringResource(R.string.smart_suggested_name),
                    value = it
                )
            }
            folderText?.let {
                SmartSuggestionRow(
                    label = stringResource(R.string.smart_proposed_folder),
                    value = it
                )
            }

            val showApply = isPro && ocrReady && suggestedName != null && !canUndoAutoPrefill
            val showCreateFolder = isPro && ocrReady && canCreateSuggestedFolder && proposedFolderName != null
            if (canUndoAutoPrefill || showApply || showCreateFolder) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    if (canUndoAutoPrefill) {
                        SmartTextAction(
                            label = stringResource(R.string.undo),
                            onClick = onUndoAutoPrefill
                        )
                    }
                    if (showApply) {
                        SmartTextAction(
                            label = stringResource(R.string.smart_apply),
                            onClick = onApplyManual
                        )
                    }
                    if (showCreateFolder) {
                        SmartTextAction(
                            label = stringResource(R.string.smart_create_folder),
                            onClick = onCreateSuggestedFolder
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartSuggestionRow(
    label: String,
    value: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(BeamUi.space4)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SmartTextAction(
    label: String,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = BeamUi.minTouchTarget)
    ) {
        Text(label)
    }
}
