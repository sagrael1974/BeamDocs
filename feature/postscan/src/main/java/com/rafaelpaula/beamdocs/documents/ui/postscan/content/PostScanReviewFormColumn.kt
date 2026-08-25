package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.needsRecovery
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.InlineOcrRecovery
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanDueDateRow
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartStripRole
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSuggestion
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanToolRail
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PreviewBox
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.SaveActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.SmartReviewStrip
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanBottomBarHeight
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanPreviewHeight

/**
 * The scrolling review body plus the sticky Save bar — everything the user sees
 * on the post-scan screen itself, as opposed to the sheets and dialogs layered
 * over it. It owns no state: every value it draws is computed by
 * `PostScanReviewContent`, and every interaction leaves through a callback.
 */
@Composable
internal fun PostScanReviewFormColumn(
    state: PostScanReviewFormState,
    actions: PostScanReviewFormActions,
    smartStripFocusRequester: FocusRequester
) {
    val palette = postScanPalette()
    BeamAdaptiveContent { metrics ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            // Compute the preview from the height left for scrolling content once
            // the sticky Save bar has taken its share, so a large font scale makes
            // content scroll instead of the preview crowding out Save.
            val availableContentHeight =
                (maxHeight - postScanBottomBarHeight(metrics.adaptivePolicy))
                    .coerceAtLeast(0.dp)
            val previewHeight = postScanPreviewHeight(
                availableContentHeight = availableContentHeight,
                minimumPreviewHeight = BeamUi.Preview.postScanHeight
            )

            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                PostScanReviewScrollColumn(
                    state = state,
                    actions = actions,
                    smartStripFocusRequester = smartStripFocusRequester,
                    previewHeight = previewHeight,
                    horizontalPadding = metrics.screenPaddingHorizontal,
                    modifier = Modifier.weight(1f)
                )

                PostScanSaveBar(
                    isNameValid = state.isNameValid,
                    isSaving = state.isSaving,
                    horizontalPadding = metrics.screenPaddingHorizontal,
                    bottomPadding = metrics.adaptivePolicy.bottomBarContentPadding,
                    onSave = actions.onSave,
                    onDiscard = actions.onDiscard
                )
            }
        }
    }
}

/** Everything above the sticky Save bar, in the order the reviewer reads it. */
@Composable
private fun PostScanReviewScrollColumn(
    state: PostScanReviewFormState,
    actions: PostScanReviewFormActions,
    smartStripFocusRequester: FocusRequester,
    previewHeight: Dp,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier
) {
    val palette = postScanPalette()
    val document = state.document
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .background(palette.bg)
            .padding(horizontal = horizontalPadding, vertical = BeamUi.space8),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        PreviewBox(
            document = document,
            height = previewHeight,
            pageBitmap = state.previewBitmap,
            onClick = actions.onOpenFullPreview,
            showTextChip = !document.extractedText.isNullOrBlank(),
            onTextClick = actions.onOpenOcrTextViewer
        )

        if (state.stripRole == PostScanSmartStripRole.Smart) {
            // One strip: whether Smart auto-named the document or only proposes a
            // value, the whole strip and its single text action open the Smart
            // sheet. Never Dokumentinfo (F2), never inline folder creation (F14).
            SmartReviewStrip(
                modifier = Modifier.focusRequester(smartStripFocusRequester),
                isAnalyzing = state.suggestion.isAnalyzing,
                nameApplied = state.smartNameApplied,
                suggestedName = state.suggestion.name,
                proposedFolderName = state.stripProposedFolderName,
                keptPrivate = state.suggestion.namePrivacyKeptPrivate,
                onOpenSheet = actions.onOpenSmartSheet,
                onApplyName = actions.onApplySmartName
            )
        }

        if (document.ocrStatus.needsRecovery && state.showOcrRecovery) {
            InlineOcrRecovery(
                status = document.ocrStatus,
                hasReadableText = !document.extractedText.isNullOrBlank(),
                onRetry = actions.onRetryOcr,
                onContinueManually = actions.onContinueOcrManually
            )
        }

        PostScanToolRail(
            onShare = actions.onShare,
            // F6: the bell-icon "Remind" action must open the reminder sheet, not
            // Dokumentinfo.
            onAdd = actions.onAddReminder,
            // "Sign now" saves + opens signing, but no longer flags the doc for the
            // removed "to sign" queue (requiresSignature stays a dormant,
            // always-false column).
            onSign = actions.onSign,
            canSign = state.isNameValid
        )

        if (state.dueDateValue != null) {
            PostScanDueDateRow(
                dueDateValue = state.dueDateValue,
                dueDateIsSuggested = state.dueDateIsSuggested,
                onClick = actions.onDueDateClick
            )
        }

        if (document.sourceType == SOURCE_TYPE_IMPORT) {
            Text(
                text = stringResource(R.string.import_original_unchanged),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PostScanSaveBar(
    isNameValid: Boolean,
    isSaving: Boolean,
    horizontalPadding: Dp,
    bottomPadding: Dp,
    onSave: () -> Unit,
    onDiscard: () -> Unit
) {
    val palette = postScanPalette()
    Surface(
        shadowElevation = BeamUi.stickyBottomElevation,
        color = palette.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding, vertical = BeamUi.space8)
                .padding(bottom = bottomPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SaveActions(
                isNameValid = isNameValid,
                isSaving = isSaving,
                onSave = onSave,
                onDiscard = onDiscard
            )
        }
    }
}
