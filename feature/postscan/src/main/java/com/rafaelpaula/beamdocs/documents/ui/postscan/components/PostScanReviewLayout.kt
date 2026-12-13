package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.SubcomposeMeasureScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import kotlin.math.roundToInt

/** What the post-scan review body is built from; see [PostScanReviewLayout]. */
internal class PostScanReviewLayoutSlots(
    val preview: @Composable () -> Unit,
    val form: @Composable () -> Unit,
    /** The Save bar, drawn with the side padding the chosen layout gives it, with its top divider or not. */
    val actions: @Composable (horizontalPadding: Dp, divider: Boolean) -> Unit
)

internal enum class PostScanReviewSlot { Actions, Body, TwoPaneActions, TwoPaneBody }

/**
 * The post-scan review: a scrolling body above the Save / Discard actions, which
 * own their own slot at the bottom. The body ends above them, so nothing needs a
 * reserved bottom padding and nothing hides under the buttons.
 *
 * Both heights come from the pass that places them. The actions are measured
 * first, at the real width, language and font scale — their row-or-stack rule
 * stays with [SaveActions]. The form is measured next, independent of the
 * preview, and the preview gets the ceiling [postScanPreviewHeightLimit] leaves
 * it. [onActionsHeightChanged] reports the measured actions slot so the snackbar
 * can sit above it.
 *
 * The keyboard may cover the actions — while the name is being typed there is
 * nothing to save — so only the part of it above them shrinks the body. The
 * preview's ceiling ignores the keyboard, so typing never resizes the page.
 *
 * When the form grows or shrinks, the preview follows over
 * [POST_SCAN_PREVIEW_RESIZE_MILLIS] — but never under the reader: not while
 * anything in the form has focus, the keyboard is up, a finger is on the page,
 * the body is scrolled or [isOverlayOpen]. See [PostScanPreviewHeight].
 *
 * A low window (B7, [postScanReviewLayoutModeFor]) gets two panes instead, side by side, with the
 * actions at the bottom of the form pane: see [measurePostScanTwoPane]. Either way the content is
 * laid out here and nowhere else, so the handoff curtain, which goes through this layout too, takes
 * the same mode and geometry as the review it covers.
 *
 * [contentPadding] is the padding of a caller that measures the screen around it (the curtain's
 * Scaffold padding): the content goes inside it, but the single column takes its width class and
 * content cap from the size around it and pads inside the capped frame, as `BeamAdaptiveContent`
 * did around the curtain on main. Two panes take the whole padded size.
 */
@Composable
internal fun PostScanReviewLayout(
    slots: PostScanReviewLayoutSlots,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    bodyModifier: Modifier = Modifier,
    isOverlayOpen: Boolean = false,
    onActionsHeightChanged: (Dp) -> Unit = {}
) {
    val configuration = LocalConfiguration.current
    // The configuration's screen size, as Detail's dock and the shell's rail read it (on API 35+ it
    // includes the system bars); the keyboard never changes it.
    val window = DpSize(configuration.screenWidthDp.dp, configuration.screenHeightDp.dp)
    // An in-place language switch (the activity handles `locale` itself) changes the measured bar.
    val locales = configuration.locales.toLanguageTags()
    val ime = WindowInsets.ime
    val memory = remember { PostScanReviewModeMemory() }
    SubcomposeLayout(modifier = modifier.fillMaxSize().padding(contentPadding)) { constraints ->
        val key = PostScanReviewModeKey(IntSize(constraints.maxWidth, constraints.maxHeight), fontScale, window, locales)
        val heldMode = memory.heldMode(key, isKeyboardUp = ime.getBottom(this) > 0)
        val twoPane = if (memory.mayTryTwoPane(key, heldMode)) {
            measurePostScanTwoPane(
                slots = slots,
                constraints = constraints,
                window = window,
                heldMode = heldMode,
                bodyModifier = bodyModifier,
                onActionsHeightChanged = onActionsHeightChanged
            ).also { if (it == null) memory.reject(key) }
        } else {
            null
        }
        memory.record(key, if (twoPane != null) PostScanReviewLayoutMode.TwoPane else PostScanReviewLayoutMode.SingleColumn)
        twoPane ?: measurePostScanSingleColumn(slots, constraints, contentPadding, bodyModifier, isOverlayOpen, onActionsHeightChanged)
    }
}

/**
 * Today's single column, inside the screen's content width ([BeamUi.layoutFor]: centred, capped on
 * wide windows, with the screen's side padding) - the frame `BeamAdaptiveContent` gave it before the
 * two-pane mode needed the whole width. Width class and cap come from the size around
 * [contentPadding] ([constraints] are inside it), which pads inside the capped frame, as on main.
 */
