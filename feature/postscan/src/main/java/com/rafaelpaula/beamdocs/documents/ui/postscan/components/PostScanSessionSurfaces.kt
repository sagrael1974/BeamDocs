package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceCallbacks
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceConfig
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceContent
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspacePageLayout
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceTrayBox

/**
 * The post-scan PDF preview, wherever post-scan shows one: the staged file on the confirmation
 * screen, the saved document on the finished review, and the frozen page the handover curtain
 * holds between the two.
 *
 * It renders through the same component as Detail and the full-screen viewer, so the tray colour,
 * the page card, the loading and error treatments and the page counter are the ones that module
 * owns. Nothing about the appearance is decided here - only the height its host gives it, and the
 * fact that post-scan pages sideways.
 */
@Composable
internal fun PostScanPreviewSurface(
    preview: PdfViewerUiState,
    callbacks: PdfWorkspaceCallbacks,
    modifier: Modifier = Modifier,
    height: Dp = BeamUi.Preview.postScanHeight,
    /**
     * False where the surface is a still with no session behind it. The counter still tells the
     * truth about the document; what goes away is the invitation to page and zoom into pages that
     * nothing can render.
     */
    interactive: Boolean = true
) {
    // [height] is the room post-scan can spare, not the tray's height: the tray takes what a page
    // needs out of it and leaves the rest as screen background. The frame, the counter and the
    // page's fit are the shared surface's own - there is nothing left here to restate.
    PdfWorkspaceTrayBox(
        pageLayout = PdfWorkspacePageLayout.Horizontal,
        modifier = modifier
            .fillMaxWidth()
            // A ceiling, not a slot: post-scan scrolls, so the row shrinks to the tray instead of
            // leaving a gap under it. Detail's column is fixed, so there the tray centres in place.
            .heightIn(max = height)
    ) {
        PdfWorkspaceContent(
            uiState = preview,
            callbacks = callbacks,
            modifier = Modifier.fillMaxSize(),
            // Horizontal: post-scan scrolls vertically itself, so a vertical page list inside it
            // would fight the scroll it sits in.
            config = PdfWorkspaceConfig(
                pageLayout = PdfWorkspacePageLayout.Horizontal,
                pagingEnabled = interactive,
                zoomEnabled = interactive
            )
        )
    }
}

@Composable
internal fun SessionButtonLabel(text: String) {
    Text(
        text = text,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center
    )
}

@Composable
internal fun PostScanSessionDiscardDialog(
    isImport: Boolean,
    isDiscarding: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (isImport) {
                        R.string.post_scan_discard_import_title
                    } else {
                        R.string.post_scan_discard_title
                    }
                )
            )
        },
        text = {
            Text(
                text = stringResource(
                    if (isImport) {
                        R.string.post_scan_discard_import_body
                    } else {
                        R.string.post_scan_discard_body
                    }
                )
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !isDiscarding) {
                Text(
                    text = stringResource(
                        if (isImport) {
                            R.string.post_scan_discard_import_confirm
                        } else {
                            R.string.post_scan_discard_confirm
                        }
                    )
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(android.R.string.cancel))
            }
        }
    )
}
