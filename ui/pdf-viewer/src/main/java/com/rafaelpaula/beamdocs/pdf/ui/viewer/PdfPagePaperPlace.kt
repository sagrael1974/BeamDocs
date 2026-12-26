package com.rafaelpaula.beamdocs.pdf.ui.viewer

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentPageTransformState
import com.rafaelpaula.beamdocs.documents.ui.contract.NeverKeepScreenSize
import kotlin.math.roundToInt

/*
 * What lies on Detail's page while the keyboard is open (Fill and Sign, R6c). The page's window then
 * keeps all the tray's room and a compensated paper may be narrower than it. Detail's tray is
 * transparent, so nothing fills the room beside the paper: the shadow and the corner pills have to
 * follow the paper, not the window. Everything here is read in layout or drawing, in the frame whose
 * size it describes; without the keyboard the paper is the window and all of it is as it was.
 */

/**
 * The board's page shadow, drawn by the window's own layer and so outside the page clip. While
 * [keepScreenSize] says the window keeps the tray's room, it is cast by the paper [page] shows in it.
 */
internal fun Modifier.pageShadow(
    appearance: PdfWorkspaceAppearance,
    page: DocumentPageTransformState? = null,
    keepScreenSize: () -> Boolean = NeverKeepScreenSize
): Modifier {
    val elevation = appearance.pageShadowElevation
    if (elevation <= BeamElevation.none) return this
    if (page == null) return shadow(elevation, appearance.pageShape, clip = false)
    return graphicsLayer {
        shadowElevation = elevation.toPx()
        shape = if (keepScreenSize()) {
            PaperShape(page.paperInWindow(IntSize(size.width.roundToInt(), size.height.roundToInt()), DefaultPdfPageAspectRatio))
        } else {
            appearance.pageShape
        }
        clip = false
    }
}

/**
 * The board paper's corners while [page] is compensated. The paper lies inside the zoom, which then
 * draws it larger than the user asked for; its radius shrinks by as much, so the corners do not grow
 * as the keyboard opens and keep to the shadow's.
 */
internal fun Modifier.paperCornersWhileTyping(page: DocumentPageTransformState): Modifier = graphicsLayer {
    shape = RoundedCornerShape(BeamRadius.md * (page.scale / page.effectiveScale))
    clip = true
}

/**
 * Moves a corner pill from the fitted page's corner, where [pageIndicatorPadding] puts it, to the
 * corner of the paper [page] shows while the keyboard is open. The fitted page is only as wide as the
 * short tray allows, while the paper keeps the width it had, so the pill stays in the paper's corner.
 */
internal fun Modifier.keepsPaperCorner(
    config: PdfWorkspaceConfig,
    page: DocumentPageTransformState?,
    traySize: IntSize,
    atEnd: Boolean
): Modifier {
    if (config.appearance != PdfWorkspaceAppearance.DetailBoard || page == null) return this
    return offset {
        val insets = config.appearance.pagePaddingPx(this)
        val room = IntSize(traySize.width - insets.width, traySize.height - insets.height)
        if (!config.keepPageScreenSize() || room.width <= 0 || room.height <= 0) return@offset IntOffset.Zero
        val fitted = fittedPageIn(room)
        val paper = page.paperInWindow(room, DefaultPdfPageAspectRatio)
        IntOffset(
            x = (if (atEnd) paper.right - fitted.right else paper.left - fitted.left).roundToInt(),
            y = (paper.top - fitted.top).roundToInt()
        )
    }
}

/** The fitted page centred in [room], as [pageIndicatorPadding] measures it. */
private fun fittedPageIn(room: IntSize): Rect {
    val width = minOf(room.width.toFloat(), room.height * DefaultPdfPageAspectRatio)
    val height = width / DefaultPdfPageAspectRatio
    val left = (room.width - width) / 2f
    val top = (room.height - height) / 2f
    return Rect(left, top, left + width, top + height)
}

/** The paper's rect inside a larger window, with the board page's corners. */
private class PaperShape(private val paper: Rect) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val radius = with(density) { BeamRadius.md.toPx() }
        return Outline.Rounded(RoundRect(paper, CornerRadius(radius)))
    }
}
