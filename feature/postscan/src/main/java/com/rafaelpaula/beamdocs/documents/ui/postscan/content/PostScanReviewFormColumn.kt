package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanDocumentInfoActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewSummary
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartStripRole
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PreviewBox
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.SaveActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.SmartReviewStrip
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanBottomBarHeight
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.postScanPreviewHeight

/**
 * The scrolling review body plus the Save bar — everything the user sees on the
 * post-scan screen itself, as opposed to the sheets and dialogs layered over it.
 * It owns no state: every value it draws is computed by `PostScanReviewContent`,
 * and every interaction leaves through a callback.
 *
 * Post-scan is a one-decision screen: preview, the values Save writes, then Save
 * or Discard. Anything Detail covers better — sharing, signing, the OCR status
 * and its text, the full viewer — belongs there, on a document that already
 * exists.
 */
@Composable
internal fun PostScanReviewFormColumn(
    state: PostScanReviewFormState,
    actions: PostScanReviewFormActions,
    smartStripFocusRequester: FocusRequester
) {
    BeamAdaptiveContent { metrics ->
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            // Compute the preview from the height left for scrolling content once
            // the Save bar has taken its share, so a large font scale makes
            // content scroll instead of the preview crowding out Save.
            val bottomBarHeight = postScanBottomBarHeight(metrics.adaptivePolicy)
            val availableContentHeight = (maxHeight - bottomBarHeight).coerceAtLeast(0.dp)
            val previewHeight = postScanPreviewHeight(
                availableContentHeight = availableContentHeight,
                minimumPreviewHeight = BeamUi.Preview.postScanHeight
            )

            PostScanReviewScrollColumn(
                state = state,
                actions = actions,
                smartStripFocusRequester = smartStripFocusRequester,
                previewHeight = previewHeight,
                horizontalPadding = metrics.screenPaddingHorizontal,
                // The bar floats over this column rather than sitting beside it,
                // so the content reserves the bar's height itself. Without this
                // the import line would hide underneath it again.
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .padding(bottom = bottomBarHeight)
            )

            PostScanSaveBar(
                isNameValid = state.isNameValid,
                isSaving = state.isSaving,
                horizontalPadding = metrics.screenPaddingHorizontal,
                bottomPadding = metrics.adaptivePolicy.bottomBarContentPadding,
                onSave = actions.onSave,
                onDiscard = actions.onDiscard,
                // Deliberately no imePadding: while the name is being typed there
                // is nothing to save, so the keyboard is allowed to cover the bar
                // and give the metadata line the space back.
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

/** Everything the review scrolls through, in the order the reviewer reads it. */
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
    val focusManager = LocalFocusManager.current
    val document = state.document
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .background(palette.bg)
            // Tapping away from the name closes the keyboard. A gesture, not an
            // action: no ripple, no role, nothing added to the semantics tree —
            // the accessible way out is the field's own Done key.
            .pointerInput(Unit) {
                detectTapGestures { focusManager.clearFocus() }
            }
            .padding(horizontal = horizontalPadding, vertical = BeamUi.space8),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space12)
    ) {
        PreviewBox(
            document = document,
            height = previewHeight,
            pageBitmap = state.previewBitmap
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

        // The values Save actually writes, on the screen rather than behind an
        // overflow entry: this is the review, not a detail of it.
        PostScanReviewSummary(
            info = state.info,
            // The strip already announces a live suggestion; the marker only
            // speaks when the strip has gone quiet.
            showSuggestionMarkers = state.stripRole == PostScanSmartStripRole.Hidden,
            actions = PostScanDocumentInfoActions(
                onNameChange = actions.onNameChange,
                onFolderClick = actions.onFolderClick,
                onDueDateClick = actions.onDueDateClick
            )
        )

        if (document.sourceType == SOURCE_TYPE_IMPORT) {
            Text(
                text = stringResource(R.string.import_original_unchanged),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Save and Discard on a floating pill, the shape the rest of the app already
 * stands on. The full-width slab it replaced used the heaviest shadow in the
 * system on a surface colour that reads as a separate block over the screen.
 */
@Composable
private fun PostScanSaveBar(
    isNameValid: Boolean,
    isSaving: Boolean,
    horizontalPadding: Dp,
    bottomPadding: Dp,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = postScanPalette()
    val shellShape = RoundedCornerShape(BeamUi.bottomNavShellRadius)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = horizontalPadding,
                end = horizontalPadding,
                top = BeamUi.space8,
                bottom = BeamUi.space12 + bottomPadding
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(BeamElevation.raised, shellShape, clip = false)
                .background(palette.surface, shellShape)
                .border(BeamUi.borderHairline, palette.borderSoft, shellShape)
                .padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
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
