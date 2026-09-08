package com.rafaelpaula.beamdocs.pdf.ui.viewer

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.file.PdfPreviewRenderWidthPolicy
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The single appearance of the shared PDF surface.
 *
 * Every value that decides how a page reads - tray colour, page colour, spacing
 * and the page counter's inset - is resolved here rather than passed in by a
 * host. That is what keeps the two consumers identical: a screen cannot restate
 * a spacing or a colour, because there is no parameter left to restate it with.
 * A host still owns its own chrome and the page axis.
 */
object PdfWorkspaceMetrics {
    /** Between the tray edge and the page. */
    val pageContentPadding: Dp = BeamUi.space8

    /** Between two pages. */
    val pageSpacing: Dp = BeamUi.space8

    /** Between the page edge and the rendered bitmap. */
    val pageInnerPadding: Dp = BeamUi.space4

    /** Inset of the page counter from the top-right corner of the tray. */
    val pageIndicatorPadding: Dp = BeamUi.space12
}

/**
 * The tray the page lies on.
 *
 * A rendered page is white in both themes, so the tray must be recessed against
 * the page surface it frames. Before Slice 3b the light tray resolved to the
 * same white as the page and the page had nothing to stand against.
 */
@Composable
fun pdfWorkspaceTrayColor(): Color {
    val palette = BeamColors.current
    return if (palette.isDark) palette.surfaceLow else palette.surfaceRaised
}

/** The paper the bitmap is drawn on, and the placeholder before it arrives. */
@Composable
fun pdfPageSurfaceColor(): Color = BeamColors.current.surface

/**
 * Render width for the page bitmaps, derived from how the pages are actually
 * laid out: a horizontal page is fitted to the tray height, a vertical page
 * fills the tray width. Deriving it from anything else renders at a width the
 * layout never uses.
 */
internal fun pdfWorkspaceTargetWidthPx(
    pageLayout: PdfWorkspacePageLayout,
    availableWidthPx: Int,
    availableHeightPx: Int
): Int {
    val widthPx = when (pageLayout) {
        PdfWorkspacePageLayout.Horizontal ->
            PdfPreviewRenderWidthPolicy.fitHeightWidthPx(availableWidthPx, availableHeightPx)

        PdfWorkspacePageLayout.Vertical -> availableWidthPx
    }
    return PdfPreviewRenderWidthPolicy.bucketWidthPx(widthPx)
}
