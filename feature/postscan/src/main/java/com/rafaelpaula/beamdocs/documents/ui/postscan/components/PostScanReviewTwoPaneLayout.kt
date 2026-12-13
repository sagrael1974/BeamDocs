package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.SubcomposeMeasureScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import com.rafaelpaula.beamdocs.core.ui.layout.isWideCompactHeightWindow
import com.rafaelpaula.beamdocs.core.ui.theme.BeamReviewMetrics
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/** The form pane of the two-pane review, for tests. */
internal const val PostScanTwoPaneFormPaneTag = "post_scan_two_pane_form_pane"

/**
 * The two-pane review of a low window (B7, board `B-PostScan-Niskie-B`): the preview pane on the
 * start side, [postScanTwoPanePreviewWidth] wide and the whole height under the header - the pane
 * is the preview's limit, so nothing clamps or animates it - and the form pane beside it, which
 * scrolls on its own above the actions at its bottom ([SaveActions]' row-or-stack rule at the form
 * pane's width). The side padding and the gap between the panes are both [PostScanTwoPanePadding].
 *
 * Returns null when the form pane would keep less than [BeamReviewMetrics.lowWindowFormMinHeight]
 * for the form under the measured actions: the caller lays out the single column instead.
 */
internal fun SubcomposeMeasureScope.measurePostScanTwoPane(
    slots: PostScanReviewLayoutSlots,
    constraints: Constraints,
    window: DpSize,
    heldMode: PostScanReviewLayoutMode?,
    bodyModifier: Modifier,
    onActionsHeightChanged: (Dp) -> Unit
): MeasureResult? {
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    val previewWidth = postScanTwoPanePreviewWidth(width.toDp())
    val formPaneX = (PostScanTwoPanePadding + previewWidth).roundToPx()
    val formPaneWidth = (width - formPaneX).coerceAtLeast(0)
    val actionPlaceables = subcompose(PostScanReviewSlot.TwoPaneActions) {
        // No divider in two panes: the board's buttons sit on the page background („Bez linii”).
        PostScanReviewActionsBox(PostScanTwoPanePadding, onActionsHeightChanged) { slots.actions(it, false) }
    }.map { it.measure(Constraints(maxWidth = formPaneWidth, maxHeight = height)) }
    val actionsHeight = actionPlaceables.maxOfOrNull { it.height } ?: 0
    val mode = postScanReviewLayoutModeFor(
        windowWidth = window.width,
        windowHeight = window.height,
        bodyHeight = height.toDp(),
        actionBarHeight = actionsHeight.toDp(),
        heldMode = heldMode
    )
    if (mode != PostScanReviewLayoutMode.TwoPane) return null
    val actionsHeightDp = actionsHeight.toDp()
    val bodyPlaceables = subcompose(PostScanReviewSlot.TwoPaneBody) {
        PostScanReviewTwoPaneBody(slots, previewWidth, actionsHeightDp, bodyModifier)
    }.map { it.measure(Constraints.fixed(width, height)) }
    return layout(width, height) {
        bodyPlaceables.forEach { it.place(0, 0) }
        actionPlaceables.forEach { it.place(formPaneX, height - actionsHeight) }
    }
}

@Composable
private fun PostScanReviewTwoPaneBody(
    slots: PostScanReviewLayoutSlots,
    previewWidth: Dp,
    actionsHeight: Dp,
    modifier: Modifier
) {
    Row(modifier = Modifier.fillMaxSize().then(modifier)) {
        // Top aligned with the form, bottom with the actions' bottom edge.
        Box(
            modifier = Modifier
                .padding(
                    start = PostScanTwoPanePadding,
                    top = PostScanBodyVerticalPadding,
                    bottom = BeamReviewMetrics.barPaddingBottom
                )
                .width(previewWidth)
                .fillMaxHeight()
        ) {
            slots.preview()
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag(PostScanTwoPaneFormPaneTag)
                .padding(bottom = actionsHeight)
                // The keyboard rises from the screen edge, over the actions first.
                .consumeWindowInsets(PaddingValues(bottom = actionsHeight))
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PostScanTwoPanePadding, vertical = PostScanBodyVerticalPadding)
        ) {
            slots.form()
        }
    }
}

/**
 * What decides the mode, besides the bar: the review's size, the text scale, the window and the
 * language ([locales], `Configuration.locales` as language tags) - both of the latter change the
 * measured bar without a new activity, so either one is a new key that decides the mode again.
 */
internal data class PostScanReviewModeKey(
    val size: IntSize,
    val fontScale: Float,
    val window: DpSize,
    val locales: String
)

/**
 * The mode the layout chose last, so that the keyboard never changes it, and the window it could
 * not split: there the next pass goes straight to the single column, which lets go of the action
 * bar measured for the form pane (reading [settle] in measure is what brings that pass).
 */
internal class PostScanReviewModeMemory {
    private var settle by mutableIntStateOf(0)
    private var key: PostScanReviewModeKey? = null
    private var mode: PostScanReviewLayoutMode? = null
    private var rejected: PostScanReviewModeKey? = null

    fun heldMode(key: PostScanReviewModeKey, isKeyboardUp: Boolean): PostScanReviewLayoutMode? =
        if (isKeyboardUp && key == this.key) mode else null

    fun mayTryTwoPane(key: PostScanReviewModeKey, heldMode: PostScanReviewLayoutMode?): Boolean {
        // Read, never true: it subscribes this measure pass to [reject].
        if (settle < 0) return false
        return when (heldMode) {
            PostScanReviewLayoutMode.TwoPane -> true
            PostScanReviewLayoutMode.SingleColumn -> false
            null -> key != rejected && isWideCompactHeightWindow(key.window.width, key.window.height)
        }
    }

    fun reject(key: PostScanReviewModeKey) {
        rejected = key
        settle += 1
    }

    fun record(key: PostScanReviewModeKey, mode: PostScanReviewLayoutMode) {
        this.key = key
        this.mode = mode
    }
}

/** The two-pane review's side padding and the gap between its panes (board: 16 dp). */
internal val PostScanTwoPanePadding = BeamUi.space16
