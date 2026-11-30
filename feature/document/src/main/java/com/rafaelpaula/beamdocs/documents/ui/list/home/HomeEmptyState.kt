package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamColors
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.components.EmptyStateIllustration
import com.rafaelpaula.beamdocs.documents.ui.list.components.EmptyStateIllustrationKind

/**
 * No documents yet: an illustration, a short message and the two ways to add a document. The block
 * centers in the space it gets and scrolls when it does not fit; the illustration gives way before it can
 * push the actions down, see [showHomeEmptyMotif].
 */
@Composable
internal fun HomeEmptyState(
    modifier: Modifier = Modifier,
    onScanClick: () -> Unit,
    onImportPdfClick: () -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val showMotif = showHomeEmptyMotif(
            availableHeight = maxHeight,
            fontScale = LocalDensity.current.fontScale
        )
        val fillViewport = if (constraints.hasBoundedHeight) {
            Modifier.heightIn(min = maxHeight)
        } else {
            Modifier
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .then(fillViewport)
                .padding(horizontal = BeamUi.space8, vertical = BeamUi.space16),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (showMotif) {
                EmptyStateIllustration(
                    kind = EmptyStateIllustrationKind.Scan,
                    modifier = Modifier.testTag(DocumentListTestTags.EmptyStateMotif)
                )
                Spacer(Modifier.height(BeamUi.space16))
            }
            Text(
                text = stringResource(R.string.no_documents_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space12)
            )
            Spacer(Modifier.height(BeamUi.space8))
            Text(
                text = stringResource(R.string.empty_welcome_body),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = BeamUi.space20)
            )
            Spacer(Modifier.height(BeamUi.space24))
            HomeEmptyStateActions(
                onScanClick = onScanClick,
                onImportPdfClick = onImportPdfClick
            )
        }
    }
}

/**
 * The illustration shows only while the window leaves room for it above the message and both actions. That
 * room grows with the text size, so larger text needs a taller window before the motif returns.
 */
internal fun showHomeEmptyMotif(availableHeight: Dp, fontScale: Float): Boolean =
    availableHeight >= HomeEmptyMotifMinHeight * fontScale.coerceAtLeast(1f)

/** Illustration, message and both actions at 100% text, measured with a two-line title and body. */
internal val HomeEmptyMotifMinHeight = 456.dp

@Composable
private fun HomeEmptyStateActions(
    onScanClick: () -> Unit,
    onImportPdfClick: () -> Unit
) {
    Button(
        onClick = onScanClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space20)
            .heightIn(min = BeamUi.minTouchTarget)
    ) {
        Text(stringResource(R.string.scan_paper_document))
    }
    Spacer(Modifier.height(BeamUi.space8))
    OutlinedButton(
        onClick = onImportPdfClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = BeamUi.space20)
            .heightIn(min = BeamUi.minTouchTarget),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = BeamColors.current.primaryLabel)
    ) {
        Text(stringResource(R.string.import_pdf))
    }
}
