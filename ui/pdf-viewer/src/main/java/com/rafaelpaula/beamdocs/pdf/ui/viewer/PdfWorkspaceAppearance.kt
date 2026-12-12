package com.rafaelpaula.beamdocs.pdf.ui.viewer

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import com.rafaelpaula.beamdocs.core.file.PdfPreviewRenderWidthPolicy
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamDocumentPaper
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPalette
import com.rafaelpaula.beamdocs.core.ui.theme.BeamPreviewContainerRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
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
    /** Between the tray edge and the page: one narrow frame around the document. */
    val pageContentPadding: Dp = BeamUi.space4

    /** Between two pages. */
    val pageSpacing: Dp = BeamUi.space8

    /**
     * The page itself is square-cornered and draws the bitmap to its edge. A rounded
     * page clipped the document's own corners, and an inset inside it drew a second
     * white frame within the tray's.
     */
    val pageShape: Shape = RectangleShape

    /** Inset of the page counter from the top-right corner of the tray. */
    val pageIndicatorPadding: Dp = BeamUi.space12

    /**
     * The tray's own corner - the only rounded edge of the surface.
     *
     * The tray clips, so its arc must pass outside the square page corner that sits
     * [pageContentPadding] in from both edges, or it would cut into the document. A host that
     * picked its own radius made the same surface read as two different components - Detail used
     * 20 dp, post-scan 16 dp.
     */
    val trayCornerRadius: Dp = BeamRadius.md
}

/**
 * The one look a host may pick for the shared surface (postscan-b P3, Rafael 2026-12-12: "Tylko
 * PostScan teraz"). Every value it decides is resolved below, never passed in, so a host still cannot
 * restate a radius, a colour or an inset.
 */
enum class PdfWorkspaceAppearance {
    /** Detail, the viewer and the opening placeholder: [PdfWorkspaceMetrics] as it always was. */
    Standard,

    /**
     * The PostScan board in Redesign B: the 36 dp preview container in `surfaceLow`, the page set in
     * far enough that the container's arc passes outside its corners, the counter pill below it.
     */
    PostScanBoard
}

/**
 * The page's distance from the tray's edges. The tray clips to its rounded corner, so each inset
 * must be at least the arc's depth on the diagonal, r * (1 - 1/sqrt 2), or the arc cuts into the
 * page (`PdfWorkspaceTrayHeightTest`).
 */
internal data class PdfWorkspacePageInsets(val horizontal: Dp, val top: Dp, val bottom: Dp) {
    val totalHorizontal: Dp get() = horizontal * 2
    val totalVertical: Dp get() = top + bottom
}

internal val PdfWorkspaceAppearance.trayCornerRadius: Dp
    get() = when (this) {
        PdfWorkspaceAppearance.Standard -> PdfWorkspaceMetrics.trayCornerRadius
        PdfWorkspaceAppearance.PostScanBoard -> BeamPreviewContainerRadius
    }

internal val PdfWorkspaceAppearance.pageInsets: PdfWorkspacePageInsets
    get() = when (this) {
        PdfWorkspaceAppearance.Standard -> PdfWorkspaceMetrics.pageContentPadding.let { PdfWorkspacePageInsets(it, it, it) }
        // The board sets the page well inside the container. The counter pill lies wholly below the
        // page, not over its bottom edge (Rafael 2026-12-12: "ta pigulka powinna bic ponizej obrazu"),
        // so the bottom holds the pill and its gap for every page count: no jump when a page is added,
        // and with one page (no pill) the room stays empty.
        PdfWorkspaceAppearance.PostScanBoard -> PdfWorkspacePageInsets(
            horizontal = BeamUi.space24,
            top = BeamUi.space24,
            bottom = BoardCounterMetrics.reservedBelowPage
        )
    }

/**
 * The page's corner. Standard keeps the square page ([PdfWorkspaceMetrics.pageShape]); the board
 * rounds paper, shadow and clip at 12 dp (Rafael 2026-12-12: "popraw"). The bitmap is still fitted
 * whole, never cropped by scaling: only the four corner arcs are clipped.
 */
internal val PdfWorkspaceAppearance.pageShape: Shape
    get() = when (this) {
        PdfWorkspaceAppearance.Standard -> PdfWorkspaceMetrics.pageShape
        PdfWorkspaceAppearance.PostScanBoard -> RoundedCornerShape(BeamRadius.md)
    }

/** The page's drop shadow: the board lifts the page off its container; Standard draws none. */
internal val PdfWorkspaceAppearance.pageShadowElevation: Dp
    get() = when (this) {
        PdfWorkspaceAppearance.Standard -> BeamElevation.none
        PdfWorkspaceAppearance.PostScanBoard -> BeamElevation.modal
    }

/** The tray colour of [appearance]: the board's container is `surfaceLow` in both themes. */
@Composable
internal fun pdfWorkspaceTrayColor(appearance: PdfWorkspaceAppearance): Color = when (appearance) {
    PdfWorkspaceAppearance.Standard -> pdfWorkspaceTrayColor()
    PdfWorkspaceAppearance.PostScanBoard -> BeamColors.current.surfaceLow
}

/** The page's padding inside the tray, per page in the pager and around the vertical list. */
internal fun PdfWorkspaceAppearance.pagePadding(): PaddingValues =
    pageInsets.let { PaddingValues(start = it.horizontal, end = it.horizontal, top = it.top, bottom = it.bottom) }

