package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.vector.ImageVector

/** One action in the detail bottom rail, as it is drawn. */
@Immutable
internal data class DetailRailActionSpec(
    val icon: ImageVector,
    val label: String,
    val contentDescription: String,
    val showLabel: Boolean,
    val enabled: Boolean = true,
    val showAttentionMarker: Boolean = false,
    val isLoading: Boolean = false
)

/**
 * What the detail control panel can trigger. Share is split in two: `onSharePress`
 * warms the share target on press-down, `onShare` is the actual action.
 */
@Stable
internal data class DetailControlPanelActions(
    val onSharePress: () -> Unit,
    val onShare: () -> Unit,
    val onSign: () -> Unit,
    val onReminder: () -> Unit,
    val onMore: () -> Unit,
    val onApplySmartName: (String) -> Unit,
    val onApplySmartFolder: (String) -> Unit,
    val onReviewSmartSuggestion: () -> Unit
)

/** Everything the detail overflow sheet offers, in the order the sheet lists it. */
@Stable
internal data class DetailOverflowActions(
    val onMoveToFolder: () -> Unit,
    val onDocumentInfo: () -> Unit,
    val onChangeDocumentType: () -> Unit,
    val onForgetCorrectionMemory: () -> Unit,
    val onRename: () -> Unit,
    val onOpenExternally: () -> Unit,
    val onPrint: () -> Unit,
    val onToggleFavorite: () -> Unit,
    val onDelete: () -> Unit
)

/** Page and render callbacks the detail preview panel forwards to the viewer. */
@Stable
internal data class DetailPreviewCallbacks(
    val onVisiblePageChanged: (Int, Int) -> Unit,
    val onPageNeedsRender: (Int, Int) -> Unit,
    val onRetryPage: (Int, Int) -> Unit,
    val onFirstPageContentSettled: () -> Unit,
    val onFirstDraw: () -> Unit
)
