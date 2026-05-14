package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.smart.SmartHintSurface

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

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        analysisSummary?.let { summary ->
            SmartHintSurface(
                primaryText = stringResource(summary.prefixRes) + ": " + summary.parts.joinToString(" · "),
                secondaryText = null,
                actionLabel = null,
                onAction = null
            )
        }

        when {
            canUndoAutoPrefill && suggestedName != null -> SmartHintSurface(
                primaryText = stringResource(R.string.smart_auto_prefill_title),
                secondaryText = stringResource(
                    if (autoPrefilledFolder) {
                        R.string.smart_auto_prefill_body
                    } else {
                        R.string.smart_auto_prefill_name_body
                    }
                ),
                actionLabel = stringResource(R.string.undo),
                onAction = onUndoAutoPrefill
            )
            isPro && ocrReady && suggestedName != null -> {
                val label = proposedFolderName
                    ?: categoryLabelRes?.let { stringResource(it) }
                    ?: suggestedName
                SmartHintSurface(
                    primaryText = stringResource(R.string.smart_suggestion_inline, label),
                    secondaryText = null,
                    actionLabel = stringResource(R.string.smart_apply),
                    onAction = onApplyManual
                )
            }
            !isPro && ocrReady && categoryLabelRes != null -> {
                SmartHintSurface(
                    primaryText = stringResource(R.string.smart_free_hint, stringResource(categoryLabelRes)),
                    secondaryText = null,
                    actionLabel = null,
                    onAction = null
                )
            }
            else -> Unit
        }

        if (isPro && ocrReady && canCreateSuggestedFolder && proposedFolderName != null) {
            SmartHintSurface(
                primaryText = stringResource(R.string.smart_suggestion_inline, proposedFolderName),
                secondaryText = null,
                actionLabel = stringResource(R.string.smart_create_folder),
                onAction = onCreateSuggestedFolder
            )
        }
    }
}
