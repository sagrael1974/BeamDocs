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
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/** What the post-scan review body is built from; see [PostScanReviewLayout]. */
internal class PostScanReviewLayoutSlots(
    val preview: @Composable () -> Unit,
    val form: @Composable () -> Unit,
    val actions: @Composable () -> Unit
)

private enum class PostScanReviewSlot { Actions, Body }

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
 */
@Composable
internal fun PostScanReviewLayout(
    slots: PostScanReviewLayoutSlots,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier,
    bodyModifier: Modifier = Modifier,
    isOverlayOpen: Boolean = false,
    onActionsHeightChanged: (Dp) -> Unit = {}
) {
    val density = LocalDensity.current
    SubcomposeLayout(modifier = modifier.fillMaxSize()) { constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val actionPlaceables = subcompose(PostScanReviewSlot.Actions) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { with(density) { onActionsHeightChanged(it.height.toDp()) } }
            ) {
                slots.actions()
            }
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
        layout(width, height) {
            bodyPlaceables.forEach { it.place(0, 0) }
            actionPlaceables.forEach { it.place(0, height - actionsHeight) }
        }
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

private val PostScanBodyVerticalPadding = BeamUi.space8
private val PostScanPreviewFormGap = BeamUi.space12
