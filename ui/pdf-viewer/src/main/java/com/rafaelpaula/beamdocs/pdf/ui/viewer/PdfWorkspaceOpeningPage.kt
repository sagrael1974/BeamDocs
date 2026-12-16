package com.rafaelpaula.beamdocs.pdf.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import coil3.compose.AsyncImage
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.documents.ui.contract.NeverKeepScreenSize
import com.rafaelpaula.beamdocs.documents.ui.contract.documentPageWindow

/**
 * The opening placeholder's container and page before a session exists (podglad-b P5, P5-AC1): the
 * same container, insets, page window, shadow, clip, paper and tone [PdfWorkspaceContent] gives the
 * loaded page of [appearance], read from the same owners, so the page does not move or change colour
 * when it arrives. Shows the thumbnail when there is one, otherwise the empty paper.
 */
@Composable
fun PdfWorkspaceOpeningPage(
    thumbnailUri: String?,
    appearance: PdfWorkspaceAppearance,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(appearance.trayCornerRadius))
            .background(pdfWorkspaceTrayColor(appearance))
            .padding(appearance.pagePadding()),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .documentPageWindow(DefaultPdfPageAspectRatio, fillWhile = NeverKeepScreenSize)
                .pageShadow(appearance)
                .clip(appearance.pageShape)
                .background(pdfPageSurfaceColor(appearance))
        ) {
            if (thumbnailUri != null) {
                AsyncImage(
                    model = thumbnailUri,
                    contentDescription = stringResource(R.string.cd_document_thumbnail),
                    contentScale = ContentScale.Fit,
                    colorFilter = pdfPageColorFilter(appearance),
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
