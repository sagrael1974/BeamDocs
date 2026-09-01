package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import com.rafaelpaula.beamdocs.core.ui.icons.BeamIcons
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.core.ui.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.contract.DocumentDetailUiModel
import com.rafaelpaula.beamdocs.documents.ui.contract.postScanPalette

/**
 * The page the post-scan preview renders. It is a thumbnail, not a pager, and it
 * is not a control: the full viewer lives in Detail, on a saved document.
 */
internal const val PostScanPreviewPageIndex = 0

/**
 * The number the page pill shows. Derived from the page actually rendered rather
 * than hardcoded, so a paged preview cannot silently keep claiming page one.
 */
internal const val PostScanPreviewPageNumber = PostScanPreviewPageIndex + 1

@Composable
internal fun PreviewBox(
    document: DocumentDetailUiModel,
    modifier: Modifier = Modifier,
    height: Dp = BeamUi.Preview.postScanHeight,
    pageBitmap: Bitmap? = null
) {
    val palette = postScanPalette()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(BeamRadius.lg))
            .background(palette.surfaceVar),
        contentAlignment = Alignment.Center
    ) {
        if (pageBitmap != null) {
            Image(
                bitmap = pageBitmap.asImageBitmap(),
                contentDescription = stringResource(R.string.cd_document_thumbnail),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else if (document.thumbnailUri != null) {
            AsyncImage(
                model = document.thumbnailUri,
                contentDescription = stringResource(R.string.cd_document_thumbnail),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = BeamIcons.PdfDocument,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.space48),
                tint = palette.textTertiary
            )
        }
        val safePageCount = document.pageCount.coerceAtLeast(1)
        // The review preview renders the first page only (see the `pageIndex = 0`
        // render in PostScanReviewScreen), so the pill names that page explicitly
        // instead of hardcoding an unlocalized "1 / N".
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
            color = palette.previewOverlay
        ) {
            Row(
                modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space4),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = BeamIcons.PdfDocument,
                    contentDescription = null,
                    modifier = Modifier.size(BeamUi.iconSm),
                    tint = palette.onPreviewOverlay
                )
                Spacer(Modifier.width(BeamUi.space4))
                androidx.compose.material3.Text(
                    text = pageLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.onPreviewOverlay,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
