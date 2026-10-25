package com.rafaelpaula.beamdocs.documents.ui.contract

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.constrain
import kotlin.math.roundToInt

/*
 * The window a page is seen through, and the paper inside it (Fill and Sign R6c). Mostly they
 * are one rect: the page's proportions fitted into the room it has. While the keyboard takes
 * height and the page is compensated, the window keeps all the room - the tray's width - and
 * the paper is fitted into it, so a zoomed page shows as wide as the tray instead of only as wide
 * as the shrunk paper.
 */

/**
 * The window of a page of [aspectRatio]: the fitted rect of the room it is given, or all of
 * that room while [fillWhile] says so. Pass the box's `keepScreenSize`: both are read in
 * layout, so the window and the page's compensation describe the same frame. Modifiers after
 * this one see the window.
 *
 * In a room of bounded height it takes the full height and puts a page too wide for it in the
 * middle, as `fillMaxHeight().aspectRatio()` did: the same rect, rounded the same way.
 */
fun Modifier.documentPageWindow(aspectRatio: Float, fillWhile: () -> Boolean): Modifier =
    layout { measurable, constraints ->
        val boundedHeight = constraints.hasBoundedHeight
        val window = if (constraints.hasBoundedWidth && boundedHeight && fillWhile()) {
            IntSize(constraints.maxWidth, constraints.maxHeight)
        } else {
            fittedPageSize(constraints.maxWidth, constraints.maxHeight, aspectRatio)
        }.let(constraints::constrain)
        val placeable = measurable.measure(Constraints.fixed(window.width, window.height))
        val height = if (boundedHeight) constraints.maxHeight else placeable.height
        layout(placeable.width, height) { placeable.place(0, (height - placeable.height) / 2) }
    }

/**
 * The largest rect of [aspectRatio] in [maxWidth] x [maxHeight], in whole pixels as layout
 * draws it: the full height when that fits, else the full width (an unbounded height always
 * takes the width). This is what `aspectRatio` gave the page before R6c, in both page layouts.
 *
 * Fitted into its own result it returns that result, so a paper fitted into a window that is
 * itself fitted is the window, pixel for pixel.
 */
internal fun fittedPageSize(maxWidth: Int, maxHeight: Int, aspectRatio: Float): IntSize {
    if (maxWidth <= 0 || maxHeight <= 0) return IntSize.Zero
    if (maxHeight != Constraints.Infinity) {
        val width = (maxHeight * aspectRatio).roundToInt()
        if (width <= maxWidth) return IntSize(width, maxHeight)
    }
    return IntSize(maxWidth, (maxWidth / aspectRatio).roundToInt())
}

/** Lays the content out on the paper of [aspectRatio], centred in the window. */
internal fun Modifier.documentPaper(aspectRatio: Float): Modifier =
    layout { measurable, constraints ->
        val paper = fittedPageSize(constraints.maxWidth, constraints.maxHeight, aspectRatio)
        val placeable = measurable.measure(Constraints.fixed(paper.width, paper.height))
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeable.place((constraints.maxWidth - paper.width) / 2, (constraints.maxHeight - paper.height) / 2)
        }
    }
