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
import androidx.compose.material3.OutlinedButton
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
import com.rafaelpaula.beamdocs.documents.ui.postscan.PostScanReviewSessionPreview

/**
 * The staged document while its session is still finalizing. It shows the same
 * page indicator as the finished review, so the surface does not visibly change
 * when the real review takes over.
 */
@Composable
internal fun SessionPreviewCard(
    preview: PostScanReviewSessionPreview,
    pageCount: Int
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(BeamUi.Preview.postScanHeight)
            .clip(RoundedCornerShape(BeamRadius.lg))
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(BeamRadius.lg)
            ),
        contentAlignment = Alignment.Center
    ) {
        SessionPreviewContent(preview)
        SessionPreviewPageIndicator(pageCount = pageCount)
    }
}

@Composable
private fun SessionPreviewContent(preview: PostScanReviewSessionPreview) {
    when (preview) {
        PostScanReviewSessionPreview.Empty,
        PostScanReviewSessionPreview.Loading -> CircularProgressIndicator(
            modifier = Modifier.size(BeamUi.iconLg)
        )
        is PostScanReviewSessionPreview.Error -> SessionPreviewPlaceholder()
        is PostScanReviewSessionPreview.Ready -> if (preview.bitmap != null) {
            Image(
                bitmap = preview.bitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.cd_document_thumbnail),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            SessionPreviewPlaceholder()
        }
    }
}

@Composable
private fun SessionPreviewPlaceholder() {
    Icon(
        imageVector = BeamIcons.PdfDocument,
        contentDescription = null,
        modifier = Modifier.size(BeamUi.space48),
        tint = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

// Stays a BoxScope extension: the indicator sits in the card's bottom-left
// corner, and that alignment only exists inside the box.
@Composable
private fun BoxScope.SessionPreviewPageIndicator(pageCount: Int) {
    val safePageCount = pageCount.coerceAtLeast(1)
    val pageLabel = stringResource(
        R.string.pdf_viewer_page_indicator,
        PostScanPreviewPageNumber,
        safePageCount
    )
    val pageAccessibilityLabel = stringResource(
        R.string.pdf_viewer_page_indicator_a11y,
        PostScanPreviewPageNumber,
        safePageCount
    )
    Surface(
        modifier = Modifier
            .align(Alignment.BottomStart)
            .padding(BeamUi.space8)
            .clearAndSetSemantics { contentDescription = pageAccessibilityLabel },
        shape = RoundedCornerShape(BeamRadius.pill),
        color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.82f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space4),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = BeamIcons.Search,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.iconSm),
                tint = MaterialTheme.colorScheme.inverseOnSurface
            )
            Spacer(Modifier.width(BeamUi.space4))
            Text(
                text = pageLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.inverseOnSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * The review's action row, rendered disabled: while the session is finalizing the
 * user sees where the actions will be instead of an empty screen, but none of
 * them can run against a document that does not exist yet.
 */
@Composable
internal fun DisabledSessionActions() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BeamUi.space8)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            DisabledActionButton(
                label = stringResource(R.string.post_scan_action_share),
                icon = { Icon(BeamIcons.Share, contentDescription = null) },
                modifier = Modifier.weight(1f)
            )
            DisabledActionButton(
                label = stringResource(R.string.post_scan_action_print),
                icon = { Icon(BeamIcons.Print, contentDescription = null) },
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(BeamUi.space8)
        ) {
            DisabledActionButton(
                label = stringResource(R.string.save_sign_later),
                icon = { Icon(BeamIcons.Signature, contentDescription = null) },
                modifier = Modifier.weight(1f)
            )
            DisabledActionButton(
                label = stringResource(R.string.post_scan_action_document_info),
                icon = { Icon(BeamIcons.PdfDocument, contentDescription = null) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DisabledActionButton(
    label: String,
    icon: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = {},
        enabled = false,
        modifier = modifier.heightIn(min = BeamUi.minTouchTarget)
    ) {
        icon()
        Spacer(Modifier.width(BeamUi.space8))
        Text(
            text = label,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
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
