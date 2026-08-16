package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamStateLayer
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionConfidence
import com.rafaelpaula.beamdocs.documents.domain.classifier.FolderSuggestionPolicy
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartSuggestionUiInput
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartSuggestionUiPolicy
import com.rafaelpaula.beamdocs.documents.ui.contract.AnalysisSummaryUi
import com.rafaelpaula.beamdocs.documents.ui.contract.folderSuggestionName

@Composable
internal fun DetailDocumentControlPanel(
    document: DocumentDetailUiModel,
    isPreparingShare: Boolean,
    enabled: Boolean,
    onSharePress: () -> Unit,
    onShare: () -> Unit,
    onSign: () -> Unit,
    onReminder: () -> Unit,
    onMore: () -> Unit,
    onApplySmartName: (String) -> Unit,
    onApplySmartFolder: (String) -> Unit,
    onReviewSmartSuggestion: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val categoryLabel = document.categoryLabel
    val proposedFolderName = document.preferredFolderName
        ?: folderSuggestionName(
            FolderSuggestionPolicy.computeFolderSuggestion(
                categoryKey = document.category,
                confidence = FolderSuggestionConfidence.fromAnalysisConfidence(document.analysisConfidence)
            )
        )
    val analysisSummary = AnalysisSummaryUi.rememberSummary(document)
    val suggestionGate = AnalysisSummaryUi.buildSuggestionGate(
        ocrStatus = document.ocrStatus,
        confidence = document.analysisConfidence,
        hasAnalysisSummary = analysisSummary != null,
        suggestedName = document.suggestedName,
        currentName = document.displayName,
        hasCategoryLabel = categoryLabel != null
    )
    val smartDecision = SmartSuggestionUiPolicy.evaluate(
        SmartSuggestionUiInput(
            ocrDone = document.ocrStatus == OcrStatus.DONE,
            analysisConfidence = document.analysisConfidence,
            suggestedName = document.suggestedName,
            currentName = document.displayName,
            proposedFolderName = proposedFolderName,
            currentFolderId = document.folderId,
            category = document.category,
            ignoredFingerprintKeys = document.ignoredSmartFingerprintKeys,
            acceptedFingerprintKeys = document.acceptedSmartFingerprintKeys
        )
    )
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
    ) {
        // The analysis-summary gate stays in front of the policy: without a
        // visible issuer/type/date summary there is nothing to justify a
        // suggestion, no matter how confident the name or folder is.
        if (suggestionGate.showSmartSuggestion && smartDecision.shouldShow) {
            Box(modifier = Modifier.padding(horizontal = BeamUi.space20)) {
                DetailSmartSuggestionRow(
                    presentation = smartDecision.presentation,
                    onReview = onReviewSmartSuggestion,
                    onApplyName = onApplySmartName,
                    onApplyFolder = onApplySmartFolder
                )
            }
        }

        DetailMainActionRow(
            document = document,
            isPreparingShare = isPreparingShare,
            enabled = enabled,
            onSharePress = onSharePress,
            onShare = onShare,
            onSign = onSign,
            onReminder = onReminder,
            onMore = onMore
        )
    }
}

