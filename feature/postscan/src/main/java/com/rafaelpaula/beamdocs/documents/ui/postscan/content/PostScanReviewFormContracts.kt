package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanDocumentInfo
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartStripRole
import com.rafaelpaula.beamdocs.documents.ui.postscan.components.PostScanSmartSuggestion

/**
 * Everything the review body draws. It owns no state of its own: every value here
 * is computed by the review content, and every interaction leaves through
 * [PostScanReviewFormActions].
 */
internal data class PostScanReviewFormState(
    val document: DocumentDetailUiModel,
    val previewBitmap: Bitmap?,
    val isSaving: Boolean,
    val isNameValid: Boolean,
    val stripRole: PostScanSmartStripRole,
    /** Name and folder are the values the review saves. */
    val info: PostScanDocumentInfo
)

/** Every way out of the review body. */
internal data class PostScanReviewFormActions(
    val onOpenSmartSheet: () -> Unit,
    val onNameChange: (String) -> Unit,
    val onFolderClick: () -> Unit,
    val onSave: () -> Unit,
    val onDiscard: () -> Unit
)

/** One block of the review body, in the order the reviewer reads it. */
internal enum class PostScanReviewSection { Preview, Values, SmartReview, ImportNotice }

/**
 * What the review body shows, in order.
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
    add(PostScanReviewSection.Preview)
    add(PostScanReviewSection.Values)
    if (stripRole == PostScanSmartStripRole.Smart) add(PostScanReviewSection.SmartReview)
    if (isImported) add(PostScanReviewSection.ImportNotice)
}
