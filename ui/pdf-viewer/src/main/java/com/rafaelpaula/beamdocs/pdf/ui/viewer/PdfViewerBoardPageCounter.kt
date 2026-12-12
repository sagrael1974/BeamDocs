package com.rafaelpaula.beamdocs.pdf.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

/**
 * The spoken page counter, "Page 2 of 3". One sentence for every counter and for the page node that
 * carries it when the board shows no counter (one page), so TalkBack hears the same words wherever
 * they sit.
 */
@Composable
@ReadOnlyComposable
internal fun pdfViewerPageDescription(visiblePage: Int, pageCount: Int): String {
    val safePageCount = pageCount.coerceAtLeast(1)
    return stringResource(
        R.string.pdf_viewer_page_indicator_a11y,
        visiblePage.coerceIn(0, safePageCount - 1) + 1,
        safePageCount
    )
}

/** Whether the board shows its counter pill at all (B3: one page shows none). */
internal fun boardCounterShowsPill(pageCount: Int): Boolean = pageCount >= 2

/** How many dots the board's pill draws (B3): one per page for 2-6 pages, none above, text only. */
internal fun boardCounterDotCount(pageCount: Int): Int = if (pageCount in 2..BoardCounterMaxDots) pageCount else 0

internal const val BoardCounterMaxDots = 6

/** Each dot of the board's pill; a hidden node, so tests can find it and TalkBack does not. */
internal const val BoardCounterDotTag = "pdf-board-counter-dot"

/**
 * The PostScan board's page counter (postscan-b P3, B3): a navy pill at the bottom centre of the
 * container, below the page (`reservedBelowPage`), with a dot per page for 2-6 pages, then the short "1 / N". The spoken form is the same
 * sentence as the standard counter's; the dots and the visible text are hidden from TalkBack.
 */
@Composable
internal fun PdfViewerBoardPageCounter(
    visiblePage: Int,
    pageCount: Int,
    format: PdfViewerPageIndicatorFormat,
    modifier: Modifier = Modifier
) {
    val palette = BeamColors.current
    val displayPage = visiblePage.coerceIn(0, pageCount.coerceAtLeast(1) - 1)
    val label = stringResource(format.labelRes(), displayPage + 1, pageCount.coerceAtLeast(1))
    val description = pdfViewerPageDescription(visiblePage, pageCount)
    Row(
        modifier = modifier
            .padding(bottom = BoardCounterMetrics.bottomOffset)
            .semantics {
                contentDescription = description
                traversalIndex = PdfViewerPageIndicatorTraversalIndex
            }
            .heightIn(min = BoardCounterMetrics.height)
            .background(palette.bottomNavContainer, RoundedCornerShape(BeamRadius.pill))
            .padding(horizontal = BoardCounterMetrics.horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BoardCounterMetrics.dotsToText)
    ) {
        val dots = boardCounterDotCount(pageCount)
        if (dots > 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BoardCounterMetrics.dotGap)
            ) {
                repeat(dots) { dot ->
                    val active = dot == displayPage
                    Box(
                        modifier = Modifier
                            .testTag(BoardCounterDotTag)
                            .semantics {
                                hideFromAccessibility()
                                selected = active
                            }
                            .size(
                                width = if (active) BoardCounterMetrics.activeDotWidth else BoardCounterMetrics.dot,
                                height = BoardCounterMetrics.dot
                            )
                            .background(
                                color = if (active) palette.bottomNavSelectedContainer else palette.bottomNavContent,
                                shape = RoundedCornerShape(BeamRadius.pill)
                            )
                    )
                }
            }
        }
        Text(
            text = label,
            modifier = Modifier.semantics { hideFromAccessibility() },
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = palette.bottomNavSelectedContent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** The board's pill, from the spacing tokens: 36 high, 14 above the container's edge, 18 x 6 dots. */
internal object BoardCounterMetrics {
    val height: Dp = BeamUi.space32 + BeamUi.space4
    val bottomOffset: Dp = BeamUi.space10 + BeamUi.space4

    /** Between the page's bottom edge and the pill's top: the pill lies below the page, never on it. */
    val pageToPill: Dp = BeamUi.space12

    /** The page's bottom inset in the board's container: gap, pill and the pill's distance to the edge. */
    val reservedBelowPage: Dp = pageToPill + height + bottomOffset
    val horizontalPadding: Dp = BeamUi.space10 + BeamUi.space4
    val dotsToText: Dp = BeamUi.space10
    val dotGap: Dp = BeamUi.space6
    val dot: Dp = BeamUi.space6
    val activeDotWidth: Dp = BeamUi.space12 + BeamUi.space6
}
