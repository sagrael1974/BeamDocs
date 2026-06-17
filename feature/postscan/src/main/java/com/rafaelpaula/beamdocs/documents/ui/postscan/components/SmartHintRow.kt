package com.rafaelpaula.beamdocs.documents.ui.postscan.components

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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.intelligence.AnalysisSummaryUiModel
import com.rafaelpaula.beamdocs.documents.ui.intelligence.SmartNamePrivacyUiState
import com.rafaelpaula.beamdocs.documents.ui.intelligence.SmartRecognitionUiState
import com.rafaelpaula.beamdocs.documents.ui.intelligence.SmartRecognitionUiStrength

@Composable
internal fun SmartHintRow(
    isPro: Boolean,
    ocrStatus: OcrStatus,
    suggestedName: String?,
    learnedTitleProposal: String?,
    proposedFolderName: String?,
    categoryLabelRes: Int?,
    analysisSummary: AnalysisSummaryUiModel?,
    recognitionState: SmartRecognitionUiState?,
    namePrivacyState: SmartNamePrivacyUiState?,
    canUndoAutoPrefill: Boolean,
    autoPrefilledFolder: Boolean,
    canCreateSuggestedFolder: Boolean,
    onUndoAutoPrefill: () -> Unit,
    onApplyManual: () -> Unit,
    onApplyLearnedTitle: () -> Unit,
    onCreateSuggestedFolder: () -> Unit
) {
    val ocrReady = ocrStatus == OcrStatus.DONE
    val ocrInProgress = ocrStatus == OcrStatus.PENDING || ocrStatus == OcrStatus.PROCESSING
    val recognizedText = analysisSummary?.let { summary ->
        summary.parts.joinToString(" · ")
    } ?: categoryLabelRes?.let { stringResource(it) }
    val recognitionSuggestion = recognitionState as? SmartRecognitionUiState.Suggestion
    val keptPrivateText = when (namePrivacyState) {
        SmartNamePrivacyUiState.KeptPrivate -> stringResource(R.string.smart_name_kept_private)
        null -> null
    }
    val recognitionText = when (recognitionState) {
        is SmartRecognitionUiState.Suggestion -> stringResource(
            R.string.smart_recognition_proposal,
            recognitionState.typeLabel
        )
        SmartRecognitionUiState.NoStrongSuggestion -> stringResource(R.string.smart_no_strong_suggestion)
        null -> null
    }
    val confidenceText = recognitionSuggestion?.let { suggestion ->
        val labelRes = when (suggestion.strength) {
            SmartRecognitionUiStrength.HIGH -> R.string.smart_confidence_high
            SmartRecognitionUiStrength.MEDIUM -> R.string.smart_confidence_medium
        }
        stringResource(R.string.smart_recognition_confidence, stringResource(labelRes))
    }

    val folderText = proposedFolderName
        ?: categoryLabelRes?.takeIf { isPro && ocrReady }?.let { stringResource(it) }
    val shouldShowCard = ocrInProgress ||
        keptPrivateText != null ||
        recognitionText != null ||
        recognizedText != null ||
        suggestedName != null ||
        learnedTitleProposal != null ||
        folderText != null ||
        (!isPro && ocrReady && categoryLabelRes != null)

    if (!shouldShowCard) return

    val palette = postScanPalette()
    val primaryActionLabel = when {
        canUndoAutoPrefill -> stringResource(R.string.undo)
        isPro && ocrReady && learnedTitleProposal != null -> stringResource(R.string.learned_title_use_name)
        isPro && ocrReady && suggestedName != null -> stringResource(R.string.smart_apply)
        isPro && ocrReady && canCreateSuggestedFolder && proposedFolderName != null -> {
            stringResource(R.string.smart_create_folder)
        }
        else -> null
    }
    val primaryAction = when {
        canUndoAutoPrefill -> onUndoAutoPrefill
        isPro && ocrReady && learnedTitleProposal != null -> onApplyLearnedTitle
        isPro && ocrReady && suggestedName != null -> onApplyManual
        isPro && ocrReady && canCreateSuggestedFolder && proposedFolderName != null -> onCreateSuggestedFolder
        else -> null
    }
    val headerText = if (ocrInProgress) {
        stringResource(R.string.smart_analyzing_title)
    } else {
        stringResource(R.string.smart_postscan_title)
    }
    val titleValue = when {
        ocrInProgress -> stringResource(R.string.smart_analyzing_body)
        keptPrivateText != null -> keptPrivateText
        recognitionText != null -> recognitionText
        else -> learnedTitleProposal ?: suggestedName ?: recognizedText ?: folderText ?: return
    }
    val suggestionDetailText = listOfNotNull(
        confidenceText,
        keptPrivateText
            ?.takeIf { it != titleValue }
            ?.let { stringResource(R.string.smart_name_privacy_note) },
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
        learnedTitleProposal != null -> stringResource(R.string.learned_title_body)
        keptPrivateText != null -> stringResource(R.string.smart_name_privacy_note)
        else -> suggestionDetailText
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val policy = BeamUi.adaptivePolicyFor(
            width = maxWidth,
            fontScale = LocalDensity.current.fontScale
        )
        val stackAction = policy.useStackedActionCta
        val cardPadding = if (policy.useLargeTextRows) BeamUi.space12 else BeamUi.space8

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = palette.primaryCont,
            shape = RoundedCornerShape(BeamRadius.lg),
            border = androidx.compose.foundation.BorderStroke(BeamUi.borderThin, palette.smartSuggestionBorder)
        ) {
            Column(
                modifier = Modifier.padding(cardPadding),
                verticalArrangement = Arrangement.spacedBy(BeamUi.space4)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
                ) {
                    Surface(
                        color = palette.primary,
                        shape = RoundedCornerShape(BeamRadius.sm),
                        modifier = Modifier.size(BeamUi.smartIconContainer)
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
                            maxLines = if (policy.allowFunctionalTextWrap) 2 else 1,
                            overflow = TextOverflow.Clip
                        )
                        Text(
                            text = titleValue,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.text,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = if (ocrInProgress) policy.supportingMaxLines else policy.titleMaxLines,
                            overflow = TextOverflow.Clip
                        )
                    }

                    if (!stackAction && primaryActionLabel != null && primaryAction != null) {
                        SmartHintAction(
                            label = primaryActionLabel,
                            onClick = primaryAction,
                            fillWidth = false
                        )
                    }
                }

                if (stackAction && primaryActionLabel != null && primaryAction != null) {
                    SmartHintAction(
                        label = primaryActionLabel,
                        onClick = primaryAction,
                        fillWidth = true
                    )
                }
            }
        }
    }
}

@Composable
private fun SmartHintAction(
    label: String,
    onClick: () -> Unit,
    fillWidth: Boolean
) {
    val palette = postScanPalette()
    Surface(
        onClick = onClick,
        color = palette.primary,
        shape = RoundedCornerShape(BeamRadius.pill),
        modifier = Modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .heightIn(min = BeamUi.minTouchTarget)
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
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.onPrimary,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Clip
            )
        }
    }
}
