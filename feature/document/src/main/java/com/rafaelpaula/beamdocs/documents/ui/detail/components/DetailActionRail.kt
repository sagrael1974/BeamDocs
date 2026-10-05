package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.OcrStatus
import com.rafaelpaula.beamdocs.documents.ui.contract.AnalysisSummaryUi
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartSuggestionUiInput
import com.rafaelpaula.beamdocs.documents.ui.contract.SmartSuggestionUiPolicy
import com.rafaelpaula.beamdocs.documents.ui.contract.categoryFolderName

@Composable
internal fun DetailDocumentControlPanel(
    document: DocumentDetailUiModel,
    isPreparingShare: Boolean,
    isSmartSuggestionHandled: Boolean,
    enabled: Boolean,
    actions: DetailControlPanelActions,
    modifier: Modifier = Modifier
) {
    val categoryLabel = document.categoryLabel
    val proposedFolderName = document.preferredFolderName
        ?: document.proposedNewFolderCategoryKey?.let { categoryFolderName(it) }
    val analysisSummary = AnalysisSummaryUi.rememberSummary(document)
    // An import keeps its file name: its stored proposal never reaches the row.
    val suggestedName = document.suggestedName.takeIf { document.allowsNameSuggestion }
    val isStandaloneTitle = document.isStandaloneTitleSuggestion && document.allowsNameSuggestion
    val suggestionGate = AnalysisSummaryUi.buildSuggestionGate(
        ocrStatus = document.ocrStatus,
        confidence = document.analysisConfidence,
        hasAnalysisSummary = analysisSummary != null,
        suggestedName = suggestedName,
        currentName = document.displayName,
        hasCategoryLabel = categoryLabel != null,
        isStandaloneTitle = isStandaloneTitle
    )
    val smartDecision = SmartSuggestionUiPolicy.evaluate(
        SmartSuggestionUiInput(
            ocrDone = document.ocrStatus == OcrStatus.DONE,
            analysisConfidence = document.analysisConfidence,
            suggestedName = suggestedName,
            currentName = document.displayName,
            proposedFolderName = proposedFolderName,
            currentFolderId = document.folderId,
            category = document.category,
            isStandaloneTitle = isStandaloneTitle,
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
        if (!isSmartSuggestionHandled && suggestionGate.showSmartSuggestion && smartDecision.shouldShow) {
            Box(modifier = Modifier.padding(horizontal = BeamUi.space20)) {
                DetailSmartSuggestionRow(
                    presentation = smartDecision.presentation,
                    onReview = actions.onReviewSmartSuggestion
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
    val chrome = rememberDetailBottomChrome()
    DetailRailShell(
        height = chrome.railHeight,
        modifier = Modifier.semantics {
            isTraversalGroup = true
            traversalIndex = DetailBottomRailTraversalIndex
        }
    ) {
        DetailRailRows(
            entries = detailRailActionEntries(
                document = document,
                isPreparingShare = isPreparingShare,
                enabled = enabled,
                actions = actions
            ),
            layout = chrome.dockLayout
        )
    }
}

/**
 * Share, Sign, Remind and More. Sign stays off for a signed copy — signing one
 * again would stack a second signature onto a document that already carries one.
 */
@Composable
private fun detailRailActionEntries(
    document: DocumentDetailUiModel,
    isPreparingShare: Boolean,
    enabled: Boolean,
    actions: DetailControlPanelActions
): List<DetailRailActionEntry> {
    val labels = detailRailActionLabels()
    return listOf(
        DetailRailActionEntry(
            spec = DetailRailActionSpec(
                icon = BeamIcons.Share,
                label = labels[0],
                contentDescription = stringResource(R.string.cd_share_document),
                enabled = enabled,
                isLoading = isPreparingShare
            ),
            onClick = actions.onShare,
            onPress = actions.onSharePress
        ),
        DetailRailActionEntry(
            spec = DetailRailActionSpec(
                icon = BeamIcons.Signature,
                label = labels[1],
                // A control that is off without a reason reads as a defect, so the
                // reason travels with the action itself. The same fact is on
                // screen in the signed marker beside the title.
                contentDescription = stringResource(
                    if (document.isSignedCopy) {
                        R.string.cd_sign_document_already_signed
                    } else {
                        R.string.sign_document_action
                    }
                ),
                enabled = enabled && !document.isSignedCopy
            ),
            onClick = actions.onSign
        ),
        DetailRailActionEntry(
            spec = DetailRailActionSpec(
                icon = BeamIcons.Reminder,
                label = labels[2],
                contentDescription = document.reminder?.formattedDueDate
                    ?.let { dueDate -> "${labels[2]}: $dueDate" }
                    ?: labels[2],
                enabled = enabled,
                showAttentionMarker = document.reminder != null
            ),
            onClick = actions.onReminder
        ),
        DetailRailActionEntry(
            spec = DetailRailActionSpec(
                icon = BeamIcons.MoreHorizontal,
                label = labels[3],
                contentDescription = stringResource(R.string.post_scan_more_actions),
                enabled = enabled
            ),
            onClick = actions.onMore
        )
    )
}

private const val DetailBottomRailTraversalIndex = 2f
