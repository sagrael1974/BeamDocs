package com.rafaelpaula.beamdocs.signatures.ui

/**
 * Where the selected element's toolbar goes in the area the page is shown in, all in that
 * area's pixels. Above the element when it fits there, below it otherwise, and over the
 * element's own top only when it fits neither side, as an element taller than the view
 * does. Sideways it centres on the element and stays inside the area; [arrowX] is where
 * its arrow points at the element, along the toolbar.
 *
 * The element follows the page through pan and zoom, so the toolbar is placed from where
 * the element is now; once no part of the element is in view it is not placed at all.
 */
internal object SelectionToolbarPlacement {

    fun place(
        element: ToolbarRect,
        viewWidth: Float,
        viewHeight: Float,
        toolbarWidth: Float,
        toolbarHeight: Float,
        metrics: ToolbarPlacementMetrics
    ): ToolbarPlacement? {
        if (!element.overlaps(viewWidth, viewHeight)) return null
        val aboveY = element.top - metrics.gapAbove - toolbarHeight
        val belowY = element.bottom + metrics.gapBelow
        val side = when {
            aboveY >= metrics.margin -> ToolbarSide.Above
            belowY + toolbarHeight <= viewHeight - metrics.margin -> ToolbarSide.Below
            else -> ToolbarSide.Over
        }
        val y = when (side) {
            ToolbarSide.Above -> aboveY
            ToolbarSide.Below -> belowY
            ToolbarSide.Over -> element.top.coerceAtLeast(0f) + metrics.margin
        }
        val x = if (toolbarWidth + metrics.margin * 2 > viewWidth) {
            (viewWidth - toolbarWidth) / 2f
        } else {
            (element.centerX - toolbarWidth / 2f).coerceIn(metrics.margin, viewWidth - metrics.margin - toolbarWidth)
        }
        val arrowInset = metrics.arrowInset.coerceAtMost(toolbarWidth / 2f)
        val arrowX = (element.centerX - x).coerceIn(arrowInset, toolbarWidth - arrowInset)
        return ToolbarPlacement(x = x, y = y, side = side, arrowX = arrowX)
    }
}

/** A rectangle in the view's pixels. */
internal data class ToolbarRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val centerX: Float get() = (left + right) / 2f

    fun overlaps(width: Float, height: Float): Boolean =
        right > 0f && bottom > 0f && left < width && top < height
}

/**
 * The gaps the toolbar keeps, in pixels: above the element past its frame, below it past
 * the resize knob's touch area, [margin] from the view's edges, and [arrowInset], how close
 * the arrow may come to the toolbar's rounded ends.
 */
internal data class ToolbarPlacementMetrics(
    val gapAbove: Float,
    val gapBelow: Float,
    val margin: Float,
    val arrowInset: Float
)

internal enum class ToolbarSide { Above, Below, Over }

internal data class ToolbarPlacement(val x: Float, val y: Float, val side: ToolbarSide, val arrowX: Float)
