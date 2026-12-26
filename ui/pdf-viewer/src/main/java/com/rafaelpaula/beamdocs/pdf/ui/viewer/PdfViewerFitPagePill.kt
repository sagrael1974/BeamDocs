package com.rafaelpaula.beamdocs.pdf.ui.viewer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentPageTransformState

/**
 * "Fit page" (plan 2.4, R6e, G7): while the user has zoomed [page] in, a pill in the page's
 * top-left corner, the mirror of the page counter, puts the page back at its fitted size.
 *
 * Only the user's zoom and pan go. A page the keyboard is compensating stays as large, and nothing
 * on the page or in the document changes, so fitting it is never an unsaved change. The pill looks
 * like the counter of [appearance], in its colours ([pdfPageCounterColors]) and its board type, while
 * the area that takes the tap reaches from the page's corner to past the pill, so it is at least [BeamUi.minTouchTarget] each way however small the label is.
 */
@Composable
internal fun PdfViewerFitPagePill(
    page: DocumentPageTransformState?,
    appearance: PdfWorkspaceAppearance,
    maxWidth: Dp,
    modifier: Modifier = Modifier
) {
    val zoomed by remember(page) { derivedStateOf { page?.isZoomed == true } }
    if (page == null || !zoomed) return
    val colors = pdfPageCounterColors(appearance)
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .sizeIn(minWidth = BeamUi.minTouchTarget, minHeight = BeamUi.minTouchTarget)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = page::resetZoom
            )
            .semantics { traversalIndex = PdfViewerPageIndicatorTraversalIndex }
            .padding(PdfWorkspaceMetrics.pageIndicatorPadding)
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = maxWidth)
                .indication(interactionSource, LocalIndication.current),
            shape = RoundedCornerShape(BeamRadius.pill),
            color = colors.container,
            contentColor = colors.content,
            border = colors.border?.let { BorderStroke(BeamUi.borderHairline, it) }
        ) {
            // Two lines rather than an ellipsis: at large text a long label (German) wraps.
            Text(
                text = stringResource(R.string.fill_sign_fit_page),
                modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space8),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = PdfViewerFitPageMaxLines,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private const val PdfViewerFitPageMaxLines = 2
