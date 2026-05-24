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

    val palette = postScanPalette()
    val primaryActionLabel = when {
        canUndoAutoPrefill -> stringResource(R.string.undo)
        isPro && ocrReady && canCreateSuggestedFolder && proposedFolderName != null -> {
            stringResource(R.string.smart_create_folder)
        }
        isPro && ocrReady && suggestedName != null -> stringResource(R.string.smart_apply)
        else -> null
    }
    val primaryAction = when {
        canUndoAutoPrefill -> onUndoAutoPrefill
        isPro && ocrReady && canCreateSuggestedFolder && proposedFolderName != null -> onCreateSuggestedFolder
        isPro && ocrReady && suggestedName != null -> onApplyManual
        else -> null
    }
    val titleValue = folderText ?: recognizedText ?: suggestedName ?: return
    val detailText = listOfNotNull(
        suggestedName?.takeUnless { canUndoAutoPrefill },
        folderText
    ).distinct().joinToString(" -> ").ifBlank { recognizedText.orEmpty() }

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
                    text = stringResource(R.string.smart_postscan_title) + ": " + titleValue,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.text,
                    maxLines = 1,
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
