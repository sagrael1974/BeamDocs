package com.rafaelpaula.beamdocs.documents.ui.postscan.content

import android.graphics.Bitmap
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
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
    val showOcrRecovery: Boolean,
    val dueDateValue: String?,
    val dueDateIsSuggested: Boolean
)

/** Every way out of the review body. */
internal data class PostScanReviewFormActions(
    val onOpenFullPreview: () -> Unit,
    val onOpenOcrTextViewer: () -> Unit,
    val onOpenSmartSheet: () -> Unit,
    val onApplySmartName: () -> Unit,
    val onRetryOcr: () -> Unit,
    val onContinueOcrManually: () -> Unit,
    val onShare: () -> Unit,
    val onAddReminder: () -> Unit,
    val onSign: () -> Unit,
    val onDueDateClick: () -> Unit,
    val onSave: () -> Unit,
    val onDiscard: () -> Unit
)
