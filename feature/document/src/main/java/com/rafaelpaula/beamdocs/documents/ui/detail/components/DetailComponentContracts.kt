package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import com.rafaelpaula.beamdocs.core.ui.callback.noOp
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentPageZoomGestures
import com.rafaelpaula.beamdocs.documents.ui.contract.NeverKeepScreenSize
import com.rafaelpaula.beamdocs.documents.ui.contract.NoPageFocus

/**
 * One action in the detail bottom rail, as it is drawn. The label is always
 * drawn: when four labels no longer fit a row the dock reflows, it does not
 * fall back to bare icons.
 */
@Immutable
internal data class DetailRailActionSpec(
    val icon: ImageVector,
    val label: String,
    val contentDescription: String,
    val enabled: Boolean = true,
    val showAttentionMarker: Boolean = false,
    val isLoading: Boolean = false,
    // Set for a tool that stays on until used, such as an armed editor tool; null for a
    // plain action, which has no selected state to announce.
    val isSelected: Boolean? = null,
    // The dock's one emphasised action (Udostępnij, `podglad-b-screen` row 10), on its own pill.
    val emphasized: Boolean = false
)

/** A rail action together with what it does. A placeholder entry does nothing. */
@Immutable
internal data class DetailRailActionEntry(
    val spec: DetailRailActionSpec,
    val onClick: () -> Unit = noOp(),
    val onPress: (() -> Unit)? = null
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
    val onReviewSmartSuggestion: () -> Unit
)

/**
 * Everything the detail overflow sheet offers, in the order the sheet lists it (`podglad-b-more`):
 * organise, output, information, delete. The favourite has its star in the top bar and the type its
 * row in the info sheet; neither is a row here.
 */
@Stable
internal data class DetailOverflowActions(
    val onRename: () -> Unit,
    val onMoveToFolder: () -> Unit,
    val onPrint: () -> Unit,
    val onOpenExternally: () -> Unit,
    val onShowOriginal: () -> Unit,
    val onDocumentInfo: () -> Unit,
    val onForgetCorrectionMemory: () -> Unit,
    val onDelete: () -> Unit
)

/**
 * What happens to the preview's page: which gestures zoom it, what is drawn over it inside its
 * zoom, whether a page the keyboard narrows keeps [focus] at its size on screen, and whether a
 * zoomed page offers "Fit page" (plan 2.4, R6). The defaults are the plain viewer's.
 */
internal data class DetailPreviewPage(
    val zoom: DocumentPageZoomGestures = DocumentPageZoomGestures.PinchAndDoubleTap,
    val overlay: @Composable BoxScope.(pageIndex: Int, scale: Float) -> Unit = NoDetailPageOverlay,
    val keepScreenSize: () -> Boolean = NeverKeepScreenSize,
    val focus: () -> Rect? = NoPageFocus,
    val offersFitPage: Boolean = false
)

/** The shared empty overlay: a default lambda literal would make two equal pages unequal. */
private val NoDetailPageOverlay: @Composable BoxScope.(pageIndex: Int, scale: Float) -> Unit = { _, _ -> }

/** Page and render callbacks the detail preview panel forwards to the viewer. */
@Stable
internal data class DetailPreviewCallbacks(
    val onVisiblePageChanged: (Int, Int) -> Unit,
    val onPageNeedsRender: (Int, Int) -> Unit,
    val onRetryPage: (Int, Int) -> Unit,
    val onFirstPageContentSettled: () -> Unit,
    val onFirstDraw: () -> Unit
)
