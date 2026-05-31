package com.rafaelpaula.beamdocs.documents.ui.postscan.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import coil.compose.AsyncImage
import com.rafaelpaula.beamdocs.R
import com.rafaelpaula.beamdocs.core.ui.theme.BeamRadius
import com.rafaelpaula.beamdocs.core.ui.theme.BeamUi
import com.rafaelpaula.beamdocs.documents.ui.detail.DocumentDetailUiModel

@Composable
internal fun PreviewBox(
    document: DocumentDetailUiModel,
    onClick: () -> Unit
) {
    val palette = postScanPalette()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(BeamUi.Preview.postScanHeight)
            .clip(RoundedCornerShape(BeamRadius.lg))
            .background(palette.surfaceVar)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (document.thumbnailUri != null) {
            AsyncImage(
                model = document.thumbnailUri,
                contentDescription = stringResource(R.string.cd_document_thumbnail),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Default.Description,
                contentDescription = null,
                modifier = Modifier.size(BeamUi.space48),
                tint = palette.textTertiary
            )
        }
        Surface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(BeamUi.space8)
                .size(BeamUi.minTouchTarget),
            shape = RoundedCornerShape(BeamRadius.pill),
            color = palette.previewOverlay
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.OpenInFull,
                    contentDescription = null,
                    modifier = Modifier.size(BeamUi.iconSm),
                    tint = MaterialTheme.colorScheme.inverseOnSurface
                )
            }
        }
        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(BeamUi.space8),
            shape = RoundedCornerShape(BeamRadius.pill),
            color = palette.previewOverlay
        ) {
            Row(
                modifier = Modifier.padding(horizontal = BeamUi.space12, vertical = BeamUi.space4),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(BeamUi.space4)
                        .background(palette.primary, RoundedCornerShape(BeamRadius.pill))
                )
                Spacer(Modifier.width(BeamUi.space8))
                androidx.compose.material3.Text(
                    text = "1 / ${document.pageCount}",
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
