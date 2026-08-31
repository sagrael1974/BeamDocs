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
    val suggestion: PostScanSmartSuggestion,
    /** The suggested name is in the draft — auto-applied or accepted from the strip. */
    val smartNameApplied: Boolean,
    val stripProposedFolderName: String?,
    /** Name and folder are the values the review saves. */
    val info: PostScanDocumentInfo
)

/** Every way out of the review body. */
internal data class PostScanReviewFormActions(
    val onOpenSmartSheet: () -> Unit,
    val onApplySmartName: () -> Unit,
    val onNameChange: (String) -> Unit,
    val onFolderClick: () -> Unit,
    val onSave: () -> Unit,
    val onDiscard: () -> Unit
)
