package com.rafaelpaula.beamdocs.documents.ui.detail.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.traversalIndex
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamElevation
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi

@Composable
internal fun DetailPageIndicator(
    visiblePage: Int,
    pageCount: Int,
    modifier: Modifier = Modifier
) {
    val safePageCount = pageCount.coerceAtLeast(1)
    val palette = BeamColors.current
    val displayPage = visiblePage.coerceIn(0, safePageCount - 1) + 1
    // The pill shows the short form because it is width-capped; a screen reader
    // has no such constraint and gets the sentence with the word "page" in it.
    val label = stringResource(
        R.string.pdf_viewer_page_indicator,
        displayPage,
        safePageCount
    )
    val accessibilityLabel = stringResource(
        R.string.pdf_viewer_page_indicator_a11y,
        displayPage,
        safePageCount
    )

    Surface(
        modifier = modifier
            .widthIn(max = DetailPageIndicatorMaxWidth)
            .clearAndSetSemantics {
                contentDescription = accessibilityLabel
                traversalIndex = DetailPageIndicatorTraversalIndex
            },
        shape = androidx.compose.foundation.shape.RoundedCornerShape(BeamRadius.pill),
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

private val DetailPageIndicatorMaxWidth = 132.dp
private const val DetailPageIndicatorTraversalIndex = 1.5f
