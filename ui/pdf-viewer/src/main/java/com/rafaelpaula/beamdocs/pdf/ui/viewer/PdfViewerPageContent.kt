package com.rafaelpaula.beamdocs.pdf.ui.viewer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.file.PdfViewerPageRenderError
import com.rafaelpaula.beamdocs.core.file.PdfViewerSessionError
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.NeverKeepScreenSize
import com.rafaelpaula.beamdocs.documents.ui.contract.documentPageWindow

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

/**
 * The session that would not open, as [appearance] shows it. Detail's board draws it in the page's
 * own window and insets, so the failed document reads as a page that could not be shown; there is
 * nothing to retry, so no button (P5-AC4). Every other appearance keeps [PdfViewerErrorCard].
 */
@Composable
internal fun PdfWorkspaceSessionError(error: PdfViewerSessionError, appearance: PdfWorkspaceAppearance) {
    if (!appearance.showsBoardPageError) {
        PdfViewerErrorCard(messageRes = error.toMessageRes())
        return
    }
    Box(modifier = Modifier.fillMaxSize().padding(appearance.pagePadding()), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .documentPageWindow(DefaultPdfPageAspectRatio, fillWhile = NeverKeepScreenSize)
                .pageShadow(appearance)
                .clip(appearance.pageShape)
        ) {
            PdfViewerBoardPageError(messageRes = error.toMessageRes(), onRetry = null)
        }
    }
}

/**
 * The board's failed page (`B-Przegladarka-Blad`, podglad-b P5): the page slot in `surface` with a
 * dashed outline, a 64 dp `error-container` square with the document icon, the typed message and,
 * where the host can act on it, a tonal "Retry". Colours are `redesignB` roles, not the board's hex:
 * the outline is `outline-strong` so it reaches 3:1 against the slot (the board's `#C3CCE0` does not).
 */
@Composable
internal fun PdfViewerBoardPageError(messageRes: Int, onRetry: (() -> Unit)?, modifier: Modifier = Modifier) {
    val palette = BeamColors.current
    val shape = RoundedCornerShape(BeamRadius.md)
    val outline = palette.outlineStrong
    // Centred while it fits; in a short page or at a large font it scrolls, so Retry stays reachable.
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.surface, shape)
            .drawWithCache {
                val stroke = Stroke(
                    width = BoardErrorOutlineWidth.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(BeamUi.space6.toPx(), BeamUi.space4.toPx()))
                )
                val outlineShape = shape.createOutline(size, layoutDirection, this)
                onDrawBehind { drawOutline(outlineShape, outline, style = stroke) }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(BeamUi.space32),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BeamUi.space16)
        ) {
            Box(
                modifier = Modifier
                    .size(BoardErrorBadgeSize)
                    .background(palette.errorCont, RoundedCornerShape(BeamRadius.xl)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = BeamIcons.PdfDocument,
                    contentDescription = null,
                    tint = if (palette.isDark) palette.onErrorCont else palette.error,
                    modifier = Modifier.size(BoardErrorIconSize)
                )
            }
            Text(
                text = stringResource(messageRes),
                modifier = Modifier.widthIn(max = PdfViewerErrorCardMaxWidth),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                color = palette.text,
                textAlign = TextAlign.Center
            )
            if (onRetry != null) {
                Button(
                    onClick = onRetry,
                    modifier = Modifier.heightIn(min = BeamUi.buttonHeight),
                    shape = RoundedCornerShape(BeamRadius.pill),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primaryCont, contentColor = palette.onPrimaryCont),
                    contentPadding = PaddingValues(horizontal = BeamUi.space24)
                ) {
                    Text(
                        text = stringResource(R.string.retry),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

private val BoardErrorOutlineWidth = BeamUi.borderHairline * 2
private val BoardErrorBadgeSize = BeamUi.space48 + BeamUi.space16
private val BoardErrorIconSize = BeamUi.space24 + BeamUi.space6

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
    format: PdfViewerPageIndicatorFormat = PdfViewerPageIndicatorFormat.Words,
    /** Decides the pill's colours ([pdfPageCounterColors]). */
    appearance: PdfWorkspaceAppearance = PdfWorkspaceAppearance.Standard,
    /** The pill's distance from the tray's edges ([pageIndicatorPadding]). */
    padding: PaddingValues = PaddingValues(PdfWorkspaceMetrics.pageIndicatorPadding)
) {
    val safePageCount = pageCount.coerceAtLeast(1)
    val colors = pdfPageCounterColors(appearance)
    val board = appearance == PdfWorkspaceAppearance.DetailBoard
    val displayPage = visiblePage.coerceIn(0, safePageCount - 1) + 1
    val label = stringResource(format.labelRes(), displayPage, safePageCount)
    // The pill shows the short form because it is width-capped; a screen reader
    // has no such constraint and gets the sentence with the word "page" in it.
    val accessibilityLabel = pdfViewerPageDescription(visiblePage, pageCount)

    Surface(
        modifier = modifier
            .padding(padding)
            .widthIn(max = PdfViewerPageIndicatorMaxWidth)
            .clearAndSetSemantics {
                contentDescription = accessibilityLabel
                traversalIndex = PdfViewerPageIndicatorTraversalIndex
            },
        shape = RoundedCornerShape(BeamRadius.pill),
        color = colors.container,
        contentColor = colors.content,
        tonalElevation = if (board) BeamElevation.none else BeamElevation.floating,
        border = colors.border?.let { BorderStroke(BeamUi.borderHairline, it) }
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(
                horizontal = if (board) BeamUi.space12 else BeamUi.space10,
                vertical = if (board) BeamUi.space8 else BeamUi.space4
            ),
            // The board's pill: 13 sp bold on navy (B-Podglad).
            style = if (board) MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private val PdfViewerErrorCardMaxWidth = 320.dp
