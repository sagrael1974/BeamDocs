package com.rafaelpaula.beamdocs.pdf.ui.viewer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderError
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionError
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation

/**
 * One error treatment for both the session that would not open and the page that
 * would not render, with the retry offered wherever the host can act on it.
 */
@Composable
internal fun PdfViewerErrorCard(
    messageRes: Int,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null
) {
    val palette = BeamColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(BeamUi.space20),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(BeamRadius.lg),
            color = if (palette.isDark) palette.surface else palette.surfaceMuted,
            contentColor = palette.text,
            border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = BeamUi.space16, vertical = BeamUi.space12)
                    .widthIn(max = PdfViewerErrorCardMaxWidth),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(BeamUi.space12),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = BeamIcons.PdfDocument,
                        contentDescription = null,
                        tint = palette.textSub,
                        modifier = Modifier.size(BeamUi.iconMd)
                    )
                    Text(
                        text = stringResource(messageRes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.text,
                        textAlign = TextAlign.Start
                    )
                }
                if (onRetry != null) {
                    TextButton(onClick = onRetry) {
                        Text(stringResource(R.string.retry))
                    }
                }
            }
        }
    }
}

internal fun PdfViewerSessionError.toMessageRes(): Int =
    when (this) {
        PdfViewerSessionError.SOURCE_UNAVAILABLE -> R.string.pdf_preview_error_missing
        PdfViewerSessionError.EMPTY_DOCUMENT -> R.string.pdf_preview_error_corrupted
        PdfViewerSessionError.OPEN_FAILED -> R.string.pdf_preview_error_open_failed
    }

internal fun PdfViewerPageRenderError.toMessageRes(): Int =
    when (this) {
        PdfViewerPageRenderError.PAGE_OUT_OF_RANGE,
        PdfViewerPageRenderError.RENDER_FAILED -> R.string.pdf_preview_error_corrupted
        PdfViewerPageRenderError.SESSION_CLOSED -> R.string.pdf_preview_error_open_failed
    }

/** How the page counter spells its short, visible form. */
enum class PdfViewerPageIndicatorFormat {
    /** "1 of 3" - the default for every host that does not ask otherwise. */
    Words,

    /** "1 / 3" - for a host whose preview competes with its own form for attention. */
    Compact
}

internal fun PdfViewerPageIndicatorFormat.labelRes(): Int =
    when (this) {
        PdfViewerPageIndicatorFormat.Words -> R.string.pdf_viewer_page_indicator
        PdfViewerPageIndicatorFormat.Compact -> R.string.pdf_viewer_page_indicator_compact
    }

/**
 * The page counter. One component for both consumers, so its shape, colours and
 * placement cannot differ between them; the host decides only whether it is
 * visible, how it fades with its own chrome and which short form it shows. The
 * spoken form is the same sentence in every format.
 */
@Composable
fun PdfViewerPageIndicator(
    visiblePage: Int,
    pageCount: Int,
    modifier: Modifier = Modifier,
    format: PdfViewerPageIndicatorFormat = PdfViewerPageIndicatorFormat.Words
) {
    val safePageCount = pageCount.coerceAtLeast(1)
    val palette = BeamColors.current
    val displayPage = visiblePage.coerceIn(0, safePageCount - 1) + 1
    val label = stringResource(format.labelRes(), displayPage, safePageCount)
    // The pill shows the short form because it is width-capped; a screen reader
    // has no such constraint and gets the sentence with the word "page" in it.
    val accessibilityLabel = stringResource(
        R.string.pdf_viewer_page_indicator_a11y,
        displayPage,
        safePageCount
    )

    Surface(
        modifier = modifier
            .padding(PdfWorkspaceMetrics.pageIndicatorPadding)
            .widthIn(max = PdfViewerPageIndicatorMaxWidth)
            .clearAndSetSemantics {
                contentDescription = accessibilityLabel
                traversalIndex = PdfViewerPageIndicatorTraversalIndex
            },
        shape = RoundedCornerShape(BeamRadius.pill),
        color = if (palette.isDark) palette.surfaceRaised else palette.surface,
        contentColor = palette.text,
        tonalElevation = BeamElevation.floating,
        border = BorderStroke(BeamUi.borderHairline, palette.borderSoft)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(
                horizontal = BeamUi.space10,
                vertical = BeamUi.space4
            ),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private val PdfViewerErrorCardMaxWidth = 320.dp
