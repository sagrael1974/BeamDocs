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
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.ui.unit.Dp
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
    actions: DetailControlPanelActions,
    modifier: Modifier = Modifier
) {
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
                    onReview = actions.onReviewSmartSuggestion,
                    onApplyName = actions.onApplySmartName,
                    onApplyFolder = actions.onApplySmartFolder
                )
            }
        }

        DetailMainActionRow(
            document = document,
            isPreparingShare = isPreparingShare,
            enabled = enabled,
            actions = actions
        )
    }
}

@Composable
private fun DetailMainActionRow(
    document: DocumentDetailUiModel,
    isPreparingShare: Boolean,
    enabled: Boolean,
    actions: DetailControlPanelActions
) {
    val palette = BeamColors.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val actionLabels = detailRailActionLabels()
    val actionLabelWidths = rememberDetailRailLabelWidths(actionLabels)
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
                .height(detailBottomRailShellHeight(density.fontScale))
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
                DetailMainRailActions(
                    document = document,
                    labels = actionLabels,
                    showLabels = showLabels,
                    isPreparingShare = isPreparingShare,
                    enabled = enabled,
                    actions = actions
                )
            }
        }
    }
}

/**
 * Share, Sign, Remind and More. Sign stays off for a signed copy — signing one
 * again would stack a second signature onto a document that already carries one.
 */
@Composable
private fun RowScope.DetailMainRailActions(
    document: DocumentDetailUiModel,
    labels: List<String>,
    showLabels: Boolean,
    isPreparingShare: Boolean,
    enabled: Boolean,
    actions: DetailControlPanelActions
) {
    DetailRailAction(
        spec = DetailRailActionSpec(
            icon = BeamIcons.Share,
            label = labels[0],
            contentDescription = stringResource(R.string.cd_share_document),
            showLabel = showLabels,
            enabled = enabled,
            isLoading = isPreparingShare
        ),
        onClick = actions.onShare,
        onPress = actions.onSharePress,
        modifier = Modifier.weight(1f)
    )
    DetailRailAction(
        spec = DetailRailActionSpec(
            icon = BeamIcons.Signature,
            label = labels[1],
            contentDescription = stringResource(R.string.sign_document_action),
            showLabel = showLabels,
            enabled = enabled && !document.isSignedCopy
        ),
        onClick = actions.onSign,
        modifier = Modifier.weight(1f)
    )
    DetailRailAction(
        spec = DetailRailActionSpec(
            icon = BeamIcons.Reminder,
            label = labels[2],
            contentDescription = document.reminder?.formattedDueDate
                ?.let { dueDate -> "${labels[2]}: $dueDate" }
                ?: labels[2],
            showLabel = showLabels,
            enabled = enabled,
            showAttentionMarker = document.reminder != null
        ),
        onClick = actions.onReminder,
        modifier = Modifier.weight(1f)
    )
    DetailRailAction(
        spec = DetailRailActionSpec(
            icon = BeamIcons.MoreHorizontal,
            label = labels[3],
            contentDescription = stringResource(R.string.post_scan_more_actions),
            showLabel = showLabels,
            enabled = enabled
        ),
        onClick = actions.onMore,
        modifier = Modifier.weight(1f)
    )
}

/** The four rail labels, in rail order. */
@Composable
internal fun detailRailActionLabels(): List<String> = listOf(
    stringResource(R.string.post_scan_action_share),
    stringResource(R.string.sign_document_action_short),
    stringResource(R.string.post_scan_action_add_reminder),
    stringResource(R.string.post_scan_action_more)
)

/**
 * Measured label widths the fit policy compares against the available width, so
 * a long translation drops the labels instead of truncating them.
 */
@Composable
internal fun rememberDetailRailLabelWidths(actionLabels: List<String>): List<Dp> {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val actionLabelStyle = MaterialTheme.typography.labelMedium
    val textMeasurer = rememberTextMeasurer()
    return remember(actionLabels, density, actionLabelStyle) {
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
}

@Composable
internal fun DetailRailAction(
    spec: DetailRailActionSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onPress: (() -> Unit)? = null
) {
    val palette = BeamColors.current
    val stateLayer = BeamStateLayer.current
    val actionEnabled = spec.enabled && !spec.isLoading
    val containerColor = Color.Transparent
    val iconColor = when {
        !actionEnabled -> stateLayer.disabledContent
        spec.showAttentionMarker -> palette.warning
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
                this.contentDescription = spec.contentDescription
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
            if (spec.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(DetailRailIconSize),
                    strokeWidth = BeamUi.borderThin * 2,
                    color = iconColor
                )
            } else {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = spec.icon,
                        contentDescription = null,
                        modifier = Modifier.size(DetailRailIconSize),
                        tint = iconColor
                    )
                    if (spec.showAttentionMarker && actionEnabled) {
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
            if (spec.showLabel) {
                Spacer(Modifier.size(BeamUi.space4))
                Text(
                    text = spec.label,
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
