package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
    val ocrInProgress = ocrStatus == OcrStatus.PENDING || ocrStatus == OcrStatus.PROCESSING
    val recognizedText = analysisSummary?.let { summary ->
        summary.parts.joinToString(" · ")
    } ?: categoryLabelRes?.let { stringResource(it) }

    val folderText = proposedFolderName
        ?: categoryLabelRes?.takeIf { isPro && ocrReady }?.let { stringResource(it) }
    val shouldShowCard = ocrInProgress ||
        recognizedText != null ||
        suggestedName != null ||
        folderText != null ||
        (!isPro && ocrReady && categoryLabelRes != null)

    if (!shouldShowCard) return

    val palette = postScanPalette()
    val primaryActionLabel = when {
        canUndoAutoPrefill -> stringResource(R.string.undo)
        isPro && ocrReady && suggestedName != null -> stringResource(R.string.smart_apply)
        isPro && ocrReady && canCreateSuggestedFolder && proposedFolderName != null -> {
            stringResource(R.string.smart_create_folder)
        }
        else -> null
    }
    val primaryAction = when {
        canUndoAutoPrefill -> onUndoAutoPrefill
        isPro && ocrReady && suggestedName != null -> onApplyManual
        isPro && ocrReady && canCreateSuggestedFolder && proposedFolderName != null -> onCreateSuggestedFolder
        else -> null
    }
    val headerText = when {
        ocrInProgress -> stringResource(R.string.smart_analyzing_title)
        canUndoAutoPrefill -> stringResource(R.string.smart_auto_prefill_title)
        else -> stringResource(R.string.smart_postscan_title)
    }
    val titleValue = when {
        ocrInProgress -> stringResource(R.string.smart_analyzing_body)
        else -> suggestedName ?: recognizedText ?: folderText ?: return
    }
    val suggestionDetailText = listOfNotNull(
        recognizedText
            ?.takeIf { it != titleValue }
            ?.let { stringResource(R.string.smart_recognized) + ": " + it },
        folderText
            ?.takeIf { it != titleValue }
            ?.let { stringResource(R.string.smart_proposed_folder) + ": " + it }
    ).distinct().joinToString(" · ").ifBlank {
        if (suggestedName != null) {
            stringResource(R.string.smart_suggested_name)
        } else {
            stringResource(R.string.smart_recognized)
        }
    }
    val detailText = when {
        ocrInProgress -> stringResource(R.string.ocr_status_running)
        canUndoAutoPrefill -> stringResource(R.string.smart_prefill_applied)
        else -> suggestionDetailText
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.primaryCont,
        shape = RoundedCornerShape(BeamRadius.lg),
        border = androidx.compose.foundation.BorderStroke(1.dp, palette.primary.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space12),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space12)
        ) {
            Surface(
                color = palette.primary,
                shape = RoundedCornerShape(BeamRadius.sm),
                modifier = Modifier.size(BeamUi.space32)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = palette.onPrimary,
                        modifier = Modifier.size(BeamUi.iconSm)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                Text(
                    text = headerText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = titleValue,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.text,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = if (ocrInProgress) 2 else 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = detailText,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (primaryActionLabel != null && primaryAction != null) {
                Surface(
                    onClick = primaryAction,
                    color = palette.primary,
                    shape = RoundedCornerShape(BeamRadius.pill),
                    modifier = Modifier.heightIn(min = BeamUi.space32)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(BeamUi.space4)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = palette.onPrimary,
                            modifier = Modifier.size(BeamUi.iconSm)
                        )
                        Text(
                            text = primaryActionLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.onPrimary,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