@Composable
private fun DetailMainActionRow(
    document: DocumentDetailUiModel,
    isPreparingShare: Boolean,
    enabled: Boolean,
    onSharePress: () -> Unit,
    onShare: () -> Unit,
    onSign: () -> Unit,
    onReminder: () -> Unit,
    onMore: () -> Unit
) {
    val palette = BeamColors.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val shellHeight = detailBottomRailShellHeight(density.fontScale)
    val actionLabels = listOf(
        stringResource(R.string.post_scan_action_share),
        stringResource(R.string.sign_document_action_short),
        stringResource(R.string.post_scan_action_add_reminder),
        stringResource(R.string.post_scan_action_more)
    )
    val actionLabelStyle = MaterialTheme.typography.labelMedium
    val textMeasurer = rememberTextMeasurer()
    val actionLabelWidths = remember(actionLabels, density, actionLabelStyle) {
        actionLabels.map { label ->
            with(density) {
                textMeasurer.measure(
                    text = AnnotatedString(label),
                    style = actionLabelStyle,
                    maxLines = 1,
                    softWrap = false
                ).size.width.toDp() + BeamUi.space8
            }
        }
    }
    val shellShape = RoundedCornerShape(BeamUi.bottomNavShellRadius)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = BeamUi.space16,
                top = BeamUi.space8,
                end = BeamUi.space16,
                bottom = BeamUi.space12
            )
            .semantics {
                isTraversalGroup = true
                traversalIndex = DetailBottomRailTraversalIndex
            },
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = DetailBottomRailMaxWidth)
                .height(shellHeight)
                .shadow(BeamElevation.raised, shellShape, clip = false)
                .background(
                    if (palette.isDark) {
                        palette.bottomNavContainer.copy(alpha = 0.86f)
                    } else {
                        palette.bottomNavContainer
                    },
                    shellShape
                )
                .border(
                    width = BeamUi.borderHairline,
                    color = palette.bottomNavBorder.copy(alpha = if (palette.isDark) 0.56f else 0.86f),
                    shape = shellShape
                )
                .padding(horizontal = BeamUi.space6)
        ) {
            val showLabels = shouldShowDetailDockLabels(
                availableWidth = maxWidth,
                labelWidths = actionLabelWidths,
                fontScale = density.fontScale
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(BeamUi.space6),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DetailRailAction(
                    icon = BeamIcons.Share,
                    label = actionLabels[0],
                    contentDescription = stringResource(R.string.cd_share_document),
                    showLabel = showLabels,
                    onClick = onShare,
                    onPress = onSharePress,
                    isLoading = isPreparingShare,
                    enabled = enabled,
                    modifier = Modifier.weight(1f)
                )
                DetailRailAction(
                    icon = BeamIcons.Signature,
                    label = actionLabels[1],
                    contentDescription = stringResource(R.string.sign_document_action),
                    showLabel = showLabels,
                    onClick = onSign,
                    enabled = enabled && !document.isSignedCopy,
                    modifier = Modifier.weight(1f)
                )
                DetailRailAction(
                    icon = BeamIcons.Reminder,
                    label = actionLabels[2],
                    contentDescription = document.reminder?.formattedDueDate
                        ?.let { dueDate -> "${actionLabels[2]}: $dueDate" }
                        ?: actionLabels[2],
                    showLabel = showLabels,
                    onClick = onReminder,
                    enabled = enabled,
                    showAttentionMarker = document.reminder != null,
                    modifier = Modifier.weight(1f)
                )
                DetailRailAction(
                    icon = BeamIcons.MoreHorizontal,
                    label = actionLabels[3],
                    contentDescription = stringResource(R.string.post_scan_more_actions),
                    showLabel = showLabels,
                    onClick = onMore,
                    enabled = enabled,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
internal fun DetailRailAction(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    showLabel: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showAttentionMarker: Boolean = false,
    isLoading: Boolean = false,
    onPress: (() -> Unit)? = null,
    enabled: Boolean = true
) {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    val actionEnabled = enabled && !isLoading
    val containerColor = Color.Transparent
    val iconColor = when {
        !actionEnabled -> stateLayer.disabledContent
        showAttentionMarker -> palette.warning
        else -> palette.bottomNavContent
    }
    val textColor = when {
        !actionEnabled -> stateLayer.disabledContent
        else -> palette.bottomNavContent
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxHeight()
            .then(
                if (onPress != null && actionEnabled) {
                    Modifier.pointerInput(onPress) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            onPress()
                        }
                    }
                } else {
                    Modifier
                }
            )
            .semantics(mergeDescendants = true) {
                this.contentDescription = contentDescription
                role = Role.Button
                if (!actionEnabled) {
                    disabled()
                }
        },
        enabled = actionEnabled,
        shape = RoundedCornerShape(BeamRadius.md),
        color = containerColor,
        contentColor = textColor,
        border = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = BeamUi.space4, vertical = BeamUi.space8),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(DetailRailIconSize),
                    strokeWidth = BeamUi.borderThin * 2,
                    color = iconColor
                )
            } else {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(DetailRailIconSize),
                        tint = iconColor
                    )
                    if (showAttentionMarker && actionEnabled) {
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = BeamUi.space4, y = (-BeamUi.space4))
                                .size(DetailRailAttentionDotSize),
                            shape = RoundedCornerShape(BeamRadius.pill),
                            color = palette.warning,
                            contentColor = palette.warning
                        ) {}
                    }
                }
            }
            if (showLabel) {
                Spacer(Modifier.size(BeamUi.space4))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = textColor,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private val DetailRailIconSize = BeamUi.iconMd
private val DetailRailAttentionDotSize = 7.dp
private const val DetailBottomRailTraversalIndex = 2f
