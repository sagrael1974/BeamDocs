package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfViewerUiState
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceCallbacks
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceConfig
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspaceContent
import com.rafaelpaula.beamdocs.pdf.ui.viewer.PdfWorkspacePageLayout

/**
 * The staged document while its session is still finalizing, on the shared PDF surface.
 *
 * It renders through the same component as Detail and the full-screen viewer, so the tray colour,
 * the page card, the loading and error treatments and the page counter are the ones that module
 * owns. Nothing about the appearance is decided here - only the height the confirmation screen
 * gives it, and the fact that its pages come from a staged file rather than a saved document.
 */
@Composable
internal fun SessionPreviewCard(
    preview: PdfViewerUiState,
    callbacks: PdfWorkspaceCallbacks
) {
    PdfWorkspaceContent(
        uiState = preview,
        callbacks = callbacks,
        modifier = Modifier
            .fillMaxWidth()
            .height(BeamUi.Preview.postScanHeight)
            .clip(RoundedCornerShape(BeamRadius.lg)),
        // Horizontal: the confirmation screen scrolls vertically itself, so a vertical page list
        // inside it would fight the scroll it sits in.
        config = PdfWorkspaceConfig(pageLayout = PdfWorkspacePageLayout.Horizontal)
    )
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