/** What [pdfWorkspaceTargetWidthPx] takes off the tray; Standard measures the whole tray, as before. */
internal fun PdfWorkspaceAppearance.pagePaddingPx(density: Density): IntSize = when (this) {
    PdfWorkspaceAppearance.Standard -> IntSize.Zero
    PdfWorkspaceAppearance.PostScanBoard -> with(density) {
        IntSize(pageInsets.totalHorizontal.roundToPx(), pageInsets.totalVertical.roundToPx())
    }
}

/**
 * How tall a tray has to be to show one whole page across [availableWidth], never more than
 * [availableHeight].
 *
 * The split this function exists for: the **host** owns how much room the preview may have, and
 * this module owns how much of that room a page-shaped tray can use. Before it, each host sized the
 * tray by an unrelated rule of its own - Detail took everything left in its column, post-scan took
 * 70 % of its content height - and the surface painted tray over all of it, including the part no
 * page could ever reach. Same component, two looks.
 *
 * Only the horizontal layout is page-shaped. A vertical stack scrolls, so there the tray uses the
 * whole budget by definition.
 *
 * The insets are those of [appearance] ([pageInsets]), on both sides of the page card.
 */
fun pdfWorkspaceTrayHeight(
    availableWidth: Dp,
    availableHeight: Dp,
    pageLayout: PdfWorkspacePageLayout,
    appearance: PdfWorkspaceAppearance = PdfWorkspaceAppearance.Standard
): Dp {
    if (pageLayout == PdfWorkspacePageLayout.Vertical) return availableHeight
    val insets = appearance.pageInsets
    // Room too small to hold its own inset holds no page either, and this function then has no
    // opinion to offer: the caller keeps whatever it has.
    if (availableWidth <= insets.totalHorizontal || availableHeight <= insets.totalVertical) return availableHeight
    val pageHeight = (availableWidth - insets.totalHorizontal) / DefaultPdfPageAspectRatio
    return minOf(pageHeight + insets.totalVertical, availableHeight)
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

/** The paper of [appearance]: the board's is `document-paper` (white in light, grey-blue in dark). */
@Composable
internal fun pdfPageSurfaceColor(appearance: PdfWorkspaceAppearance): Color = when (appearance) {
    PdfWorkspaceAppearance.Standard -> pdfPageSurfaceColor()
    PdfWorkspaceAppearance.PostScanBoard -> BeamDocumentPaper
}

/**
 * The ink for what is drawn on [appearance]'s paper before the page arrives (the placeholder's icon
 * and spinner). The board's paper is light in both themes, so in dark it takes the on-paper palette;
 * Standard's paper follows the theme, and so does its ink.
 */
@Composable
internal fun pdfPagePaperInk(appearance: PdfWorkspaceAppearance): BeamPalette {
    val palette = BeamColors.current
    return if (appearance == PdfWorkspaceAppearance.PostScanBoard && palette.isDark) BeamColors.onPaper else palette
}

/**
 * How [appearance] lays the rendered page on its paper. The board multiplies it by `document-paper`,
 * so a rendered page's white reads as the dark theme's paper, as the thumbnails are dimmed in dark;
 * in light the paper is white and the page is drawn as rendered. Standard draws it as rendered.
 */
@Composable
internal fun pdfPageColorFilter(appearance: PdfWorkspaceAppearance): ColorFilter? = when (appearance) {
    PdfWorkspaceAppearance.Standard -> null
    PdfWorkspaceAppearance.PostScanBoard -> pdfPageSurfaceColor(appearance)
        .takeIf { it != Color.White }
        ?.let { ColorFilter.tint(it, BlendMode.Multiply) }
}

/**
 * Render width for the page bitmaps, derived from how the pages are actually
 * laid out: a horizontal page is fitted to the tray height, a vertical page
 * fills the tray width. Deriving it from anything else renders at a width the
 * layout never uses.
 *
 * [Standard][PdfWorkspaceAppearance.Standard] measures the whole tray, as it always has (its 4 dp
 * inset is small next to the bucket's 100 px steps). [PostScanBoard][PdfWorkspaceAppearance.PostScanBoard]
 * takes its insets ([pagePaddingPx]: left + right, top + bottom) off first, so the bitmap follows
 * the inset page rather than the container around it.
 */
internal fun pdfWorkspaceTargetWidthPx(
    pageLayout: PdfWorkspacePageLayout,
    availableWidthPx: Int,
    availableHeightPx: Int,
    pagePaddingPx: IntSize = IntSize.Zero
): Int {
    val pageWidthPx = (availableWidthPx - pagePaddingPx.width).coerceAtLeast(0)
    val pageHeightPx = (availableHeightPx - pagePaddingPx.height).coerceAtLeast(0)
    val widthPx = when (pageLayout) {
        PdfWorkspacePageLayout.Horizontal ->
            PdfPreviewRenderWidthPolicy.fitHeightWidthPx(pageWidthPx, pageHeightPx)

        PdfWorkspacePageLayout.Vertical -> pageWidthPx
    }
    return PdfPreviewRenderWidthPolicy.bucketWidthPx(widthPx)
}

/**
 * The render width while the keyboard may narrow the tray. A compensated page is drawn at its
 * resting size, so it keeps the bitmap it had at rest: following the animated tray would ask for
 * a new width every few frames, each cancelling the last, and end on a bitmap drawn blurred.
 * Without compensation it is the measured width, as before (plan 2.4, R6d).
 */
internal class PdfWorkspaceRenderWidth {
    private var restingWidthPx = 0

    fun targetWidthPx(measuredWidthPx: Int, keepsScreenSize: Boolean): Int {
        if (!keepsScreenSize || restingWidthPx == 0) restingWidthPx = measuredWidthPx
        return restingWidthPx
    }
}
