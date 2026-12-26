package com.rafaelpaula.beamdocs.documents.ui.list.home

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.list.DocumentListTestTags
import com.rafaelpaula.beamdocs.documents.ui.list.components.EmptyStateBlock
import com.rafaelpaula.beamdocs.documents.ui.list.components.EmptyStateIllustration
import com.rafaelpaula.beamdocs.documents.ui.list.components.EmptyStateIllustrationGap
import com.rafaelpaula.beamdocs.documents.ui.list.components.EmptyStateIllustrationKind
import com.rafaelpaula.beamdocs.documents.ui.list.components.EmptyStatePrimaryAction
import com.rafaelpaula.beamdocs.documents.ui.list.components.EmptyStateTonalAction
import com.rafaelpaula.beamdocs.documents.ui.list.components.EmptyStateViewport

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
    EmptyStateViewport(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = BeamUi.space8, vertical = BeamUi.space16)
    ) { availableHeight ->
        val showMotif = showHomeEmptyMotif(
            availableHeight = availableHeight,
            fontScale = LocalDensity.current.fontScale
        )
        EmptyStateBlock(
            title = stringResource(R.string.no_documents_title),
            body = stringResource(R.string.empty_welcome_body),
            art = if (showMotif) {
                {
                    EmptyStateIllustration(
                        kind = EmptyStateIllustrationKind.Scan,
                        modifier = Modifier.testTag(DocumentListTestTags.EmptyStateMotif)
                    )
                }
            } else {
                null
            },
            artGap = EmptyStateIllustrationGap
        ) {
            EmptyStatePrimaryAction(
                label = stringResource(R.string.scan_paper_document),
                icon = BeamIcons.Scan,
                onClick = onScanClick
            )
            EmptyStateTonalAction(
                label = stringResource(R.string.import_pdf),
                icon = BeamIcons.Import,
                onClick = onImportPdfClick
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
internal val HomeEmptyMotifMinHeight = 460.dp