private fun SubcomposeMeasureScope.measurePostScanSingleColumn(
    slots: PostScanReviewLayoutSlots,
    constraints: Constraints,
    contentPadding: PaddingValues,
    bodyModifier: Modifier,
    isOverlayOpen: Boolean,
    onActionsHeightChanged: (Dp) -> Unit
): MeasureResult {
    val height = constraints.maxHeight
    val sides = contentPadding.calculateLeftPadding(layoutDirection).roundToPx() +
        contentPadding.calculateRightPadding(layoutDirection).roundToPx()
    val outerWidth = constraints.maxWidth + sides
    val outerHeight = height + contentPadding.calculateTopPadding().roundToPx() +
        contentPadding.calculateBottomPadding().roundToPx()
    val metrics = BeamUi.layoutFor(width = outerWidth.toDp(), height = outerHeight.toDp(), fontScale = fontScale)
    val frame = if (metrics.contentMaxWidth == Dp.Infinity) {
        outerWidth
    } else {
        minOf(outerWidth, metrics.contentMaxWidth.roundToPx())
    }
    // The frame is centred in the outer width; the padding's start edge is this layout's x 0.
    val x = ((outerWidth - frame) / 2f).roundToInt()
    val width = (frame - sides).coerceAtLeast(0)
    val horizontalPadding = metrics.screenPaddingHorizontal
    val actionPlaceables = subcompose(PostScanReviewSlot.Actions) {
        PostScanReviewActionsBox(horizontalPadding, onActionsHeightChanged) { slots.actions(it, true) }
    }.map { it.measure(Constraints(maxWidth = width, maxHeight = height)) }
    val actionsHeight = actionPlaceables.maxOfOrNull { it.height } ?: 0
    val bodyHeight = (height - actionsHeight).coerceAtLeast(0)
    val bodyAvailable = bodyHeight.toDp()
    val actionsHeightDp = actionsHeight.toDp()
    val bodyPlaceables = subcompose(PostScanReviewSlot.Body) {
        PostScanReviewBody(
            slots = slots,
            availableHeight = bodyAvailable,
            actionsHeight = actionsHeightDp,
            horizontalPadding = horizontalPadding,
            isOverlayOpen = isOverlayOpen,
            modifier = bodyModifier
        )
    }.map { it.measure(Constraints.fixed(width, bodyHeight)) }
    return layout(constraints.maxWidth, height) {
        bodyPlaceables.forEach { it.place(x, 0) }
        actionPlaceables.forEach { it.place(x, height - actionsHeight) }
    }
}

/** The actions slot of either mode: the bar at [horizontalPadding], its height reported up. */
@Composable
internal fun PostScanReviewActionsBox(
    horizontalPadding: Dp,
    onActionsHeightChanged: (Dp) -> Unit,
    actions: @Composable (horizontalPadding: Dp) -> Unit
) {
    val density = LocalDensity.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { with(density) { onActionsHeightChanged(it.height.toDp()) } }
    ) {
        actions(horizontalPadding)
    }
}

@Composable
private fun PostScanReviewBody(
    slots: PostScanReviewLayoutSlots,
    availableHeight: Dp,
    actionsHeight: Dp,
    horizontalPadding: Dp,
    isOverlayOpen: Boolean,
    modifier: Modifier
) {
    val scrollState = rememberScrollState()
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    val overlayOpen by rememberUpdatedState(isOverlayOpen)
    var formHasFocus by remember { mutableStateOf(false) }
    var isTouchingPreview by remember { mutableStateOf(false) }
    val previewHeight = rememberPostScanPreviewHeight(
        isHeld = {
            formHasFocus || ime.getBottom(density) > 0 || isTouchingPreview ||
                scrollState.value > 0 || overlayOpen
        }
    )
    val preview = @Composable {
        Box(modifier = Modifier.observePreviewTouch { isTouchingPreview = it }) {
            slots.preview()
        }
    }
    Layout(
        contents = listOf(preview, slots.form),
        modifier = Modifier
            .fillMaxSize()
            .onFocusChanged { formHasFocus = it.hasFocus }
            // The keyboard rises from the screen edge, over the actions first.
            .consumeWindowInsets(PaddingValues(bottom = actionsHeight))
            .imePadding()
            .verticalScroll(scrollState)
            .then(modifier)
            .padding(horizontal = horizontalPadding, vertical = PostScanBodyVerticalPadding)
    ) { (previewMeasurables, formMeasurables), constraints ->
        val content = constraints.copy(minHeight = 0)
        val formPlaceables = formMeasurables.map { it.measure(content) }
        val formHeight = formPlaceables.sumOf { it.height }
        val gap = PostScanPreviewFormGap.roundToPx()
        val formBlock = formHeight + gap + (PostScanBodyVerticalPadding * 2).roundToPx()
        val previewLimit = previewHeight.limitFor(
            targetPx = postScanPreviewHeightLimit(
                availableHeight = availableHeight,
                formHeight = formBlock.toDp(),
                minimumPreviewHeight = BeamUi.Preview.postScanHeight
            ).roundToPx(),
            window = IntSize(constraints.maxWidth, availableHeight.roundToPx())
        )
        val previewPlaceables = previewMeasurables.map {
            it.measure(content.copy(maxHeight = previewLimit))
        }
        val previewHeight = previewPlaceables.sumOf { it.height }
        // Never report less than the viewport. fillMaxSize() before the scroll
        // leaves a minimum height here, and a layout shorter than its minimum is
        // centred by its parent: when the Smart card left, the whole body dropped
        // by half the card for a frame and climbed back as the preview grew.
        layout(constraints.maxWidth, maxOf(previewHeight + gap + formHeight, constraints.minHeight)) {
            var y = 0
            previewPlaceables.forEach { it.place(0, y); y += it.height }
            y += gap
            formPlaceables.forEach { it.place(0, y); y += it.height }
        }
    }
}

internal val PostScanBodyVerticalPadding = BeamUi.space8
private val PostScanPreviewFormGap = BeamUi.space16
