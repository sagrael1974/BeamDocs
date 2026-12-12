package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewTestTags
import com.rafaelpaula.beamdocs.core.ui.components.BeamAdaptiveContent
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.domain.model.SOURCE_TYPE_IMPORT
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanDocumentInfoActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanPreviewSurface
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewLayout
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewLayoutSlots
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanReviewSummary
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.SaveActions
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.SmartReviewStrip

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
    val palette = postScanPalette()
    val focusManager = LocalFocusManager.current
    BeamAdaptiveContent { metrics ->
        PostScanReviewLayout(
            slots = PostScanReviewLayoutSlots(
                // The preview's height is the layout's to give: it follows the
                // measured form, so the ceiling here is left open.
                preview = {
                    PostScanPreviewSurface(
                        preview = state.preview.state,
                        callbacks = state.preview.callbacks,
                        modifier = Modifier.testTag(PostScanReviewTestTags.Preview),
                        height = Dp.Unspecified
                    )
                },
                form = {
                    PostScanReviewFormSections(
                        state = state,
                        actions = actions,
                        smartStripFocusRequester = smartStripFocusRequester
                    )
                },
                actions = {
                    PostScanSaveBar(
                        isNameValid = state.isNameValid,
                        isSaving = state.isSaving,
                        horizontalPadding = metrics.screenPaddingHorizontal,
                        bottomPadding = metrics.adaptivePolicy.bottomBarContentPadding,
                        onSave = actions.onSave,
                        onDiscard = actions.onDiscard
                    )
                }
            ),
            horizontalPadding = metrics.screenPaddingHorizontal,
            bodyModifier = Modifier
                .background(palette.bg)
                // Tapping away from the name closes the keyboard. A gesture, not an
                // action: no ripple, no role, nothing added to the semantics tree —
                // the accessible way out is the field's own Done key.
                .pointerInput(Unit) {
                    detectTapGestures { focusManager.clearFocus() }
                },
            isOverlayOpen = state.isOverlayOpen,
            onActionsHeightChanged = actions.onActionsHeightChanged
        )
    }
}

/** The form under the preview, in the order the reviewer reads it. */
@Composable
private fun PostScanReviewFormSections(
    state: PostScanReviewFormState,
    actions: PostScanReviewFormActions,
    smartStripFocusRequester: FocusRequester
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(PostScanReviewTestTags.Form),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        // Order and presence are decided by postScanReviewSections, not here,
        // so "a proposal never replaces the values Save writes" is an assertion
        // rather than a comment on an if/else.
        postScanReviewSections(
            stripRole = state.stripRole,
            isImported = state.document.sourceType == SOURCE_TYPE_IMPORT
        ).forEach { section ->
            when (section) {
                PostScanReviewSection.Values -> PostScanReviewSummary(
                    info = state.info,
                    actions = PostScanDocumentInfoActions(
                        onNameChange = actions.onNameChange,
                        onFolderClick = actions.onFolderClick
                    )
                )

                PostScanReviewSection.SmartReview -> SmartReviewStrip(
                    card = state.smartCard,
                    modifier = Modifier.focusRequester(smartStripFocusRequester),
                    onOpenSheet = actions.onOpenSmartSheet
                )

                PostScanReviewSection.ImportNotice -> Text(
                    text = stringResource(R.string.import_original_unchanged),
                    style = MaterialTheme.typography.bodySmall,
                    color = BeamColors.current.textSub,
                    modifier = Modifier.testTag(PostScanReviewTestTags.ImportNote)
                )
            }
        }
    }
}

/**
 * Save and discard sit directly on the review canvas so the sticky actions stay
 * clear without forming a second visual container below the form.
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
        SaveActions(
            isNameValid = isNameValid,
            isSaving = isSaving,
            onSave = onSave,
            onDiscard = onDiscard
        )
    }
}
