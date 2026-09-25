package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanDocumentInfo
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartReviewCard
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartStripRole

/**
 * Everything the review body draws. It owns no state of its own: every value here
 * is computed by the review content, and every interaction leaves through
 * [PostScanReviewFormActions].
 */
internal data class PostScanReviewFormState(
    val document: DocumentDetailUiModel,
    val preview: PostScanReviewPreview,
    val isSaving: Boolean,
    val isNameValid: Boolean,
    val stripRole: PostScanSmartStripRole,
    /** Name and folder are the values the review saves. */
    val info: PostScanDocumentInfo,
    /** What Smart proposes instead; shown only when [stripRole] is Smart. */
    val smartCard: PostScanSmartReviewCard,
    /** A sheet or dialog is over the review; the preview keeps its height. */
    val isOverlayOpen: Boolean
)

/** Every way out of the review body. */
internal data class PostScanReviewFormActions(
    val onOpenSmartSheet: () -> Unit,
    val onNameChange: (String) -> Unit,
    val onFolderClick: () -> Unit,
    val onSave: () -> Unit,
    val onDiscard: () -> Unit,
    /** The measured height of the Save / Discard slot, for the snackbar above it. */
    val onActionsHeightChanged: (Dp) -> Unit
)

/**
 * One block of the review form, in the order the reviewer reads it. The preview
 * above them is a slot of its own, because its height follows theirs.
 */
internal enum class PostScanReviewSection { Values, SmartReview, ImportNotice }

/**
 * What the review form under the preview shows, in order.
 *
 * [PostScanReviewSection.Values] — the name and folder Save will commit — is
 * unconditional. A pending Smart proposal used to take its place, which left the
 * reviewer unable to see what saving would write without opening a sheet; the
 * proposal is an optional review *below* the values instead. Whether a proposal
 * exists at all stays with the Smart policy that produces [stripRole]; this
 * function only places it.
 */
internal fun postScanReviewSections(
    stripRole: PostScanSmartStripRole,
    isImported: Boolean
): List<PostScanReviewSection> = buildList {
    add(PostScanReviewSection.Values)
    if (stripRole == PostScanSmartStripRole.Smart) add(PostScanReviewSection.SmartReview)
    if (isImported) add(PostScanReviewSection.ImportNotice)
}
